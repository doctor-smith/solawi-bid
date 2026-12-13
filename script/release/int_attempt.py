"""Find the deployment that produced the snapshot for a verified CI push."""
import json
import os
import subprocess


def jobs_for_attempt(run, attempt):
    repo = os.environ["GITHUB_REPOSITORY"]
    endpoint = f"repos/{repo}/actions/runs/{run}/attempts/{attempt}/jobs?per_page=100"
    result = subprocess.run(["gh", "api", endpoint, "--paginate", "--jq",
                             ".jobs[] | [.name, .conclusion] | @json"],
                            check=True, text=True, stdout=subprocess.PIPE)
    return [json.loads(line) for line in result.stdout.splitlines()]


def deployment_attempt(run, latest):
    # A smoke-only retry can qualify a previous deploy. Never cross a newer deploy.
    smoke_ok = False
    for attempt in range(latest, 0, -1):
        jobs = jobs_for_attempt(run, attempt)
        for name in ("Smoke Tests", "Deploy Application"):
            results = [status for job, status in jobs if job == name]
            if not results or (name == "Smoke Tests" and smoke_ok):
                continue
            if results != ["success"]:
                raise ValueError(f"Expected one successful {name} in attempt {attempt}")
            if name == "Smoke Tests":
                smoke_ok = True
            elif smoke_ok:
                return attempt
            else:
                raise ValueError(f"No successful smoke tests for deployment {attempt}")
    raise ValueError("No deployment found for this push")


if __name__ == "__main__":
    try:
        print(deployment_attempt(int(os.environ["RUN"]), int(os.environ["LATEST"])))
    except (ValueError, subprocess.CalledProcessError) as error:
        raise SystemExit(f"Cannot resolve INT deployment: {error}") from None
