import tempfile, unittest, threading
from concurrent.futures import ThreadPoolExecutor
from unittest.mock import patch
from pathlib import Path
from tubemind.orchestration.engine import WorkflowEngine, WorkflowError
from tubemind.skills.contracts import SkillResult

class EngineTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(); self.db=str(Path(self.tmp.name)/"studio.sqlite3"); self.engine=WorkflowEngine(self.db)
    def tearDown(self): self.tmp.cleanup()
    def workflow(self):
        return self.engine.create_workflow([
          {"skill":"script.hook","input":{"hook":"تخيل أن هذا الفيديو سيغير طريقة تفكيرك"}} ,
          {"skill":"package.title","input":{"title":"كيف تصنع فيديو أفضل؟","thumbnail":"خطوة بخطوة"}}
        ],"اختبار سير الإنتاج")
    def test_approval_gated_multi_step_workflow(self):
        job=self.workflow(); jid=job["id"]
        self.assertEqual(job["status"],"draft")
        self.engine.enqueue(jid); job=self.engine.run_next_step(jid)
        self.assertEqual(job["status"],"awaiting_approval"); self.assertEqual(len(job["artifacts"]),1)
        job=self.engine.decide(jid,"approve","موافق")
        self.assertEqual(job["status"],"queued"); self.assertEqual(job["current_step"],1)
        job=self.engine.run_next_step(jid); self.assertEqual(job["status"],"awaiting_approval")
        job=self.engine.decide(jid,"approve"); self.assertEqual(job["status"],"completed")
        self.assertEqual([s["status"] for s in job["steps"]],["approved","approved"])
        self.assertEqual(len(job["approvals"]),2)
    def test_rejection_stops_pipeline(self):
        j=self.workflow()["id"]; self.engine.enqueue(j); self.engine.run_next_step(j)
        job=self.engine.decide(j,"reject","needs changes")
        self.assertEqual(job["status"],"rejected"); self.assertEqual(job["steps"][0]["status"],"rejected")
        with self.assertRaises(WorkflowError): self.engine.run_next_step(j)
    def test_idempotency_key_returns_same_job(self):
        a=self.engine.create_workflow([{"skill":"script.hook","input":{"hook":"hello"}}],idempotency_key="request-1")
        b=self.engine.create_workflow([{"skill":"package.title","input":{"title":"ignored"}}],idempotency_key="request-1")
        self.assertEqual(a["id"],b["id"]); self.assertEqual(len(b["steps"]),1); self.assertEqual(b["steps"][0]["skill"],"script.hook")
    def test_validation_and_transition_guards(self):
        with self.assertRaises(WorkflowError): self.engine.create_workflow([])
        with self.assertRaises(WorkflowError): self.engine.create_workflow([{"skill":"unknown","input":{}}])
        j=self.workflow()["id"]
        with self.assertRaises(WorkflowError): self.engine.run_next_step(j)
        with self.assertRaises(WorkflowError): self.engine.decide(j,"approve")
    def test_failed_skill_can_be_retried(self):
        j=self.engine.create_workflow([{"skill":"package.title","input":{"title":""}}])["id"]
        self.engine.enqueue(j); failed=self.engine.run_next_step(j)
        self.assertEqual(failed["status"],"failed")
        self.assertIsNotNone(failed["error"]); queued=self.engine.retry(j)
        self.assertEqual(queued["status"],"queued")

    def test_approved_agent_output_is_passed_to_next_step(self):
        captured=[]
        def fake_execute(request):
            captured.append(request.input)
            return SkillResult(request.request_id,request.skill,"succeeded",{"text":"approved script draft","provider":"fake"})
        steps=[{"skill":"agent.generate","input":{"agent_id":"scriptwriter","task":"write script","context":"brief"}},{"skill":"agent.generate","input":{"agent_id":"director","task":"create plan","context":{"$previous_output":True}}}]
        job_id=self.engine.create_workflow(steps)["id"]; self.engine.enqueue(job_id)
        with patch("tubemind.orchestration.engine.execute",side_effect=fake_execute):
            self.engine.run_next_step(job_id); self.engine.decide(job_id,"approve"); self.engine.run_next_step(job_id)
        self.assertEqual(captured[1]["context"],"approved script draft")

    def test_persistence_after_reopen(self):
        j=self.workflow()["id"]; reopened=WorkflowEngine(self.db)
        self.assertEqual(reopened.get_job(j)["title"],"اختبار سير الإنتاج")


    def test_concurrent_enqueue_only_transitions_once(self):
        job_id=self.workflow()["id"]
        barrier=threading.Barrier(2)
        def enqueue():
            barrier.wait()
            try:
                self.engine.enqueue(job_id)
                return "queued"
            except WorkflowError:
                return "rejected"
        with ThreadPoolExecutor(max_workers=2) as pool:
            outcomes=list(pool.map(lambda _: enqueue(), range(2)))
        self.assertCountEqual(outcomes,["queued","rejected"])
        job=self.engine.get_job(job_id)
        self.assertEqual(job["status"],"queued")
        self.assertEqual(sum(e["event"]=="queued" for e in job["events"]),1)

    def test_concurrent_approval_is_recorded_once(self):
        job_id=self.workflow()["id"]
        self.engine.enqueue(job_id)
        self.engine.run_next_step(job_id)
        barrier=threading.Barrier(2)
        def approve():
            barrier.wait()
            try:
                self.engine.decide(job_id,"approve","one-click")
                return "approved"
            except WorkflowError:
                return "rejected"
        with ThreadPoolExecutor(max_workers=2) as pool:
            outcomes=list(pool.map(lambda _: approve(), range(2)))
        self.assertCountEqual(outcomes,["approved","rejected"])
        job=self.engine.get_job(job_id)
        self.assertEqual(job["status"],"queued")
        self.assertEqual(len(job["approvals"]),1)
        self.assertEqual(job["steps"][0]["status"],"approved")

    def test_concurrent_run_claim_executes_provider_once(self):
        job_id=self.engine.create_workflow([
            {"skill":"agent.generate","input":{"agent_id":"scriptwriter","task":"write","context":"brief"}}
        ])["id"]
        self.engine.enqueue(job_id)
        started=threading.Event()
        release=threading.Event()
        calls=[]
        def fake_execute(request):
            calls.append(request.request_id)
            started.set()
            if not release.wait(5):
                raise RuntimeError("test release timed out")
            return SkillResult(request.request_id,request.skill,"succeeded",{"text":"draft"})
        with patch("tubemind.orchestration.engine.execute",side_effect=fake_execute):
            with ThreadPoolExecutor(max_workers=2) as pool:
                first=pool.submit(self.engine.run_next_step,job_id)
                self.assertTrue(started.wait(2))
                second=pool.submit(self.engine.run_next_step,job_id)
                duplicate=second.result(timeout=2)
                self.assertEqual(duplicate["status"],"running")
                release.set()
                result=first.result(timeout=5)
        self.assertEqual(len(calls),1)
        self.assertEqual(result["status"],"awaiting_approval")

if __name__=="__main__": unittest.main()
