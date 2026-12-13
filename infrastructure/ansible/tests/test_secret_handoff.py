#!/usr/bin/env python3
"""Check CI-to-Ansible secret handling without accessing a server.

Run with: python3 -m unittest discover -s infrastructure/ansible/tests
Requires PyYAML.
"""

import os
from pathlib import Path
import subprocess
import tempfile
import unittest

import yaml


ROOT = Path(__file__).resolve().parents[3]
ACTION = ROOT / ".github/actions/deploy-application/action.yml"
CI = ROOT / ".github/workflows/CI.yml"
BACKUP = ROOT / ".github/workflows/backup-database.yml"
PLAYBOOK = ROOT / "infrastructure/ansible/deploy-application.yml"
SECRET_NAMES = {
    "mysql_password": "DEPLOY_MYSQL_PASSWORD",
    "jwt_secret": "DEPLOY_JWT_SECRET",
    "application_owner_password": "DEPLOY_APPLICATION_OWNER_PASSWORD",
    "smtp_password": "DEPLOY_SMTP_PASSWORD",
    "ghcr_pat": "DEPLOY_GHCR_PAT",
}


def load_yaml(path):
    return yaml.safe_load(path.read_text())


class SecretHandoffTests(unittest.TestCase):
    def test_smoke_domain_matches_deploy_and_rejects_invalid_environment(self):
        jobs = load_yaml(CI)["jobs"]
        deploy = next(step for step in jobs["deploy"]["steps"] if step.get("id") == "collect-env-config")
        smoke = next(step for step in jobs["smoke-tests"]["steps"] if step.get("id") == "smoke-env-config")
        run_smoke = next(step for step in jobs["smoke-tests"]["steps"] if step.get("name") == "Run smoke tests")
        self.assertNotIn("E2E_BASE_URL", run_smoke.get("env", {}))
        self.assertEqual(smoke["env"]["DEPLOY_ENVIRONMENT"], "${{ needs.deploy.outputs.environment }}")
        with tempfile.TemporaryDirectory(dir=ROOT / "infrastructure/ansible/tests") as directory:
            output = Path(directory) / "output"
            for ref, expected in (("refs/tags/v1", "P"), ("refs/heads/main", "Q"), ("refs/heads/task", "D")):
                with self.subTest(environment=expected):
                    output.write_text("")
                    env = os.environ | {"GITHUB_OUTPUT": str(output), "GITHUB_REF": ref}
                    script = deploy["run"]
                    subprocess.run(["bash", "-eo", "pipefail", "-c", script], cwd=ROOT, env=env, check=True)
                    values = dict(line.split("=", 1) for line in output.read_text().splitlines())
                    self.assertEqual(values["environment"], expected)
                    output.write_text("")
                    env = os.environ | {"GITHUB_ENV": str(output), "DEPLOY_ENVIRONMENT": expected}
                    subprocess.run(["bash", "-eo", "pipefail", "-c", smoke["run"]], cwd=ROOT, env=env, check=True)
                    self.assertEqual(dict(line.split("=", 1) for line in output.read_text().splitlines()), {
                        "E2E_BASE_URL": "https://" + values["frontend_domain"],
                        "E2E_BACKEND_URL": "https://" + values["backend_domain"],
                    })
            for invalid in ("", "X", "d"):
                with self.subTest(environment=invalid):
                    output.write_text("")
                    env = os.environ | {"GITHUB_ENV": str(output), "DEPLOY_ENVIRONMENT": invalid}
                    result = subprocess.run(["bash", "-eo", "pipefail", "-c", smoke["run"]], cwd=ROOT, env=env, capture_output=True)
                    self.assertNotEqual(result.returncode, 0)
                    self.assertEqual(output.read_text(), "")

    def test_backup_environment_selection_is_forwarded_to_ansible(self):
        steps = load_yaml(BACKUP)["jobs"]["backup"]["steps"]
        collect = next(step for step in steps if step.get("id") == "collect-env-config")
        setup = next(step for step in steps if step["name"] == "Setup SSH")
        backup = next(step for step in steps if step["name"] == "Run Ansible playbook to deploy application")
        with tempfile.TemporaryDirectory(dir=ROOT / "infrastructure/ansible/tests") as directory:
            temp = Path(directory)
            galaxy = temp / "ansible-galaxy"
            galaxy.write_text("#!/bin/sh\nexit 0\n")
            galaxy.chmod(0o700)
            playbook = temp / "ansible-playbook"
            playbook.write_text(
                "#!/usr/bin/env python3\n"
                "import os, sys\n"
                "expected = 'environment_letter=' + os.environ['EXPECTED_ENVIRONMENT']\n"
                "assert expected in sys.argv, (expected, sys.argv)\n"
                "assert sys.argv[-1].endswith('/backup-database.yml')\n"
            )
            playbook.chmod(0o700)
            env = os.environ.copy()
            env.update({
                "PATH": str(temp) + os.pathsep + env["PATH"],
                "RUNNER_TEMP": str(temp),
                "SERVER_KEY": "fake key",
                "SERVER_ADDRESS": "example.invalid",
                "SERVER_USER": "backup",
            })

            for requested, expected in (("P", "P"), ("Q", "Q"), ("D", "D"), ("", "P")):
                with self.subTest(requested=requested):
                    output = temp / "github-output"
                    output.write_text("")
                    selection_env = env | {
                        "GITHUB_OUTPUT": str(output),
                        "REQUESTED_ENVIRONMENT": requested,
                    }
                    selection_script = collect["run"].replace(
                        '${{inputs.environment}}', '"$REQUESTED_ENVIRONMENT"'
                    )
                    subprocess.run(
                        ["bash", "-eo", "pipefail", "-c", selection_script],
                        cwd=ROOT,
                        env=selection_env,
                        check=True,
                    )
                    selected = dict(line.split("=", 1) for line in output.read_text().splitlines())["environment"]
                    self.assertEqual(selected, expected)

                    subprocess.run(["bash", "-eo", "pipefail", "-c", setup["run"]], cwd=ROOT, env=env, check=True)
                    backup_env = env | {
                        "ENVIRONMENT_LETTER": selected,
                        "EXPECTED_ENVIRONMENT": expected,
                    }
                    subprocess.run(
                        ["bash", "-eo", "pipefail", "-c", backup["run"]],
                        cwd=ROOT,
                        env=backup_env,
                        check=True,
                    )

    def test_action_passes_secrets_in_environment_not_arguments(self):
        steps = load_yaml(ACTION)["runs"]["steps"]
        setup = next(step for step in steps if step["name"] == "Setup SSH")
        deploy = next(step for step in steps if step["name"] == "Run Ansible playbook to deploy application")
        secret = "quote'\" $HOME ; $(false) `false` \\ value"
        with tempfile.TemporaryDirectory(dir=ROOT / "infrastructure/ansible/tests") as directory:
            temp = Path(directory)
            galaxy = temp / "ansible-galaxy"
            galaxy.write_text("#!/bin/sh\nexit 0\n")
            galaxy.chmod(0o700)
            playbook = temp / "ansible-playbook"
            playbook.write_text(
                "#!/usr/bin/env python3\n"
                "import os, sys\n"
                "secret = os.environ['EXPECTED_SECRET']\n"
                "assert all(os.environ[name] == secret for name in os.environ['SECRET_NAMES'].split(','))\n"
                "assert all(secret not in arg for arg in sys.argv)\n"
                "assert all(not any(arg.startswith(name + '=') for name in os.environ['SECRET_KEYS'].split(',')) for arg in sys.argv)\n"
                "assert os.stat(sys.argv[sys.argv.index('--private-key') + 1]).st_mode & 0o777 == 0o600\n"
            )
            playbook.chmod(0o700)
            env = os.environ.copy()
            env.update({
                "PATH": str(temp) + os.pathsep + env["PATH"],
                "RUNNER_TEMP": str(temp),
                "SERVER_KEY": "fake key",
                "SERVER_ADDRESS": "example.invalid",
                "SERVER_USER": "deploy",
                "APPLICATION_VERSION": "test",
                "ENVIRONMENT_LETTER": "D",
                "BACKEND_IMAGE_NAME": "backend:test",
                "FRONTEND_IMAGE_NAME": "frontend:test",
                "FRONTEND_DOMAIN": "example.invalid",
                "BACKEND_DOMAIN": "api.example.invalid",
                "APPLICATION_OWNER_USERNAME": "owner@example.invalid",
                "GHCR_USER": "test",
                "EXPECTED_SECRET": secret,
                "SECRET_NAMES": ",".join(SECRET_NAMES.values()),
                "SECRET_KEYS": ",".join(SECRET_NAMES),
            })
            for name in SECRET_NAMES.values():
                env[name] = secret
            subprocess.run(["bash", "-eo", "pipefail", "-c", setup["run"]], cwd=ROOT, env=env, check=True)
            subprocess.run(["bash", "-eo", "pipefail", "-c", deploy["run"]], cwd=ROOT, env=env, check=True)
            self.assertFalse((temp / "solawi-deploy-key.pem").exists())
        for key, name in SECRET_NAMES.items():
            self.assertEqual(deploy["env"][name], "${{ inputs." + key + " }}")

    def test_playbook_looks_up_secrets_and_censors_sensitive_tasks(self):
        play = load_yaml(PLAYBOOK)[0]
        for key, name in SECRET_NAMES.items():
            self.assertEqual(play["vars"][key], "{{ lookup('env', '" + name + "') }}")
        for task in play["tasks"]:
            module = next((key for key in task if key.startswith("community.docker.")), "")
            if module in {"community.docker.docker_login", "community.docker.docker_container_info"}:
                self.assertTrue(task.get("no_log"), task["name"])
            if module == "community.docker.docker_container" and "backend" in task["name"].lower():
                self.assertTrue(task.get("no_log"), task["name"])
            if module == "community.docker.docker_container" and "database container" in task["name"].lower():
                self.assertTrue(task.get("no_log"), task["name"])

    def test_workflows_do_not_write_secrets_to_outputs(self):
        ci = load_yaml(CI)
        backup = load_yaml(BACKUP)
        for workflow in (ci, backup):
            for job in workflow["jobs"].values():
                for step in job.get("steps", []):
                    run = step.get("run", "")
                    if "GITHUB_OUTPUT" in run:
                        self.assertNotIn("secrets.", run)
        deploy = next(step for step in ci["jobs"]["deploy"]["steps"] if step.get("uses") == "./.github/actions/deploy-application")
        for key in ("mysql_password", "jwt_secret", "application_owner_password"):
            self.assertIn("secrets[format(", deploy["with"][key])
        self.assertNotIn("mysql_password", BACKUP.read_text())


if __name__ == "__main__":
    unittest.main()