import io
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch, Mock

from int_snapshot import validate, receive, login_sql


class HandoffTest(unittest.TestCase):
    def test_exact_attempt(self):
        data = dict(schema=1, source="production-clone", run=12, attempt=3, sha="a"*40, tables=62,
                    snapshot="b"*64, ciphertext="c"*64, receipt="d"*64, config="e"*64)
        validate(data, "a"*40, 12, 3)
        for key, wrong in (("source", "integration"), ("source", "synthetic"), ("sha", "f"*40), ("run", 13),
                           ("attempt", 2), ("receipt", ""), ("tables", 0)):
            with self.assertRaises(ValueError):
                validate(dict(data, **{key: wrong}), "a"*40, 12, 3)

    def test_truncation(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaises(ValueError):
                receive(io.BytesIO((5).to_bytes(8, "big")+b"bad"), Path(tmp))

    def test_clone_login(self):
        with tempfile.TemporaryDirectory() as tmp, patch.dict(os.environ, TEST_USER="test",
                TEST_USER_PASSWORD="synthetic-test"), patch("int_snapshot.subprocess.run",
                return_value=Mock(stdout="clone:$2y$10$"+"a"*53)) as bcrypt, patch("builtins.print") as out:
            path = Path(tmp)/"dump"
            path.write_text("-- smoke-id "+"AB"*16+"\n")
            login_sql(path)
            sql = out.call_args.args[0]
            self.assertIn("HEX(id)='"+"AB"*16+"'", sql)
            self.assertIn("$2a$10$", sql)
            self.assertNotIn("synthetic-test", sql)
            self.assertNotIn("synthetic-test", str(bcrypt.call_args.args))


class AttemptTest(unittest.TestCase):
    deploy = ("Deploy Application", "success")
    smoke = ("Smoke Tests", "success")

    def resolve(self, *history):
        from int_attempt import deployment_attempt
        with patch("int_attempt.jobs_for_attempt", side_effect=lambda run, n: history[n-1]):
            return deployment_attempt(12, len(history))

    def test_partial_and_full_retries(self):
        both = [self.deploy, self.smoke]
        self.assertEqual(self.resolve(both, [], []), 1)
        self.assertEqual(self.resolve([self.deploy, ("Smoke Tests", "failure")], [self.smoke]), 1)
        self.assertEqual(self.resolve(both, both), 2)

    def test_never_fall_back(self):
        for jobs in ([self.deploy], [("Deploy Application", "failure")],
                     [("Smoke Tests", "failure")], [self.deploy, self.deploy, self.smoke],
                     [("Deploy Application", None)], [("Deploy Application", "skipped")]):
            with self.assertRaises(ValueError):
                self.resolve([self.deploy, self.smoke], jobs)
        with self.assertRaises(ValueError):
            self.resolve([self.smoke])

    def test_jobs_api(self):
        from int_attempt import jobs_for_attempt
        with patch.dict(os.environ, GITHUB_REPOSITORY="owner/repo"), patch(
                "int_attempt.subprocess.run", return_value=Mock(
                    stdout='["Deploy Application","success"]\n["Smoke Tests","success"]\n')) as api:
            self.assertEqual(jobs_for_attempt(12, 3), [list(self.deploy), list(self.smoke)])
            self.assertIn("repos/owner/repo/actions/runs/12/attempts/3/jobs?per_page=100",
                          api.call_args.args[0])


class DiagnosticTest(unittest.TestCase):
    def test_sensitive_details_suppressed(self):
        import subprocess
        from int_snapshot import SnapshotError, stage
        for error, expected in ((ValueError("private"), "failed"),
                                (subprocess.CalledProcessError(1, "private"), "code 1"),
                                (subprocess.TimeoutExpired("private", 600), "timed out")):
            with self.assertRaisesRegex(SnapshotError, "signature.*" + expected) as caught:
                with stage("configuration"), stage("signature"):
                    raise error
            self.assertNotIn("private", str(caught.exception))

    def test_empty_ssh_response(self):
        from int_snapshot import download, SnapshotError
        with patch("int_snapshot.subprocess.Popen") as popen:
            process = popen.return_value.__enter__.return_value
            process.stdout.__enter__.return_value.peek.return_value = b""
            process.wait.return_value = 255
            with self.assertRaisesRegex(SnapshotError, "SSH.*255"):
                download(Path("."), "example.invalid", 12, 3)


class ProducerSignatureTest(unittest.TestCase):
    def test_pinned_producer_and_policy(self):
        import json
        import subprocess
        from int_snapshot import verify_producer
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            key, msg = root/"key", root/"payload"
            subprocess.run(["openssl", "genpkey", "-algorithm", "Ed25519", "-out", key], check=True)
            public = subprocess.check_output(["openssl", "pkey", "-in", key, "-pubout"], text=True)
            data = dict(snapshot="c"*64, config="a"*64, until=200, run=12, attempt=3)
            msg.write_text(json.dumps(data, sort_keys=True))
            data["producer_sig"] = subprocess.check_output(
                ["openssl", "pkeyutl", "-sign", "-rawin", "-inkey", key, "-in", msg]).hex()
            verify_producer(data, public, "a"*64)
            with self.assertRaises(ValueError):
                verify_producer(data, public, "b"*64)
            with self.assertRaises(subprocess.CalledProcessError):
                verify_producer(dict(data, attempt=4), public, "a"*64)
