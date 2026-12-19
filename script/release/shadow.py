"""Always run every test. Compare observed outcomes to conservative predictions."""
import json
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def reason(case, current, previous, force=False):
    if force or case['priority'] == 'P0' or case['always']:
        return 'mandatory'
    if not isinstance(previous, dict) or previous.get('status') != 'PASSED':
        return 'no-green-baseline'
    for key in ('schema', 'line', 'source', 'snapshot', 'frontend', 'backend', 'config', 'suite'):
        if not current.get(key) or previous.get(key) != current[key]:
            return 'changed-or-unknown-' + key
    prior = previous.get('cases')
    item = prior.get(case['id']) if isinstance(prior, dict) else None
    if not isinstance(item, dict) or item.get('actual') != 'PASSED':
        return 'no-valid-result'
    return 'would-reuse'


def inventory():
    cases = {}
    pattern = (r'@ReleaseAcceptance\("([A-Z]+-\d+)", ReleasePriority\.(P[012]), '
               r'\[([^\]]+)\](?:, (?:alwaysRun = )?(true|false))?\)\s+@Test\s+fun (\w+)\(')
    for file in Path('e2e/src/test/kotlin').rglob('*.kt'):
        code = file.read_text()
        matches = re.findall(pattern, code)
        if len(matches) != code.count('@ReleaseAcceptance('):
            raise ValueError('Unrecognized release metadata')
        for key, priority, modules, always, method in matches:
            if key in cases:
                raise ValueError('Duplicate ID')
            cases[key] = dict(id=key, priority=priority, modules=json.loads('['+modules+']'),
                              always=always=='true', method=method, owner=file.stem)
    if not cases:
        raise ValueError('No acceptance tests')
    return cases


def report():
    env = os.environ
    current = dict(schema=1, line=env['GITHUB_REF'], sha=env['GITHUB_SHA'],
                   source=env['DATA_SOURCE'], backupId=env.get('ACCEPTED_BACKUP_ID'), snapshot=env.get('SNAPSHOT_SHA',''),
                   frontend=env.get('FRONTEND_IMAGE',''), backend=env.get('BACKEND_IMAGE',''),
                   config=env.get('CONFIG_ID',''), suite=env['GITHUB_SHA'],
                   run=env['GITHUB_RUN_ID'], attempt=env['GITHUB_RUN_ATTEMPT'], status='BLOCKED', cases={})
    try:
        previous = json.loads(Path('prior/report.json').read_text())
    except (OSError, ValueError):
        previous = {}
    if env.get("INT_HANDOFF") == "true":
        current.update(receipt=env.get("Q_RECEIPT"), attempt=env.get("Q_ATTEMPT"))
    cases = inventory()
    observed = {}
    for file in Path('e2e/build/test-results/releaseAcceptanceTest').glob('TEST-*.xml'):
        for node in ET.parse(file).iter('testcase'):
            name = (node.get('classname','').split('.')[-1], node.get('name','').removesuffix('()'))
            if name in observed:
                raise ValueError('Duplicate result')
            observed[name] = ('FAILED' if node.find('failure') is not None or node.find('error') is not None
                              else 'BLOCKED' if node.find('skipped') is not None else 'PASSED')
    for key, case in cases.items():
        case['decision'] = reason(case,current,previous,env.get('FORCE_FULL')=='true')
        case['actual'] = observed.pop((case['owner'],case['method']), 'BLOCKED')
        case['miss'] = case['decision']=='would-reuse' and case['actual']!='PASSED'
    current['cases'] = cases
    states = {c['actual'] for c in cases.values()}
    if 'FAILED' in states or env.get('INTEGRITY')=='failed':
        current['status']='FAILED'
    elif states=={'PASSED'} and not observed and env.get('COMPLETE')=='true':
        current['status']='PASSED'
    Path('report.json').write_text(json.dumps(current,indent=2))
    with open(env['GITHUB_STEP_SUMMARY'],'a') as f:
        print('### Release acceptance · '+current['status'],file=f)
        print('|ID|Priority|Prediction|Observed|Miss|\n|---|---|---|---|---|',file=f)
        for c in cases.values():
            print('|{id}|{priority}|{decision}|{actual}|{miss}|'.format(**c),file=f)
    if current['status']!='PASSED':
        sys.exit(1)


if __name__ == '__main__':
    report()
