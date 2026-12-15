import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from check_acceptance import acceptance_job, check, fresh
from shadow import inventory

EMPTY = dict(total_count=0, workflow_runs=[])
BACKUP = dict(display_title='Database backup (P)', id=20, run_attempt=1, updated_at='2026-01-01T01:00:00Z')
PROOF = dict(sha='a'*40, run=12, attempt=3, branch='main')
JOB = dict(name='release-acceptance / acceptance', run_id=12, run_attempt=3, head_sha=PROOF['sha'],
           status='completed', conclusion='success', completed_at='2026-01-01T02:00:00Z')
JOBS = dict(total_count=1, jobs=[JOB])


def history(*runs):
    return dict(total_count=len(runs), workflow_runs=list(runs))


class PromotionTests(unittest.TestCase):
    def test_exact_expiry(self):
        fresh(100, 86499, '20-1', history(BACKUP), EMPTY)
        for now in (99, 86500, 86501):
            with self.assertRaises(SystemExit):
                fresh(100, now, '20-1', history(BACKUP), EMPTY)

    def test_missing_skipped_failed_or_noncurrent_job(self):
        for change in (dict(conclusion='skipped'), dict(conclusion='failure'), dict(status='in_progress'),
                       dict(head_sha='b'*40), dict(run_attempt=2), dict(run_id=11)):
            with self.assertRaises(SystemExit):
                acceptance_job(dict(total_count=1, jobs=[dict(JOB, **change)]), PROOF)
        for page in (dict(total_count=0, jobs=[]), dict(total_count=2, jobs=[JOB, JOB])):
            with self.assertRaises(SystemExit):
                acceptance_job(page, PROOF)

    def test_new_backup_or_backup_retry_invalidates_approval(self):
        for change in (dict(id=21), dict(run_attempt=2)):
            new = dict(BACKUP, updated_at='2026-01-01T03:00:00Z', **change)
            with self.assertRaises(SystemExit):
                fresh(100, 101, '20-1', history(BACKUP, new), EMPTY)
        fresh(100, 101, '20-1', history(BACKUP, dict(BACKUP, display_title='Database backup (Q)')), EMPTY)
        with self.assertRaises(SystemExit):
            fresh(100, 101, '20-1', EMPTY, EMPTY)

    def test_newer_standalone_result_never_upgrades_old_evidence(self):
        end = acceptance_job(JOBS, PROOF)
        manual = dict(display_title='Release Acceptance', updated_at='2026-01-01T03:00:00Z')
        for conclusion in ('success', 'failure', None):
            with self.assertRaises(SystemExit):
                fresh(end, end+4000, '20-1', history(BACKUP), history(dict(manual, conclusion=conclusion)))
        fresh(end, end+4000, '20-1', history(BACKUP),
              history(dict(manual, display_title='Acceptance configuration only')))

    def test_recheck_downloads_again_and_compares_actual_images_and_reviewed_bytes(self):
        images = dict(sha=PROOF['sha'], frontend='sha256:'+'1'*64, backend='sha256:'+'2'*64)
        report = dict(schema=1, status='PASSED', source='production-clone', snapshot='sql', config='config',
                      sha=PROOF['sha'], suite=PROOF['sha'], attempt='3', run='12', line='refs/heads/main',
                      backupId='20-1', cases={k:dict(id=k, actual='PASSED', miss=False) for k in inventory()})
        for component in ('frontend', 'backend'):
            report[component] = 'ghcr.io/a/b/'+component+'@'+images[component]

        def download(cmd, **kwargs):
            folder = Path(cmd[-1])
            if folder.name == 'candidate':
                (folder/'images.json').write_text(json.dumps(images))
            else:
                (folder/'report.json').write_text(json.dumps(report))
                (folder/'snapshot.json').write_text(json.dumps(dict(until=2000000000)))
                (folder/'snapshot.sig').write_bytes(b'signed')

        def run(env):
            with tempfile.TemporaryDirectory() as root, patch('check_acceptance.verify'), patch(
                    'check_acceptance.api', side_effect=[JOBS, history(BACKUP), EMPTY]), patch(
                    'check_acceptance.time.time', return_value=acceptance_job(JOBS, PROOF)+1), patch(
                    'check_acceptance.subprocess.run', side_effect=download):
                check(Path(root), PROOF, env)

        with tempfile.TemporaryDirectory() as work:
            output = Path(work)/'output'
            env = dict(GITHUB_REPOSITORY='a/b', GITHUB_OUTPUT=str(output), Q_ATTEST_PUBLIC='fixture')
            run(env)
            env.update(REVIEWED='yes', REVIEWED_EVIDENCE=output.read_text().strip().split('=')[1],
                       GITHUB_ENV=str(Path(work)/'env'), FRONTEND_IMAGE=report['frontend'], BACKEND_IMAGE=report['backend'])
            run(env)
            with self.assertRaises(SystemExit):
                run(dict(env, BACKEND_IMAGE='wrong'))
            report['config'] = 'updated'
            with self.assertRaises(SystemExit):
                run(env)
            report['cases']['RA-009']['actual'] = 'FAILED'
            with self.assertRaises(SystemExit):
                run(dict(env, REVIEWED=''))
