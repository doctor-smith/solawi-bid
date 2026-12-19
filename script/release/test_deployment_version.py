"""Run the actual CI version step against disposable Git refs (SMA-656)."""
import os
from pathlib import Path
import subprocess
import tempfile
import textwrap
import unittest

WORKFLOW = Path(__file__).resolve().parents[2] / '.github/workflows/CI.yml'


class DeploymentVersionTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.git('init', '-q', '-b', 'main')
        self.git('config', 'user.name', 'CI')
        self.git('config', 'user.email', 'ci@example.invalid')
        self.git('commit', '--allow-empty', '-qm', 'base')
        self.git('tag', '-a', 'v1.1.0', '-m', 'base')
        self.git('remote', 'add', 'origin', str(self.root))

    def git(self, *args):
        subprocess.run(['git', *args], cwd=self.root, check=True)

    def version(self, ref):
        step = WORKFLOW.read_text().split('id: version\n', 1)[1]
        script = step.split('run: |\n', 1)[1].split('\n  detect-changes:', 1)[0]
        output = self.root / 'output'
        env = dict(os.environ, GITHUB_REF=ref, GITHUB_REF_NAME=ref.split('/', 2)[2],
                   GITHUB_OUTPUT=str(output))
        subprocess.run(['bash', '-c', textwrap.dedent(script)], cwd=self.root,
                       env=env, check=True, capture_output=True)
        return output.read_text().strip()

    def test_prod_uses_push_name_even_with_peeled_local_tag(self):
        self.git('tag', '-a', 'v1.1.1', '-m', 'deployment')
        self.git('clone', '-q', '--bare', '.', 'remote.git')
        self.git('remote', 'set-url', 'origin', str(self.root / 'remote.git'))
        self.git('update-ref', 'refs/tags/v1.1.1', 'HEAD')
        self.assertEqual(self.version('refs/tags/v1.1.1'), 'version=v1.1.1')

    def test_int_uses_main(self):
        self.git('commit', '--allow-empty', '-qm', 'next')
        self.git('tag', '-a', 'v1.1.1', '-m', 'next')
        self.assertEqual(self.version('refs/heads/main'), 'version=v1.1.1')

    def test_dev_ignores_feature_tag(self):
        self.git('checkout', '-qb', 'feature')
        self.git('commit', '--allow-empty', '-qm', 'feature')
        self.git('tag', 'v9.0.0')
        self.assertEqual(self.version('refs/heads/feature'), 'version=v1.1.0')
