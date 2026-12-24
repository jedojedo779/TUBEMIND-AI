"""Cloud HTTP integration: authenticated workflow lifecycle and UI progress."""
import json
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from http.server import ThreadingHTTPServer
from pathlib import Path
from unittest.mock import patch

from tubemind.orchestration.cloud import CloudHandler
from tubemind.orchestration.engine import WorkflowEngine
from tubemind.media.assets import MediaLibrary


class FakeProvider:
    def __init__(self):
        self.calls = []

    def generate(self, system, prompt):
        self.calls.append(prompt)
        return {"text": f"CLOUD-FAKE-{len(self.calls)}", "provider": "test-fake", "model": "deterministic"}


class CloudWorkflowHttpIntegrationTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), CloudHandler)
        self.server.owner_password = "integration-test-owner-password"
        self.server.session_secret = "s" * 48
        db = str(Path(self.tmp.name) / "cloud.sqlite3")
        self.server.engine = WorkflowEngine(db)
        self.server.media = MediaLibrary(str(Path(self.tmp.name) / "media"))
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.base = f"http://127.0.0.1:{self.server.server_port}"
        self.cookie, self.csrf = self.login()

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.tmp.cleanup()

    def request(self, path, method="GET", body=None, authenticated=True):
        headers = {"Accept": "application/json"}
        if authenticated:
            headers.update({
                "Cookie": self.cookie,
                "Host": "preview.example.test",
                "Origin": "https://preview.example.test",
            })
            if body is not None:
                headers["X-CSRF-Token"] = self.csrf
        data = json.dumps(body).encode("utf-8") if body is not None else None
        if data is not None:
            headers["Content-Type"] = "application/json"
        req = urllib.request.Request(self.base + path, data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req) as response:
                raw = response.read()
                return response.status, json.loads(raw) if raw else {}
        except urllib.error.HTTPError as exc:
            raw = exc.read()
            return exc.code, json.loads(raw) if raw else {}

    def login(self):
        data = json.dumps({"password": self.server.owner_password}).encode("utf-8")
        req = urllib.request.Request(
            self.base + "/auth/login", data=data,
            headers={"Content-Type": "application/json"}, method="POST",
        )
        with urllib.request.urlopen(req) as response:
            self.assertEqual(response.status, 200)
            cookie = response.headers["Set-Cookie"].split(";", 1)[0]
        req = urllib.request.Request(self.base + "/api/auth/session", headers={"Cookie": cookie})
        with urllib.request.urlopen(req) as response:
            session = json.loads(response.read())
        return cookie, session["csrf_token"]

    def test_authenticated_cloud_workflow_runs_evidence_pipeline_and_updates_progress(self):
        status, job = self.request("/api/jobs", "POST", {
            "title": "اختبار تكامل الواجهة",
            "pipeline": "youtube_episode",
            "brief": "اختبار سير إنتاج تجريبي",
            "context": "لا تستخدم أي مصدر خارجي",
        })
        self.assertEqual(status, 201)
        job_id = job["id"]
        self.assertEqual(len(job["steps"]), 12)
        self.assertEqual(job["status"], "draft")

        status, job = self.request(f"/api/jobs/{job_id}/enqueue", "POST", {})
        self.assertEqual(status, 200)
        self.assertEqual(job["status"], "queued")

        provider = FakeProvider()
        with patch("tubemind.agents.runtime._configured_provider", return_value=provider):
            for index in range(len(job["steps"])):
                status, job = self.request(f"/api/jobs/{job_id}/run", "POST", {})
                self.assertEqual(status, 200)
                self.assertEqual(job["status"], "awaiting_approval")
                self.assertEqual(job["steps"][index]["status"], "awaiting_approval")
                self.assertEqual(len(job["artifacts"]), index + 1)

                status, job = self.request(f"/api/jobs/{job_id}/approve", "POST", {
                    "note": f"اعتماد تجريبي {index + 1}",
                })
                self.assertEqual(status, 200)
                self.assertEqual(job["steps"][index]["status"], "approved")
                if index < 11:
                    self.assertEqual(job["status"], "queued")
                else:
                    self.assertEqual(job["status"], "completed")

        self.assertEqual(len(provider.calls), 12)
        self.assertIn("CLOUD-FAKE-1", provider.calls[1])
        self.assertIn("CLOUD-FAKE-2", provider.calls[2])
        self.assertIn("CLOUD-FAKE-3", provider.calls[3])

        status, listed = self.request("/api/jobs")
        self.assertEqual(status, 200)
        visible = next(item for item in listed["jobs"] if item["id"] == job_id)
        self.assertEqual(visible["status"], "completed")
        self.assertEqual([step["status"] for step in visible["steps"]], ["approved"] * 12)

    def test_cloud_dashboard_contains_live_step_progress_renderer(self):
        with urllib.request.urlopen(self.base + "/") as response:
            page = response.read().decode("utf-8")
        self.assertIn("renderStepProgress", page)
        self.assertIn("تقدم مراحل الإنتاج", page)
        self.assertIn("بانتظار موافقتك", page)


if __name__ == "__main__":
    unittest.main()
