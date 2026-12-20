"""Consume an operator-signed decision. Never accept a missing or stale response."""
import base64
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time
from urllib.error import HTTPError
from urllib.parse import urlsplit
from urllib.request import build_opener, HTTPRedirectHandler

from gate import require


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def request(env, phase):
    proof = json.loads(env['PROOF'])
    require(phase in ('initial', 'final') and env['GITHUB_REF'] == 'refs/tags/' + proof['tag']
            and proof['sha'] == env['GITHUB_SHA'], 'Invalid release context')
    execution = env['GITHUB_RUN_ID'] + '-' + env['GITHUB_RUN_ATTEMPT']
    require(re.fullmatch('[1-9][0-9]*-[1-9][0-9]*', execution), 'Invalid release attempt')
    images = {key: env[key.upper()+'_IMAGE'] for key in ('frontend','backend')}
    for key, image in images.items():
        prefix = 'ghcr.io/' + env['GITHUB_REPOSITORY'].lower() + '/' + key + '@sha256:'
        require(re.fullmatch(re.escape(prefix)+'[a-f0-9]{64}', image), 'Invalid deployment image')
    require(re.fullmatch('[0-9a-f]{64}', env['EVIDENCE']), 'Missing acceptance binding')
    return dict(repository=env['GITHUB_REPOSITORY'], execution=execution,
                proof=proof, images=images, evidence=env['EVIDENCE'], phase=phase)


def wait_for_response(path):
    # The independent Ops worker observes the running job asynchronously.
    opener = build_opener(NoRedirect)
    deadline = time.monotonic() + 90
    while True:
        try:
            return opener.open(path, timeout=10)
        except HTTPError as exc:
            exc.close()
            if exc.code != 404 or time.monotonic() + 3 >= deadline:
                raise
            time.sleep(3)


def fetch(env, req):
    endpoint = env['OPS_DECISION_URL']
    url = urlsplit(endpoint)
    require(url.scheme == 'https' and url.hostname and not url.username
            and not url.query and not url.fragment, 'Invalid Ops URL')
    path = endpoint.rstrip('/') + '/' + req['execution'] + '/' + req['phase'] + '.json'
    with wait_for_response(path) as response:
        raw = response.read(65537)
        require(response.status == 200 and len(raw) <= 65536, 'Missing Ops decision')
    envelope = json.loads(raw)
    body = base64.b64decode(envelope['message'], validate=True)
    signature = base64.b64decode(envelope['signature'], validate=True)
    require(len(signature) == 64, 'Invalid Ops signature')
    with tempfile.TemporaryDirectory() as root:
        key, msg, sig = (Path(root)/k for k in ('key','msg','sig'))
        key.write_text(env['OPS_DECISION_PUBLIC'])
        msg.write_bytes(body)
        sig.write_bytes(signature)
        subprocess.run(['openssl','pkeyutl','-verify','-rawin','-pubin','-inkey',key,
                        '-in',msg,'-sigfile',sig], check=True, capture_output=True)
    return json.loads(body)


def validate(req, ticket, previous, review, now):
    require(ticket['request'] == req and type(ticket['issued']) is int
            and type(ticket['expires']) is int and ticket['issued'] <= now < ticket['expires']
            and now - ticket['issued'] < 60, 'Stale or mismatched Ops evidence')
    expected = 'PASSED' if req['proof']['branch'] == 'main' else 'REVIEW_REQUIRED'
    require(ticket['decision'] == expected and re.fullmatch('[0-9a-f]{64}',ticket['binding']),
            'No matching Ops decision')
    stable = {k:ticket[k] for k in ('decision','binding','expires','review_environment')}
    require(req['proof'].get('review_environment') == stable['review_environment'],
            'Review environment changed')
    require((expected == 'PASSED' and stable['review_environment'] is None) or
            (expected == 'REVIEW_REQUIRED' and type(stable['review_environment']) is int
             and stable['review_environment'] > 0), 'Invalid review environment')
    if req['phase'] == 'final':
        required = 'skipped' if expected == 'PASSED' else 'success'
        require(stable == previous and review == required and ticket['review_job'] == required
                and ticket['authorized'] is True, 'Missing or changed final authorization')
    else:
        require(ticket['authorized'] is False, 'Premature deployment authorization')
    return stable


def run(env, phase):
    req = request(env, phase)
    ticket = fetch(env, req)
    previous = json.loads(env['INITIAL']) if phase == 'final' else None
    state = validate(req, ticket, previous, env.get('REVIEW_JOB'), time.time())
    if phase == 'initial':
        with open(env['GITHUB_OUTPUT'], 'a') as out:
            print('decision='+state['decision'], file=out)
            print('initial='+json.dumps(state, separators=(',',':')), file=out)
        with open(env['GITHUB_STEP_SUMMARY'], 'a') as log:
            print("### Ops",state['decision'],file=log)
            print('Remaining seconds:',int(state['expires']-time.time()),file=log)
            if state['review_environment']:
                print('Compare the backport with the main fix. Prefix your review reason with',file=log)
                print('`SMA-658',req['execution'],state['binding']+'`',file=log)


if __name__ == '__main__':
    try:
        run(os.environ, sys.argv[1])
    except (Exception, SystemExit):
        raise SystemExit('BLOCKED: Ops decision unavailable, invalid, stale or inconsistent')
