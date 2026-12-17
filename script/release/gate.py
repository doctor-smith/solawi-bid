"""SMA-646. Validate the candidate before review and again before deployment."""
import json
import os
import re
import subprocess
from pathlib import Path

TAG = r'v[0-9]+(?:\.[0-9]+){2,3}'
SHA = r'[0-9a-f]{40}'


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def command(*args):
    return subprocess.check_output(args, text=True).strip()


def api(path):
    return json.loads(command('gh', 'api', 'repos/' + os.environ['GITHUB_REPOSITORY'] + '/' + path))


def ancestor(base, head):
    return subprocess.run(['git', 'merge-base', '--is-ancestor', base, head]).returncode == 0


def production():
    # Ignore the pending deployment created by the current approval job.
    for item in api('deployments?environment=Production&per_page=100'):
        statuses = api(f"deployments/{item['id']}/statuses?per_page=100")
        if any(s['state'] == 'success' for s in statuses):
            return item['sha']
        require(not any(s['state'] in ('failure', 'error') for s in statuses),
                'Last production attempt failed. Reconcile live state first.')
    raise SystemExit('No verified Production deployment')


def candidate(tag, sha, main, prod, manifest, resolve, contains):
    require(re.fullmatch(TAG, tag) and re.fullmatch(SHA, sha), 'Invalid release tag or SHA')
    require(resolve('tags/' + tag) == sha, 'Tag moved')
    if sha == main:
        return 'main'
    require(isinstance(manifest, dict) and manifest.get('sha') == sha and manifest.get('tag') == tag,
            'No exact HOTFIX_CANDIDATE for this tag')
    branch, base, fix = (manifest[k] for k in ('branch', 'base', 'main_fix'))
    require(re.fullmatch(r'hotfix/SMA-[0-9]+-' + re.escape(tag), branch), 'Invalid hotfix branch')
    require(re.fullmatch(TAG, base) and resolve('tags/' + base) == prod, 'Wrong production base')
    require(resolve('heads/' + branch) == sha, 'Not the hotfix tip')
    require(sha != prod and contains(prod, sha) and not contains(main, sha), 'Invalid backport ancestry')
    require(re.fullmatch(SHA, fix) and contains(fix, main) and not contains(fix, prod), 'Invalid main fix')
    return branch


def run():
    env = os.environ
    tag, sha = env['GITHUB_REF_NAME'], env['GITHUB_SHA']
    require(env['GITHUB_REF'] == 'refs/tags/' + tag, 'Tags only')
    command('git', 'fetch', '--force', 'origin', '+refs/heads/*:refs/remotes/origin/*', '--tags')

    def resolve(ref):
        prefix, name = ref.split('/', 1)
        full = ('refs/remotes/origin/' if prefix == 'heads' else 'refs/tags/') + name
        if prefix == 'tags':
            command('git', 'ls-remote', '--exit-code', 'origin', full)
        return command('git', 'rev-parse', '--verify', full + '^{commit}')

    main = resolve('heads/main')
    prod = production()
    manifest = json.loads(env.get('HOTFIX_CANDIDATE') or '{}') if sha != main else {}
    branch = candidate(tag, sha, main, prod, manifest, resolve, ancestor)
    if branch != 'main':
        review = api('environments/Production-Review')
        require(any(rule['type'] == 'required_reviewers' and rule.get('reviewers')
                    for rule in review['protection_rules']), 'Missing hotfix reviewers')
    runs = api('actions/workflows/CI.yml/runs?event=push&head_sha=' + sha + '&per_page=100')['workflow_runs']
    matching = [r for r in runs if r['head_branch'] == branch and r['head_sha'] == sha
                and r['event'] == 'push' and r['head_repository']['full_name'] == env['GITHUB_REPOSITORY']]
    require(matching and matching[0]['status'] == 'completed' and matching[0]['conclusion'] == 'success',
            'Latest matching push CI must be green')
    run_id = matching[0]['id']
    proof = dict(tag=tag, sha=sha, branch=branch, production=prod, run=run_id,
                 attempt=matching[0]['run_attempt'], manifest=manifest)
    if branch != 'main':
        proof['review_environment'] = review['id']
    if env.get('REVIEWED'):
        require(proof == json.loads(env['REVIEWED']), 'Release evidence changed during review')
    else:
        with Path(env['GITHUB_OUTPUT']).open('a') as f:
            print('proof=' + json.dumps(proof, separators=(',', ':')), file=f)
            print('run=' + str(run_id), file=f)
        url = env['GITHUB_SERVER_URL'] + '/' + env['GITHUB_REPOSITORY']
        with Path(env['GITHUB_STEP_SUMMARY']).open('a') as f:
            print(f'### {tag} · {branch}\n[CI]({url}/actions/runs/{run_id}) · '
                  f'[Review changes]({url}/compare/{prod}...{sha})\n\n{sha}', file=f)
            if manifest:
                print('Main fix: ' + manifest['main_fix'], file=f)


if __name__ == '__main__':
    run()
