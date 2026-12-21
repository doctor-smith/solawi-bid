import unittest
from ops_decision import validate


class OpsDecisionTests(unittest.TestCase):
    def test_closed_on_unexpected_review_or_evidence(self):
        for main in (False, True):
            proof = dict(branch="main") if main else dict(branch="hotfix/example",review_environment=8)
            req = dict(proof=proof,phase="initial",execution="100-2")
            ticket = dict(request=req,decision="PASSED" if main else "REVIEW_REQUIRED",binding="a"*64,
                          issued=100,expires=300,authorized=False,review_environment=None if main else 8)
            state = validate(req,ticket,None,None,100)
            result = "skipped" if main else "success"
            req = dict(req,phase="final")
            ticket.update(request=req,review_job=result,authorized=True)
            self.assertEqual(state,validate(req,ticket,state,result,101))
            for job in ("failure","cancelled","",None,"success" if main else "skipped"):
                with self.assertRaises(SystemExit):
                    validate(req,ticket,state,job,101)
            for change in (dict(authorized=False),dict(binding="b"*64),dict(expires=100),
                           dict(issued=41),dict(decision="BLOCKED"),dict(request=dict(req,execution="100-1"))):
                with self.assertRaises(SystemExit):
                    validate(req,dict(ticket,**change),state,result,101)

    def test_workflow_connections(self):
        from pathlib import Path
        import yaml
        workflow = Path(__file__).resolve().parents[2]/".github/workflows/CI.yml"
        jobs = yaml.load(workflow.read_text(), Loader=yaml.BaseLoader)["jobs"]
        self.assertEqual(jobs["hotfix-review"]["environment"], "Production-Review")
        self.assertIn("== 'REVIEW_REQUIRED'", jobs["hotfix-review"]["if"])
        deploy = jobs["deploy"]
        self.assertTrue({"ops-decision","hotfix-review"} <= set(deploy["needs"]))
        condition = deploy["if"]
        self.assertIn("needs.ops-decision.result == 'success'",condition)
        for decision, result in (("PASSED","skipped"),("REVIEW_REQUIRED","success")):
            self.assertIn(f"needs.ops-decision.outputs.decision == '{decision}' && "
                          f"needs.hotfix-review.result == '{result}'",condition)
        self.assertIn("github.ref_type == 'branch' && startsWith(github.ref, 'refs/heads/')",condition)
        self.assertIn("github.ref != 'refs/heads/sma-657/ops-promotion'",condition)
        self.assertIn("'Production'",deploy["environment"])
        steps = deploy["steps"]
        i = next(i for i,s in enumerate(steps) if s.get("uses") == "./.github/actions/deploy-application")
        self.assertEqual(steps[i-1]["if"],"github.ref_type == 'tag'")
        self.assertTrue(steps[i-1]["run"].strip().endswith("python3 script/release/ops_decision.py final"))
        self.assertEqual(steps[i-1]["env"]["REVIEW_JOB"],"${{ needs.hotfix-review.result }}")


class DeliveryTests(unittest.TestCase):
    def test_wait_only_for_not_yet_published(self):
        from unittest.mock import patch
        from urllib.error import HTTPError
        from ops_decision import wait_for_response
        def error(code):
            return HTTPError("https://example.invalid", code, "", {}, None)
        with patch("ops_decision.build_opener") as build, patch("ops_decision.time.sleep") as sleep:
            get = build.return_value.open
            get.side_effect = [error(404), "ready"]
            self.assertEqual(wait_for_response("url"), "ready")
            sleep.assert_called_once_with(3)
            get.side_effect = error(403)
            with self.assertRaises(HTTPError):
                wait_for_response("url")
            get.side_effect = error(404)
            with patch("ops_decision.time.monotonic", side_effect=[0, 90]):
                with self.assertRaises(HTTPError):
                    wait_for_response("url")
            self.assertEqual(sleep.call_count, 1)
