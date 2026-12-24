"""End-to-end orchestration tests using a deterministic in-memory fake provider."""
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from tubemind.agents.pipelines import build_pipeline
from tubemind.orchestration.engine import WorkflowEngine, WorkflowError


class FakeProvider:
    def __init__(self):
        self.prompts = []

    def generate(self, system, prompt):
        self.prompts.append(prompt)
        return {
            "text": f"FAKE-OUTPUT-{len(self.prompts)}",
            "provider": "test-fake",
            "model": "deterministic",
        }


class FourAgentWorkflowTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.engine = WorkflowEngine(str(Path(self.tmp.name) / "workflow.sqlite3"))

    def tearDown(self):
        self.tmp.cleanup()

    def test_four_agents_run_in_order_with_approval_and_context_handoff(self):
        provider = FakeProvider()
        steps = build_pipeline("youtube_episode", "اختبار إنتاج حلقة", "ملخص تجريبي")
        job = self.engine.create_workflow(steps, "اختبار الوكلاء الأربعة")
        self.engine.enqueue(job["id"])

        with patch("tubemind.agents.runtime._configured_provider", return_value=provider):
            for index in range(len(steps)):
                job = self.engine.run_next_step(job["id"])
                self.assertEqual(job["status"], "awaiting_approval")
                self.assertEqual(job["steps"][index]["status"], "awaiting_approval")
                self.assertEqual(len(job["artifacts"]), index + 1)
                job = self.engine.decide(job["id"], "approve", f"اعتماد المرحلة {index + 1}")
                if index < len(steps) - 1:
                    self.assertEqual(job["status"], "queued")
                    self.assertEqual(job["current_step"], index + 1)
                else:
                    self.assertEqual(job["status"], "completed")

        self.assertEqual(len(provider.prompts), len(steps))
        self.assertIn("اختبار إنتاج حلقة", provider.prompts[0])
        self.assertIn("FAKE-OUTPUT-1", provider.prompts[1])
        self.assertIn("FAKE-OUTPUT-2", provider.prompts[2])
        self.assertIn("FAKE-OUTPUT-3", provider.prompts[3])
        self.assertEqual(
            [step["status"] for step in job["steps"]],
            ["approved"] * len(steps),
        )
        self.assertEqual([a["step_no"] for a in job["artifacts"]], list(range(len(steps))))
        self.assertEqual(len(job["approvals"]), len(steps))

    def test_rejected_agent_output_does_not_reach_next_agent(self):
        provider = FakeProvider()
        steps = build_pipeline("youtube_episode", "موضوع تجريبي")
        job = self.engine.create_workflow(steps, "اختبار رفض المخرج")
        self.engine.enqueue(job["id"])

        with patch("tubemind.agents.runtime._configured_provider", return_value=provider):
            job = self.engine.run_next_step(job["id"])
            self.assertEqual(job["status"], "awaiting_approval")
            job = self.engine.decide(job["id"], "reject", "يحتاج تعديل")

            self.assertEqual(job["status"], "rejected")
            self.assertEqual(job["steps"][0]["status"], "rejected")
            self.assertEqual(len(provider.prompts), 1)
            with self.assertRaises(WorkflowError):
                self.engine.run_next_step(job["id"])

        self.assertEqual(len(job["artifacts"]), 1)
        self.assertEqual(len(job["approvals"]), 1)


if __name__ == "__main__":
    unittest.main()
