"""Re-read the exact push evidence both before tag publication and after Production approval."""
import datetime as dt
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import time
from urllib.parse import urlencode

from gate import api, require
from verify_int import verify
from verify_report import validate


def acceptance_job(page, proof):
    require(len(page['jobs']) == page['total_count'], 'Incomplete CI jobs response')
    jobs = [job for job in page['jobs'] if job['name'] == 'release-acceptance / acceptance']
    require(len(jobs) == 1, 'Expected exactly one acceptance job in the latest CI attempt')
    job = jobs[0]
    require(job['run_id'] == proof['run'] and job['run_attempt'] == proof['attempt']
            and job['head_sha'] == proof['sha'] and job['status'] == 'completed'
            and job['conclusion'] == 'success', 'Latest acceptance job did not pass for this candidate')
    finished = dt.datetime.fromisoformat(job['completed_at'].replace('Z', '+00:00'))
    require(finished.tzinfo is not None, 'Invalid acceptance completion time')
    return finished.timestamp()


def fresh(finished, now, backup_id, backups, manual):
    require(0 <= now - finished < 86400, 'Acceptance expired or completion timestamp invalid')
    require(re.fullmatch(r'absent|[1-9][0-9]*-[1-9][0-9]*', backup_id or ''),
            'Missing or invalid production backup ID')
    current = [run for run in backups['workflow_runs'] if run['display_title'] == 'Database backup (P)']
    if current:
        latest = max(current, key=lambda run: run['updated_at'])
        require(backup_id == f"{latest['id']}-{latest['run_attempt']}",
                'Production backup changed since acceptance')
    else:
        require(backup_id == 'absent' and backups['total_count'] <= len(backups['workflow_runs']),
                'Cannot establish the latest successful P backup')
    require(manual['total_count'] == len(manual['workflow_runs']), 'Incomplete manual acceptance history')
    for run in manual['workflow_runs']:
        if run['display_title'] == 'Acceptance configuration only':
            continue
        changed = dt.datetime.fromisoformat(run['updated_at'].replace('Z', '+00:00'))
        require(changed.tzinfo is not None and changed.timestamp() < finished,
                'A newer standalone acceptance run requires a fresh push CI attempt')


def check(root, proof, env):
    run, attempt = proof['run'], proof['attempt']
    candidate, evidence = root/'candidate', root/'evidence'
    for folder, name in ((candidate, 'candidate-' + proof['sha']), (evidence, 'acceptance-production-clone')):
        folder.mkdir(mode=0o700)
        subprocess.run(['gh', 'run', 'download', str(run), '-n', name, '-D', str(folder)], check=True)
    images = json.loads((candidate/'images.json').read_bytes())
    report = json.loads((evidence/'report.json').read_bytes())
    registry = 'ghcr.io/' + env['GITHUB_REPOSITORY'].lower()
    validate(report, proof, images, registry)
    for role in ('frontend', 'backend'):
        require(re.fullmatch('sha256:[0-9a-f]{64}', images[role]), 'Invalid candidate digest')
        if env.get('REVIEWED'):
            require(report[role] == env[role.upper() + '_IMAGE'], 'Deployment image differs from acceptance')
    files = [candidate/'images.json', evidence/'report.json']
    expiry = None
    if proof['branch'] == 'main':
        verify(evidence, proof, env['Q_ATTEST_PUBLIC'])
        snapshot = json.loads((evidence/'snapshot.json').read_bytes())
        expiry = snapshot['until']
        files += [evidence/'snapshot.json', evidence/'snapshot.sig']
    else:
        require(report.get('backupId') != 'absent', 'Hotfix requires an identified approved P backup')
    finished = acceptance_job(api(f'actions/runs/{run}/attempts/{attempt}/jobs?per_page=100'), proof)
    backups = api('actions/workflows/backup-database.yml/runs?branch=main&status=success&per_page=100')
    query = urlencode(dict(event='workflow_dispatch', branch=proof['branch'], head_sha=proof['sha'], per_page=100))
    manual = api('actions/workflows/release-acceptance.yml/runs?' + query)
    fresh(finished, time.time(), report.get('backupId'), backups, manual)
    deadline = min(int(finished) + 86400, expiry) if expiry is not None else int(finished) + 86400
    require(time.time() < deadline, 'Acceptance or export approval expired')
    binding = hashlib.sha256(b''.join(hashlib.sha256(path.read_bytes()).digest() for path in files)).hexdigest()
    if env.get('REVIEWED'):
        require(binding == env['REVIEWED_EVIDENCE'], 'Acceptance evidence changed during review')
        with open(env['GITHUB_ENV'], 'a') as out:
            print('RELEASE_BACKUP_ID=' + report['backupId'], file=out)
            print('ACCEPTANCE_EXPIRES=' + str(deadline), file=out)
    else:
        with open(env['GITHUB_OUTPUT'], 'a') as out:
            print('binding=' + binding, file=out)


if __name__ == '__main__':
    check(Path(os.environ['RUNNER_TEMP']), json.loads(os.environ['PROOF']), os.environ)
