import base64
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile
import unittest


class InstallTest(unittest.TestCase):
    def test_pinned_main_only(self):
        script = Path(__file__).resolve().parents[1] / "install-int-adapter.sh"
        with tempfile.TemporaryDirectory() as folder:
            tmp = Path(folder)
            ssh = tmp / "ssh"
            ssh.write_text("""#!/bin/bash
set -eu
test -z "${SERVER_KEY:-}${Q_ADAPTER_B64:-}"
[[ "$*" == *"StrictHostKeyChecking=yes"* ]]
cat > "$TMPDIR/delivered"
echo hidden-installation-output
openssl genpkey -algorithm ED25519 | openssl pkey -pubout
""")
            ssh.chmod(0o700)
            package = b"fixture-archive"
            env = dict(os.environ, PATH=folder+":"+os.environ["PATH"], TMPDIR=folder,
                       SERVER_KEY="fixture-admin-key", SERVER_ADDRESS="example.invalid",
                       SERVER_USER="installer", Q_KNOWN_HOSTS="fixture",
                       Q_ADAPTER_B64=base64.b64encode(package).decode(),
                       Q_ADAPTER_SHA256=hashlib.sha256(package).hexdigest(),
                       GITHUB_REF="refs/heads/main", GITHUB_REPOSITORY="doctor-smith/solawi-bid")
            def run(**changes):
                return subprocess.run(["bash", script], env=dict(env, **changes), capture_output=True)
            for change in (dict(GITHUB_REF="refs/tags/v1"), dict(Q_ADAPTER_SHA256="0"*64),
                           dict(Q_KNOWN_HOSTS=""), dict(GITHUB_REPOSITORY="other/repo")):
                self.assertNotEqual(run(**change).returncode, 0)
                self.assertFalse((tmp/"delivered").exists())
            result = run()
            self.assertEqual(result.returncode, 0)
            self.assertEqual((tmp/"delivered").read_bytes(), package)
            self.assertIn(b"PUBLIC KEY", result.stdout)
            self.assertNotIn(b"hidden-installation", result.stdout)
            self.assertEqual(sorted(p.name for p in tmp.iterdir()), ["delivered", "ssh"])
