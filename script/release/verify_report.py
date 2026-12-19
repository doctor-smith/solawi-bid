"""Refuse tag promotion unless the push CI produced complete evidence."""
import json
import os
from pathlib import Path
from shadow import inventory


def validate(data, proof, images, registry):
    branch = proof['branch']
    expected = inventory()
    cases = data.get('cases',{})
    valid = (
        data.get('schema') == 1 and data.get('status') == 'PASSED'
        and data.get('sha') == data.get('suite') == proof['sha'] == images['sha']
        and data.get('attempt') == str(proof['attempt'])
        and data.get('run') == str(proof['run'])
        and data.get('line') == 'refs/heads/' + branch
        and data.get('source') == 'production-clone'
        and data.get('snapshot') and data.get('config')
        and all(data.get(c) == f'{registry}/{c}@{images[c]}' for c in ('frontend','backend'))
        and set(cases) == set(expected)
        and all(cases[k].get('id') == k and cases[k].get('actual') == 'PASSED'
                and cases[k].get('miss') is False for k in expected)
    )
    if not valid:
        raise SystemExit('Missing or inconsistent Release Acceptance proof')


if __name__ == '__main__':
    root=Path(os.environ['RUNNER_TEMP'])
    validate(json.loads((root/'evidence/report.json').read_text()), json.loads(os.environ['PROOF']),
             json.loads((root/'candidate/images.json').read_text()), 'ghcr.io/'+os.environ['GITHUB_REPOSITORY'].lower())
