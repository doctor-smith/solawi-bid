import io
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch, Mock

from int_snapshot import validate, receive, login_sql


class HandoffTest(unittest.TestCase):
    def test_exact_attempt(self):
        data = dict(schema=1, source="integration", run=12, attempt=3, sha="a"*40, tables=62,
                    snapshot="b"*64, ciphertext="c"*64, receipt="d"*64, config="e"*64)
        validate(data, "a"*40, 12, 3)
        for key, wrong in (("source", "synthetic"), ("sha", "f"*40), ("run", 13),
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
