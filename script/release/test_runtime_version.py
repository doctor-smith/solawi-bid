"""Run the actual image startup scripts in temporary directories without Docker."""
import json
from pathlib import Path
import subprocess
import tempfile
import unittest


class RuntimeVersionTest(unittest.TestCase):
    def test_promoted_tag_preserves_each_image_revision(self):
        for component, destination, directive, revision in (
            ('Frontend', '/usr/share/nginx/html/version.json', 'CMD', 'a' * 40),
            ('Backend', '/app/version.json', 'ENTRYPOINT', 'b' * 40),
        ):
            with self.subTest(component=component), tempfile.TemporaryDirectory() as work:
                source = Path(__file__).resolve().parents[2] / 'infrastructure/docker'
                dockerfile = (source / ('Dockerfile-' + component)).read_text()
                self.assertIn(directive + ' ["/usr/local/bin/with-version",', dockerfile)
                script = dockerfile.split("<<'VERSION_SCRIPT' /usr/local/bin/with-version\n")[1]
                script = script.split('\nVERSION_SCRIPT\n')[0]
                self.assertIn('> ' + destination, script)
                script = script.replace('/etc/solyton-', './solyton-').replace(destination, 'version.json')
                root = Path(work)
                (root / 'solyton-commit').write_text(revision + '\n')
                (root / 'solyton-build-version').write_text('v1.0.9.65\n')
                command = ['sh', '-c', script, 'with-version', 'printf', '%s', 'argument with spaces']
                for version in ('v1.1.1', 'v1.1.2', '', None):
                    env = {'GIT_SHA': 'c' * 40}
                    if version is not None:
                        env['APPLICATION_VERSION'] = version
                    result = subprocess.run(command, cwd=root, env=env, capture_output=True,
                                            check=True, text=True)
                    self.assertEqual(result.stdout, 'argument with spaces')
                    self.assertEqual(json.loads((root / 'version.json').read_text()),
                                     dict(commit=revision, version=version or 'v1.0.9.65'))
                result = subprocess.run(command, cwd=root, env={'APPLICATION_VERSION': 'bad"tag'},
                                        capture_output=True)
                self.assertNotEqual(result.returncode, 0)
                self.assertFalse(result.stdout)
