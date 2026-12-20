"""Check the real Actions wiring without reading any credentials."""
import re
import subprocess
import unittest
from pathlib import Path

import yaml


def load(path):
    root = Path(__file__).resolve().parents[2] / ".github"
    return yaml.load((root / path).read_text(), Loader=yaml.BaseLoader)


def run_step(script, **env):
    return subprocess.run(["bash", "-eu", "-c", script], env=env,
                          text=True, capture_output=True)


workflow = load("workflows/release-acceptance.yml")
steps = workflow["jobs"]["acceptance"]["steps"]
action = load("actions/release-acceptance/action.yml")["runs"]["steps"]


class AcceptanceHandoff(unittest.TestCase):
    def test_explicit_caller_contract(self):
        caller = load("workflows/CI.yml")["jobs"]["release-acceptance"]
        main = "github.ref == 'refs/heads/main'"
        hotfix = "startsWith(github.ref, 'refs/heads/hotfix/')"
        signed = f"({main} || {hotfix}) && vars.INT_HANDOFF_ENABLED == 'true'"
        self.assertEqual(caller["with"]["source"], "production-clone")
        guards = {
            "RELEASE_ACCEPTANCE_Q_SNAPSHOT_READER": signed,
            "RELEASE_ACCEPTANCE_Q_SNAPSHOT_IDENTITY": signed,
            "ANON_PROD_SNAPSHOT_URL": hotfix,
            "ACCEPTANCE_TEST_PASSWORD": f"({main} || {hotfix})",
        }
        self.assertEqual(set(workflow["on"]["workflow_call"]["secrets"]), set(guards))
        self.assertEqual(caller["secrets"], {
            key: "${{ " + guard + " && secrets." + key + " || '' }}"
            for key, guard in guards.items()
        })

    def test_hotfix_and_main_use_separate_export_policy(self):
        for step in steps:
            policy = step.get("env", {}).get("PROD_EXPORT_POLICY_SHA")
            if policy:
                self.assertIn("vars.HOTFIX_PROD_EXPORT_POLICY_SHA", policy)
                self.assertIn("vars.PROD_EXPORT_POLICY_SHA", policy)
        jobs = load("workflows/CI.yml")["jobs"]
        for name in ("publish-images", "deploy"):
            matches = [step["env"]["PROD_EXPORT_POLICY_SHA"]
                       for step in jobs[name]["steps"]
                       if "PROD_EXPORT_POLICY_SHA" in step.get("env", {})]
            self.assertEqual(len(matches), 1)
            self.assertIn("vars.HOTFIX_PROD_EXPORT_POLICY_SHA", matches[0])
            self.assertIn("vars.PROD_EXPORT_POLICY_SHA", matches[0])

    def test_release_policy_expressions_handle_skipped_proof(self):
        jobs = load("workflows/CI.yml")["jobs"]
        for name in ("publish-images", "deploy"):
            matches = [step["env"]["PROD_EXPORT_POLICY_SHA"]
                       for step in jobs[name]["steps"]
                       if "PROD_EXPORT_POLICY_SHA" in step.get("env", {})]
            self.assertEqual(len(matches), 1)
            self.assertIn("|| '{}'", matches[0])

    def test_password_reaches_clone_and_suite(self):
        inputs = next(s["with"] for s in steps if s.get("uses") == "./.github/actions/release-acceptance")
        self.assertEqual(inputs["test_password"],
                         "${{ secrets.ACCEPTANCE_TEST_PASSWORD }}")
        clone = next(s for s in action if s.get("uses") == "./.github/actions/acceptance-clone")
        for key in ("test_user", "test_password", "snapshot_url"):
            self.assertEqual(clone["with"][key], "${{ inputs." + key + " }}")
        nested = load("actions/acceptance-clone/action.yml")["runs"]["steps"]
        suite = next(s for s in nested if s.get("id") == "suite")
        self.assertEqual(suite["env"]["TEST_USER_PASSWORD"], "${{ inputs.test_password }}")

    def test_signed_preflight(self):
        check = next(s for s in steps if "HAS_PASSWORD" in s.get("env", {}))
        receive = next(s for s in steps if "int_snapshot.py" in s.get("run", ""))
        self.assertLess(steps.index(check), steps.index(receive))
        self.assertEqual(check["if"], "env.INT_HANDOFF == 'true'")
        self.assertEqual(check["env"]["HAS_PASSWORD"], "${{ secrets.ACCEPTANCE_TEST_PASSWORD != '' }}")
        for user, password, missing in (("true", "true", None), ("true", "false", "ACCEPTANCE_TEST_PASSWORD"),
                                        ("false", "true", "ACCEPTANCE_TEST_USER")):
            result = run_step(check["run"], HAS_USER=user, HAS_PASSWORD=password, PROD_EXPORT_POLICY_SHA="a"*64)
            self.assertEqual(result.returncode, int(bool(missing)), result.stderr)
            if missing:
                self.assertIn(missing, result.stdout)

    def test_signed_configuration_needs_password_but_no_url(self):
        script = re.sub(r"\$\{\{ inputs.config_only.*?\}\}", "false", action[0]["run"])
        for password in ("", "fixture-password"):
            result = run_step(script, INT_HANDOFF="true", DATA_SOURCE="production-clone",
                              GITHUB_REF="refs/heads/main", CONFIG_ID="fixture",
                              SNAPSHOT_SHA="a" * 64, URL="", USERNAME="fixture",
                              PASSWORD=password, GITHUB_STEP_SUMMARY="/dev/null")
            self.assertEqual(result.returncode, int(not password), result.stderr)
            self.assertNotIn("fixture-password", result.stdout + result.stderr)
            if not password:
                self.assertIn("ACCEPTANCE_TEST_PASSWORD", result.stdout)

    def test_signed_rejects_integration_and_missing_pin(self):
        script = re.sub(r"\$\{\{ inputs.config_only.*?\}\}", "false", action[0]["run"])
        for source, pin in (("integration", "a"*64), ("production-clone", "")):
            result = run_step(script, INT_HANDOFF="true", DATA_SOURCE=source,
                              GITHUB_REF="refs/heads/main", SNAPSHOT_SHA=pin,
                              USERNAME="fixture", PASSWORD="fixture", GITHUB_STEP_SUMMARY="/dev/null")
            self.assertNotEqual(result.returncode, 0)


class DeploymentOrder(unittest.TestCase):
    def test_only_clone_job_installs_adapter_after_successful_smoke(self):
        jobs = load("workflows/CI.yml")["jobs"]
        install = [name for name, job in jobs.items() if "install-int-adapter.sh" in str(job)]
        self.assertEqual(install, ["production-clone"])
        clone = jobs["production-clone"]
        self.assertEqual(clone["needs"], ["deploy", "smoke-tests"])
        for condition in ("github.ref == 'refs/heads/main'", "needs.deploy.result == 'success'",
                          "needs.smoke-tests.result == 'success'"):
            self.assertIn(condition, clone["if"])
        acceptance = jobs["release-acceptance"]
        self.assertIn("production-clone", acceptance["needs"])
        self.assertIn("needs.production-clone.result == 'success'", acceptance["if"])
        self.assertIn("startsWith(github.ref, 'refs/heads/hotfix/')", acceptance["if"])

    def test_no_int_predeploy_dump_and_keep_prod_backups(self):
        play = load("../infrastructure/ansible/deploy-application.yml")[0]
        self.assertNotIn("tools.release_contract.q_host", str(play))
        dumps = [t for t in play["tasks"] if "mysqldump" in str(t)]
        self.assertEqual(len(dumps), 2)
        self.assertEqual({t["when"] for t in dumps}, {
            "environment_letter != 'Q'",
            "environment_letter != 'Q' and (backup_system_db | default(false) | bool)"})

    def test_tag_verification_precedes_both_publication_and_deployment(self):
        jobs = load("workflows/CI.yml")["jobs"]
        for name in ("publish-images", "deploy"):
            steps = jobs[name]["steps"]
            checks = [i for i, step in enumerate(steps) if 'check_acceptance.py' in step.get('run', '')]
            self.assertEqual(len(checks), 1)
            step = steps[checks[0]]
            self.assertEqual(step['if'], "github.ref_type == 'tag'")
            if name == 'deploy':
                self.assertIn('gate.py', step['run'])
                self.assertIn('REVIEWED_EVIDENCE', step['env'])
                self.assertEqual(steps[checks[0]+1]['uses'], './.github/actions/deploy-application')
            else:
                self.assertLess(checks[0], next(i for i, x in enumerate(steps) if x.get('id') == 'publish'))

    def test_p_backup_receipt_is_published_last(self):
        play = load('../infrastructure/ansible/backup-database.yml')[0]
        self.assertIn("environment_letter == 'P'", play['tasks'][-1]['when'])
        self.assertIn('acceptance-backup.json', str(play['tasks'][-1]))
        self.assertIn('RELEASE_BACKUP_ID', str(load('../infrastructure/ansible/deploy-application.yml')[0]['tasks'][0]))

