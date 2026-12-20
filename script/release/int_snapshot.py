"""Receive the signed anonymized production clone for a single CI attempt."""
from contextlib import contextmanager
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time


class SnapshotError(Exception):
    """Only fixed stage names and numeric exit codes may reach the log."""


@contextmanager
def stage(name):
    try:
        yield
    except SnapshotError:
        raise
    except subprocess.CalledProcessError as error:
        raise SnapshotError(f"{name} exited with code {error.returncode}") from None
    except subprocess.TimeoutExpired:
        raise SnapshotError(f"{name} timed out") from None
    except Exception as error:
        raise SnapshotError(f"{name} failed ({type(error).__name__})") from None


def require(condition):
    if not condition:
        raise ValueError("Invalid snapshot")


def fingerprint(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def validate(data, sha, run, attempt):
    require(type(data["schema"]) is int and data["schema"] == 1)
    require(data["source"] == "production-clone" and data["sha"] == sha)
    require(type(data["run"]) is int and data["run"] == run)
    require(type(data["attempt"]) is int and data["attempt"] == attempt)
    require(type(data["tables"]) is int and data["tables"] > 0)
    for field in ("snapshot", "ciphertext", "config", "receipt"):
        require(re.fullmatch("[0-9a-f]{64}", data[field]))


def verify_producer(data, public, policy):
    require(re.fullmatch("[0-9a-f]{64}", policy) and data["config"] == policy)
    require(type(data["until"]) is int and data["until"] > 0)
    payload = dict(data)
    signature = bytes.fromhex(payload.pop("producer_sig"))
    require(len(signature) == 64)
    with tempfile.TemporaryDirectory() as temp:
        root = Path(temp)
        (root/"producer").write_text(public.strip()+"\n")
        (root/"payload").write_text(json.dumps(payload, sort_keys=True))
        (root/"signature").write_bytes(signature)
        subprocess.run(["openssl", "pkeyutl", "-verify", "-rawin", "-pubin",
                        "-inkey", root/"producer", "-in", root/"payload",
                        "-sigfile", root/"signature"], check=True, timeout=15,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def receive(stream, folder):
    for name in ("snapshot.json", "snapshot.age", "snapshot.sig"):
        header = stream.read(8)
        size = int.from_bytes(header, "big")
        require(len(header) == 8 and 0 < size <= (8 * 1024**3 if name.endswith(".age") else 8192))
        with (folder / name).open("xb") as target:
            while size:
                block = stream.read(min(size, 1048576))
                require(block)
                target.write(block)
                size -= len(block)
    require(not stream.read(1))


def download(folder, host, run, attempt):
    deadline = time.monotonic() + 2100
    while True:
        args = ["timeout", "600", "ssh", "-F", "/dev/null", "-T", "-i", str(folder/"key"),
                "-oStrictHostKeyChecking=yes", "-oHostKeyAlgorithms=ssh-ed25519",
                "-oGlobalKnownHostsFile=/dev/null", "-oUserKnownHostsFile=" + str(folder/"hosts"),
                "-oConnectTimeout=15", "-oBatchMode=yes", "-oIdentitiesOnly=yes",
                "-oIdentityAgent=none", "qbridge@" + host, f"{run}-{attempt}"]
        with subprocess.Popen(args, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                              stderr=subprocess.DEVNULL) as process:
            with process.stdout as stream:
                if stream.peek(1):
                    with stage("snapshot framing"):
                        receive(stream, folder)
                    code = process.wait()
                    if code:
                        raise SnapshotError(f"SSH after transfer exited with code {code}")
                    return
            code = process.wait()
            if code != 44:
                raise SnapshotError(f"SSH returned no snapshot (exit {code})")
            if time.monotonic() >= deadline:
                raise SnapshotError("snapshot unavailable after waiting (exit 44)")
        time.sleep(20)


def fetch():
    os.umask(0o077)
    env = os.environ
    require((env["GITHUB_REF"] == "refs/heads/main" or re.fullmatch(r"refs/heads/hotfix/SMA-[1-9][0-9]*-v[0-9]+(?:\.[0-9]+){2,3}", env["GITHUB_REF"])) and env["DATA_SOURCE"] == "production-clone")
    host = env["Q_HOST"]
    require(re.fullmatch("[A-Za-z0-9][A-Za-z0-9.-]*", host))
    with tempfile.TemporaryDirectory(dir=env["RUNNER_TEMP"]) as tmp:
        folder = Path(tmp)
        for file, name in (("key", "Q_SNAPSHOT_READER"), ("identity", "Q_SNAPSHOT_IDENTITY"),
                           ("hosts", "Q_KNOWN_HOSTS"), ("public", "Q_ATTEST_PUBLIC")):
            value = env.pop(name).strip()
            require(value)
            (folder/file).write_text(value + "\n")
        require(env["PROD_EXPORT_PUBLIC"].strip())
        if env.get("CONFIG_ONLY") == "true":
            return
        run = int(env.get("CANDIDATE_RUN") or env["GITHUB_RUN_ID"])
        attempt = int(env["CANDIDATE_ATTEMPT"])
        require(run > 0 and attempt > 0)
        with stage("SSH download"):
            download(folder, host, run, attempt)
        meta = folder/"snapshot.json"
        with stage("snapshot signature"):
            subprocess.run(["openssl", "pkeyutl", "-verify", "-rawin", "-pubin",
                            "-inkey", folder/"public", "-in", meta, "-sigfile", folder/"snapshot.sig"],
                           check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        with stage("signed metadata and run binding"):
            data = json.loads(meta.read_bytes())
            validate(data, env["GITHUB_SHA"], run, attempt)
        with stage("independent production signature, policy and expiry"):
            verify_producer(data, env["PROD_EXPORT_PUBLIC"], env["PROD_EXPORT_POLICY_SHA"])
            require(time.time() < data["until"])
        with stage("ciphertext checksum"):
            require(fingerprint(folder/"snapshot.age") == data["ciphertext"])
        sql = folder/"snapshot.sql"
        with stage("snapshot decryption"):
            subprocess.run(["age", "-d", "-i", folder/"identity", "-o", sql, folder/"snapshot.age"],
                           check=True, timeout=600, stderr=subprocess.DEVNULL)
        with stage("SQL checksum"):
            require(fingerprint(sql) == data["snapshot"])
        with stage("verified snapshot export"):
            target = Path(env["RUNNER_TEMP"])/"verified-production.sql"
            os.link(sql, target)
            for file in ("snapshot.json", "snapshot.sig"):
                os.link(folder/file, Path(env["RUNNER_TEMP"])/file)
            with open(env["GITHUB_ENV"], "a") as out:
                require(re.fullmatch(r"absent|[1-9][0-9]*-[1-9][0-9]*", data["backupId"]))
                print("ACCEPTED_BACKUP_ID=" + data["backupId"], file=out)
                print("SNAPSHOT_SHA=" + data["snapshot"], file=out)
                print("CONFIG_ID=" + data["config"], file=out)
                print("Q_RECEIPT=" + data["receipt"], file=out)
                print("Q_ATTEMPT=" + str(attempt), file=out)


def login_sql(path):
    # The login hash is generated for the isolated clone only.
    with path.open("rb") as dump:
        dump.seek(max(0, path.stat().st_size - 100))
        line = dump.read().splitlines()[-1].decode("ascii")
    match = re.fullmatch(r"-- smoke-id ([A-F0-9]{32}|[A-F0-9]{72})", line)
    require(match)
    user = os.environ.pop("TEST_USER")
    password = os.environ.pop("TEST_USER_PASSWORD")
    require(0 < len(user) <= 100 and 0 < len(password.encode()) <= 72)
    require(not any(c in password for c in "\r\n\x00"))
    encoded = subprocess.run(["htpasswd", "-niBC", "10", "clone"], input=password+"\n",
                             text=True, capture_output=True, check=True).stdout.strip()
    require(re.fullmatch(r"clone:\$2y\$10\$[./A-Za-z0-9]{53}", encoded))
    hashed = encoded.split(":", 1)[1].replace("$2y$", "$2a$")
    print(f"UPDATE users SET username=UNHEX('{user.encode().hex()}'), password='{hashed}' "
          f"WHERE HEX(id)='{match[1]}' AND password='[REDACTED]'; SELECT ROW_COUNT();")


if __name__ == "__main__":
    try:
        if len(sys.argv) == 1:
            with stage("INT configuration"):
                fetch()
        else:
            with stage("clone identity"):
                login_sql(Path(sys.argv[1]))
    except SnapshotError as error:
        sys.exit(f"INT handoff rejected: {error}")

