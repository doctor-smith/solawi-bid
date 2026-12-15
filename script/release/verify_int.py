"""Verify the independently signed INT snapshot binding at promotion."""
import json
import os
from pathlib import Path
import subprocess
import tempfile
import time

from int_snapshot import require, validate, verify_producer


def verify(root, proof, public):
    with tempfile.TemporaryDirectory() as temp:
        key = Path(temp)/"public"
        key.write_text(public.strip()+"\n")
        subprocess.run(["openssl", "pkeyutl", "-verify", "-rawin", "-pubin",
                        "-inkey", key, "-in", root/"snapshot.json",
                        "-sigfile", root/"snapshot.sig"], check=True)
    data = json.loads((root/"snapshot.json").read_bytes())
    report = json.loads((root/"report.json").read_bytes())
    validate(data, proof["sha"], int(proof["run"]), int(proof["attempt"]))
    verify_producer(data, os.environ["PROD_EXPORT_PUBLIC"], os.environ["PROD_EXPORT_POLICY_SHA"])
    require(time.time() < data["until"])
    require(report["attempt"] == str(proof["attempt"]))
    for field in ("snapshot", "config", "receipt", "backupId"):
        require(report[field] == data[field])


if __name__ == "__main__":
    verify(Path(os.environ["RUNNER_TEMP"])/"evidence", json.loads(os.environ["PROOF"]),
           os.environ["Q_ATTEST_PUBLIC"])
