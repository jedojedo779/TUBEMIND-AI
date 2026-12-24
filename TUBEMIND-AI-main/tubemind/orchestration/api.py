"""Loopback-only owner API and local dashboard."""
from __future__ import annotations
import hmac,json,secrets,mimetypes
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlparse
from tubemind.orchestration.engine import WorkflowEngine,WorkflowError
from tubemind.agents.catalog import AGENTS
from tubemind.agents.pipelines import list_pipelines,build_pipeline
from tubemind.skills.registry import SKILLS
from tubemind.media.assets import MediaLibrary,MediaError
from tubemind.media.subtitles import write_srt,SubtitleError
from tubemind.media.tools import capabilities,generate_speech,render_slideshow,MediaToolError
import uuid
DASHBOARD=Path(__file__).with_name("dashboard.html")
def _token(path):
 path.parent.mkdir(parents=True,exist_ok=True)
 if path.exists(): return path.read_text(encoding="utf-8").strip()
 value=secrets.token_urlsafe(36); path.write_text(value,encoding="utf-8")
 try: path.chmod(0o600)
 except OSError: pass
 return value
class Handler(BaseHTTPRequestHandler):
 server_version="TUBEMINDLocal/1.0"
 def log_message(self,fmt,*args): print("[TUBEMIND] "+fmt%args)
 def _send(self,status,body,ctype="application/json; charset=utf-8"):
  raw=body.encode("utf-8") if isinstance(body,str) else json.dumps(body,ensure_ascii=False).encode("utf-8")
  self.send_response(status); self.send_header("Content-Type",ctype); self.send_header("Content-Length",str(len(raw))); self.send_header("X-Content-Type-Options","nosniff"); self.send_header("Cache-Control","no-store"); self.send_header("Content-Security-Policy","default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; connect-src 'self'; img-src 'self' data:"); self.end_headers(); self.wfile.write(raw)
 def _send_file(self,path):
  raw=path.read_bytes(); ctype=mimetypes.guess_type(path.name)[0] or "application/octet-stream"
  self.send_response(200); self.send_header("Content-Type",ctype); self.send_header("Content-Length",str(len(raw))); self.send_header("Content-Disposition","attachment; filename="+path.name); self.send_header("X-Content-Type-Options","nosniff"); self.send_header("Cache-Control","no-store"); self.end_headers(); self.wfile.write(raw)
 def _auth(self):
  supplied=self.headers.get("Authorization","")
  return supplied.startswith("Bearer ") and hmac.compare_digest(supplied[7:],self.server.owner_token)
 def _body(self):
  length=int(self.headers.get("Content-Length","0"))
  if length<1 or length>1000000: raise ValueError("Request body must be between 1 byte and 1 MB")
  value=json.loads(self.rfile.read(length))
  if not isinstance(value,dict): raise ValueError("JSON body must be an object")
  return value
 def do_GET(self):
  path=urlparse(self.path).path
  if path=="/": self._send(200,DASHBOARD.read_text(encoding="utf-8"),"text/html; charset=utf-8"); return
  if not self._auth(): self._send(401,{"error":"Owner token required"}); return
  if path=="/api/health": self._send(200,{"ok":True,"app":"TUBEMIND AI","mode":"local-private"})
  elif path=="/api/skills": self._send(200,{"skills":SKILLS,"agents":AGENTS,"pipelines":list_pipelines()})
  elif path=="/api/jobs": self._send(200,{"jobs":self.server.engine.list_jobs()})
  elif path=="/api/media/capabilities": self._send(200,capabilities())
  elif path=="/api/media/assets": self._send(200,{"assets":self.server.media.list_assets()})
  elif path.startswith("/api/media/files/"):
   name=path.rsplit("/",1)[-1]
   candidates=[(self.server.media.renders/name).resolve(),(self.server.media.assets/name).resolve()]
   target=next((p for p in candidates if p.name==name and p.is_file() and p.parent in {self.server.media.renders.resolve(),self.server.media.assets.resolve()}),None)
   if target is None: self._send(404,{"error":"Media file not found"})
   else: self._send_file(target)
  elif path.startswith("/api/jobs/"):
   try: self._send(200,self.server.engine.get_job(path.split("/")[3]))
   except WorkflowError as exc: self._send(404,{"error":str(exc)})
  else: self._send(404,{"error":"Not found"})
 def do_POST(self):
  if not self._auth(): self._send(401,{"error":"Owner token required"}); return
  path=urlparse(self.path).path
  try:
   data=self._body()
   if path=="/api/media/assets/import":
    item=self.server.media.import_file(data.get("source_path",""),data.get("name")); self._send(201,item); return
   if path=="/api/media/subtitles/srt":
    target=self.server.media.renders/(uuid.uuid4().hex+".srt"); write_srt(data.get("cues"),target)
    self._send(201,{"path":str(target),"name":target.name,"format":"srt","size_bytes":target.stat().st_size}); return
   if path=="/api/media/tts":
    result=generate_speech(data.get("text",""),data.get("model_path",""),self.server.media,data.get("voice_name","narration"))
    self._send(201,result); return
   if path=="/api/media/render/slideshow":
    result=render_slideshow(data.get("asset_ids"),self.server.media,data.get("duration_per_image",5),data.get("audio_asset_id"),data.get("width",1280),data.get("height",720),data.get("fps",30))
    self._send(201,result); return
   if path=="/api/jobs":
    steps=build_pipeline(data["pipeline"],data.get("brief",""),data.get("context","")) if "pipeline" in data else data.get("steps",[])
    job=self.server.engine.create_workflow(steps,data.get("title","إنتاج جديد"),data.get("idempotency_key")); self._send(201,job); return
   parts=path.strip("/").split("/")
   if len(parts)!=4 or parts[:2]!=["api","jobs"]: self._send(404,{"error":"Not found"}); return
   job_id,action=parts[2],parts[3]
   if action=="enqueue": result=self.server.engine.enqueue(job_id)
   elif action=="run": result=self.server.engine.run_next_step(job_id)
   elif action=="approve": result=self.server.engine.decide(job_id,"approve",data.get("note",""))
   elif action=="reject": result=self.server.engine.decide(job_id,"reject",data.get("note",""))
   elif action=="retry": result=self.server.engine.retry(job_id)
   else: self._send(404,{"error":"Unknown action"}); return
   self._send(200,result)
  except (ValueError,WorkflowError,MediaError,MediaToolError,SubtitleError) as exc: self._send(400,{"error":str(exc)})
  except Exception as exc: self._send(500,{"error":"Internal error: "+type(exc).__name__})
def serve(host="127.0.0.1",port=8765,database="data/tubemind.sqlite3",token_file=".tubemind-owner-token"):
 if host not in {"127.0.0.1","localhost","::1"}: raise ValueError("The first release only allows loopback binding")
 token=_token(Path(token_file)); server=ThreadingHTTPServer((host,port),Handler); server.owner_token=token; server.engine=WorkflowEngine(database); server.media=MediaLibrary(str(Path(database).parent/"media"))
 print("TUBEMIND AI local studio: http://127.0.0.1:%s"%port); print("Owner token (keep private; enter it in the dashboard): "+token); print("Press Ctrl+C to stop. No external network service is exposed.")
 try: server.serve_forever()
 except KeyboardInterrupt: print("\\nTUBEMIND stopped.")
 finally: server.server_close()
