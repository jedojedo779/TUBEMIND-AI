"""SQLite/PostgreSQL-backed, approval-gated workflow engine."""
from __future__ import annotations
import hashlib, json, sqlite3, uuid
from datetime import datetime, timezone
from pathlib import Path
from typing import Any
from tubemind.skills.contracts import SkillRequest
from tubemind.skills.registry import execute, SKILLS

STATUSES = {"draft", "queued", "running", "awaiting_approval", "approved", "rejected", "failed", "completed"}

def now() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="seconds")

def _json(value: Any) -> str:
    return json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",", ":"))

class WorkflowError(RuntimeError): pass

class _PostgresConnection:
    """Small DB-API adapter so the workflow engine can keep its SQLite SQL style."""
    def __init__(self, url: str):
        try:
            import psycopg
            from psycopg.rows import dict_row
        except ImportError as exc:
            raise RuntimeError("PostgreSQL support requires psycopg[binary].") from exc
        self.connection = psycopg.connect(url, row_factory=dict_row, connect_timeout=10)

    def execute(self, sql: str, params=()):
        return self.connection.execute(sql.replace("?", "%s"), params)

    def __enter__(self):
        self.connection.__enter__()
        return self

    def __exit__(self, exc_type, exc, tb):
        return self.connection.__exit__(exc_type, exc, tb)


class _SQLiteConnection:
    """SQLite context wrapper that commits/rolls back and always closes the handle."""
    def __init__(self, path: str):
        self.connection = sqlite3.connect(path, timeout=10)
        self.connection.row_factory = sqlite3.Row
        self.connection.execute("PRAGMA foreign_keys=ON")

    def execute(self, sql: str, params=()):
        return self.connection.execute(sql, params)

    def executescript(self, sql: str):
        return self.connection.executescript(sql)

    def __enter__(self):
        self.connection.__enter__()
        return self

    def __exit__(self, exc_type, exc, tb):
        try:
            return self.connection.__exit__(exc_type, exc, tb)
        finally:
            self.connection.close()


class WorkflowEngine:
    """One-owner workflow store backed by PostgreSQL in cloud or SQLite locally."""
    def __init__(self, database: str | Path = "data/tubemind.sqlite3"):
        self.database = str(database)
        self.is_postgres = self.database.startswith(("postgres://", "postgresql://"))
        if not self.is_postgres and self.database != ":memory:":
            Path(self.database).parent.mkdir(parents=True, exist_ok=True)
        self._init_db()

    def _connect(self):
        if self.is_postgres:
            return _PostgresConnection(self.database)
        return _SQLiteConnection(self.database)

    def _init_db(self):
        if self.is_postgres:
            statements = [
                """CREATE TABLE IF NOT EXISTS jobs (
                  id TEXT PRIMARY KEY, title TEXT NOT NULL, status TEXT NOT NULL,
                  current_step INTEGER NOT NULL DEFAULT 0, idempotency_key TEXT UNIQUE,
                  created_at TEXT NOT NULL, updated_at TEXT NOT NULL, error_json TEXT
                )""",
                """CREATE TABLE IF NOT EXISTS steps (
                  job_id TEXT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
                  step_no INTEGER NOT NULL, skill TEXT NOT NULL, input_json TEXT NOT NULL,
                  status TEXT NOT NULL DEFAULT 'pending', artifact_id TEXT, error_json TEXT,
                  PRIMARY KEY(job_id, step_no)
                )""",
                """CREATE TABLE IF NOT EXISTS artifacts (
                  id TEXT PRIMARY KEY, job_id TEXT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
                  step_no INTEGER NOT NULL, version INTEGER NOT NULL, payload_json TEXT NOT NULL,
                  created_at TEXT NOT NULL, UNIQUE(job_id, step_no, version)
                )""",
                """CREATE TABLE IF NOT EXISTS approvals (
                  id TEXT PRIMARY KEY, job_id TEXT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
                  step_no INTEGER NOT NULL, decision TEXT NOT NULL, note TEXT,
                  decided_at TEXT NOT NULL
                )""",
                """CREATE TABLE IF NOT EXISTS events (
                  id BIGSERIAL PRIMARY KEY, job_id TEXT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
                  event TEXT NOT NULL, details_json TEXT NOT NULL, created_at TEXT NOT NULL
                )""",
            ]
            with self._connect() as db:
                for statement in statements:
                    db.execute(statement)
            return
        with self._connect() as db:
            db.executescript("""
            PRAGMA journal_mode=WAL;
            CREATE TABLE IF NOT EXISTS jobs (
              id TEXT PRIMARY KEY, title TEXT NOT NULL, status TEXT NOT NULL,
              current_step INTEGER NOT NULL DEFAULT 0, idempotency_key TEXT UNIQUE,
              created_at TEXT NOT NULL, updated_at TEXT NOT NULL, error_json TEXT
            );
            CREATE TABLE IF NOT EXISTS steps (
              job_id TEXT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
              step_no INTEGER NOT NULL, skill TEXT NOT NULL, input_json TEXT NOT NULL,
              status TEXT NOT NULL DEFAULT 'pending', artifact_id TEXT, error_json TEXT,
              PRIMARY KEY(job_id, step_no)
            );
            CREATE TABLE IF NOT EXISTS artifacts (
              id TEXT PRIMARY KEY, job_id TEXT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
              step_no INTEGER NOT NULL, version INTEGER NOT NULL, payload_json TEXT NOT NULL,
              created_at TEXT NOT NULL, UNIQUE(job_id, step_no, version)
            );
            CREATE TABLE IF NOT EXISTS approvals (
              id TEXT PRIMARY KEY, job_id TEXT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
              step_no INTEGER NOT NULL, decision TEXT NOT NULL, note TEXT,
              decided_at TEXT NOT NULL
            );
            CREATE TABLE IF NOT EXISTS events (
              id INTEGER PRIMARY KEY AUTOINCREMENT, job_id TEXT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
              event TEXT NOT NULL, details_json TEXT NOT NULL, created_at TEXT NOT NULL
            );
            """)
    def _event(self, db, job_id, event, details=None):
        db.execute("INSERT INTO events(job_id,event,details_json,created_at) VALUES(?,?,?,?)",
                   (job_id, event, _json(details or {}), now()))

    def create_workflow(self, steps: list[dict[str, Any]], title: str = "New production", idempotency_key: str | None = None) -> dict:
        if not isinstance(steps, list) or not steps:
            raise WorkflowError("Workflow must contain at least one step")
        normalized=[]
        for i, step in enumerate(steps):
            if not isinstance(step, dict) or step.get("skill") not in SKILLS:
                raise WorkflowError(f"Step {i + 1} has an unknown skill")
            data=step.get("input", {})
            if not isinstance(data, dict): raise WorkflowError(f"Step {i + 1} input must be an object")
            if len(_json(data).encode("utf-8")) > 1_000_000: raise WorkflowError("Step input exceeds 1 MB")
            normalized.append((step["skill"], data))
        if idempotency_key is not None and (not isinstance(idempotency_key,str) or not idempotency_key.strip() or len(idempotency_key)>200):
            raise WorkflowError("Invalid idempotency key")
        with self._connect() as db:
            if idempotency_key:
                old=db.execute("SELECT id FROM jobs WHERE idempotency_key=?",(idempotency_key,)).fetchone()
                if old: return self.get_job(old["id"])
            job_id=str(uuid.uuid4()); stamp=now()
            db.execute("INSERT INTO jobs(id,title,status,idempotency_key,created_at,updated_at) VALUES(?,?,'draft',?,?,?)",
                       (job_id, str(title)[:200], idempotency_key, stamp, stamp))
            for i,(skill,data) in enumerate(normalized):
                db.execute("INSERT INTO steps(job_id,step_no,skill,input_json) VALUES(?,?,?,?)",(job_id,i,skill,_json(data)))
            self._event(db,job_id,"workflow_created",{"steps":len(normalized)})
        return self.get_job(job_id)

    def enqueue(self, job_id: str) -> dict:
        with self._connect() as db:
            row=db.execute("SELECT status FROM jobs WHERE id=?",(job_id,)).fetchone()
            if not row: raise WorkflowError("Job not found")
            if row["status"] != "draft": raise WorkflowError("Only draft jobs can be queued")
            changed=db.execute("UPDATE jobs SET status='queued',updated_at=? WHERE id=? AND status='draft'",(now(),job_id)).rowcount
            if changed != 1: raise WorkflowError("Only draft jobs can be queued")
            self._event(db,job_id,"queued")
        return self.get_job(job_id)

    def run_next_step(self, job_id: str) -> dict:
        """Claim and execute one step; agent.generate may call the configured model provider."""
        with self._connect() as db:
            job=db.execute("SELECT * FROM jobs WHERE id=?",(job_id,)).fetchone()
            if not job: raise WorkflowError("Job not found")
            if job["status"] != "queued":
                # Duplicate browser requests during execution should be harmless.
                if job["status"] in {"running", "awaiting_approval", "completed"}:
                    return self.get_job(job_id)
                raise WorkflowError("Job must be queued before a step can run")
            step=db.execute("SELECT * FROM steps WHERE job_id=? AND step_no=?",(job_id,job["current_step"])).fetchone()
            if not step: raise WorkflowError("No pending step found")
            claimed=db.execute("UPDATE jobs SET status='running',updated_at=? WHERE id=? AND status='queued'",(now(),job_id)).rowcount
            if claimed != 1:
                latest=db.execute("SELECT status FROM jobs WHERE id=?",(job_id,)).fetchone()
                if latest and latest["status"] in {"running","awaiting_approval","completed"}:
                    return self.get_job(job_id)
                raise WorkflowError("Job is no longer queued")
            db.execute("UPDATE steps SET status='running' WHERE job_id=? AND step_no=? AND status='pending'",(job_id,step["step_no"]))
            self._event(db,job_id,"step_started",{"step":step["step_no"],"skill":step["skill"]})
            input_data=json.loads(step["input_json"])
            previous=db.execute("SELECT a.payload_json FROM artifacts a JOIN steps s ON s.job_id=a.job_id AND s.step_no=a.step_no WHERE a.job_id=? AND a.step_no=? AND s.status='approved' ORDER BY a.version DESC LIMIT 1",(job_id,step["step_no"]-1)).fetchone()
            previous_output=None
            if previous:
                previous_result=json.loads(previous["payload_json"])
                previous_output=(previous_result.get("output") or {}).get("text") if isinstance(previous_result.get("output"),dict) else previous_result.get("output")
            def resolve(value):
                if isinstance(value,dict):
                    if value=={"$previous_output":True}: return previous_output or ""
                    return {k:resolve(v) for k,v in value.items()}
                if isinstance(value,list): return [resolve(v) for v in value]
                return value
            input_data=resolve(input_data)
        request_id=hashlib.sha256(f"{job_id}:{step['step_no']}:{step['skill']}".encode()).hexdigest()
        result=execute(SkillRequest(step["skill"],input_data,request_id)).to_dict()
        with self._connect() as db:
            if result["status"] != "succeeded":
                err=result.get("error") or {"message":"Skill failed"}
                db.execute("UPDATE steps SET status='failed',error_json=? WHERE job_id=? AND step_no=?",(_json(err),job_id,step["step_no"]))
                db.execute("UPDATE jobs SET status='failed',error_json=?,updated_at=? WHERE id=?",(_json(err),now(),job_id))
                self._event(db,job_id,"step_failed",{"step":step["step_no"],"error":err})
            else:
                artifact_id=str(uuid.uuid4())
                db.execute("INSERT INTO artifacts(id,job_id,step_no,version,payload_json,created_at) VALUES(?,?,?,1,?,?)",
                           (artifact_id,job_id,step["step_no"],_json(result),now()))
                db.execute("UPDATE steps SET status='awaiting_approval',artifact_id=? WHERE job_id=? AND step_no=?",
                           (artifact_id,job_id,step["step_no"]))
                db.execute("UPDATE jobs SET status='awaiting_approval',updated_at=? WHERE id=?",(now(),job_id))
                self._event(db,job_id,"approval_requested",{"step":step["step_no"],"artifact_id":artifact_id})
        return self.get_job(job_id)

    def decide(self, job_id: str, decision: str, note: str | None = None) -> dict:
        if decision not in {"approve","reject"}: raise WorkflowError("Decision must be approve or reject")
        with self._connect() as db:
            job=db.execute("SELECT * FROM jobs WHERE id=?",(job_id,)).fetchone()
            if not job: raise WorkflowError("Job not found")
            if job["status"] != "awaiting_approval": raise WorkflowError("Job is not awaiting approval")
            step_no=job["current_step"]
            step=db.execute("SELECT status FROM steps WHERE job_id=? AND step_no=?",(job_id,step_no)).fetchone()
            if not step or step["status"]!="awaiting_approval": raise WorkflowError("Current step is not awaiting approval")
            stamp=now()
            if decision=="reject":
                changed=db.execute("UPDATE jobs SET status='rejected',updated_at=? WHERE id=? AND status='awaiting_approval' AND current_step=?",(stamp,job_id,step_no)).rowcount
                if changed != 1: raise WorkflowError("This approval was already processed")
                db.execute("UPDATE steps SET status='rejected' WHERE job_id=? AND step_no=? AND status='awaiting_approval'",(job_id,step_no))
                db.execute("INSERT INTO approvals(id,job_id,step_no,decision,note,decided_at) VALUES(?,?,?,?,?,?)",
                    (str(uuid.uuid4()),job_id,step_no,decision,(note or "")[:2000],stamp))
                self._event(db,job_id,"step_rejected",{"step":step_no,"note":note or ""})
            else:
                next_step=step_no+1
                exists=db.execute("SELECT 1 FROM steps WHERE job_id=? AND step_no=?",(job_id,next_step)).fetchone()
                status="queued" if exists else "completed"
                changed=db.execute("UPDATE jobs SET status=?,current_step=?,updated_at=? WHERE id=? AND status='awaiting_approval' AND current_step=?",(status,next_step,stamp,job_id,step_no)).rowcount
                if changed != 1: raise WorkflowError("This approval was already processed")
                db.execute("UPDATE steps SET status='approved' WHERE job_id=? AND step_no=? AND status='awaiting_approval'",(job_id,step_no))
                db.execute("INSERT INTO approvals(id,job_id,step_no,decision,note,decided_at) VALUES(?,?,?,?,?,?)",
                    (str(uuid.uuid4()),job_id,step_no,decision,(note or "")[:2000],stamp))
                self._event(db,job_id,"step_approved",{"step":step_no,"next_status":status})
        return self.get_job(job_id)

    def retry(self, job_id: str) -> dict:
        with self._connect() as db:
            job=db.execute("SELECT * FROM jobs WHERE id=?",(job_id,)).fetchone()
            if not job: raise WorkflowError("Job not found")
            if job["status"]!="failed": raise WorkflowError("Only failed jobs can be retried")
            changed=db.execute("UPDATE jobs SET status='queued',error_json=NULL,updated_at=? WHERE id=? AND status='failed'",(now(),job_id)).rowcount
            if changed != 1: raise WorkflowError("Only failed jobs can be retried")
            db.execute("UPDATE steps SET status='pending',error_json=NULL WHERE job_id=? AND step_no=?",(job_id,job["current_step"]))
            self._event(db,job_id,"retry_queued",{"step":job["current_step"]})
        return self.get_job(job_id)

    def get_job(self, job_id: str) -> dict:
        with self._connect() as db:
            job=db.execute("SELECT * FROM jobs WHERE id=?",(job_id,)).fetchone()
            if not job: raise WorkflowError("Job not found")
            steps=db.execute("SELECT step_no,skill,input_json,status,artifact_id,error_json FROM steps WHERE job_id=? ORDER BY step_no",(job_id,)).fetchall()
            artifacts=db.execute("SELECT id,step_no,version,payload_json,created_at FROM artifacts WHERE job_id=? ORDER BY step_no,version",(job_id,)).fetchall()
            approvals=db.execute("SELECT step_no,decision,note,decided_at FROM approvals WHERE job_id=? ORDER BY decided_at",(job_id,)).fetchall()
            events=db.execute("SELECT event,details_json,created_at FROM events WHERE job_id=? ORDER BY id",(job_id,)).fetchall()
        return {"id":job["id"],"title":job["title"],"status":job["status"],"current_step":job["current_step"],
          "created_at":job["created_at"],"updated_at":job["updated_at"],"error":json.loads(job["error_json"]) if job["error_json"] else None,
          "steps":[{"step_no":s["step_no"],"skill":s["skill"],"input":json.loads(s["input_json"]),"status":s["status"],"artifact_id":s["artifact_id"],"error":json.loads(s["error_json"]) if s["error_json"] else None} for s in steps],
          "artifacts":[{"id":a["id"],"step_no":a["step_no"],"version":a["version"],"result":json.loads(a["payload_json"]),"created_at":a["created_at"]} for a in artifacts],
          "approvals":[dict(a) for a in approvals],"events":[{"event":e["event"],"details":json.loads(e["details_json"]),"created_at":e["created_at"]} for e in events]}

    def list_jobs(self, limit: int = 50) -> list[dict]:
        if not 1<=limit<=200: raise WorkflowError("limit must be between 1 and 200")
        with self._connect() as db: ids=[r["id"] for r in db.execute("SELECT id FROM jobs ORDER BY created_at DESC LIMIT ?",(limit,)).fetchall()]
        return [self.get_job(i) for i in ids]
