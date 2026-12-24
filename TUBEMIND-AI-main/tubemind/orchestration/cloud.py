"""Secure single-owner cloud entrypoint for TUBEMIND AI preview."""
from __future__ import annotations
import hashlib,hmac,http.cookies,json,os,re,secrets,threading,time
from http.server import ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlparse
from tubemind.orchestration.api import Handler
from tubemind.orchestration.engine import WorkflowEngine
from tubemind.media.assets import MediaLibrary
COOKIE="tubemind_session"; TTL=8*60*60; FAILURES={}; LOCK=threading.Lock()
DASHBOARD=Path(__file__).resolve().parents[2]/"cloud"/"dashboard.html"
def signature(secret,message): return hmac.new(secret.encode(),message.encode(),hashlib.sha256).hexdigest()
class CloudHandler(Handler):
    def end_headers(self):
        self.send_header("X-Frame-Options","DENY"); self.send_header("Referrer-Policy","same-origin")
        self.send_header("Permissions-Policy","camera=(), microphone=(), geolocation=()")
        self.send_header("Cross-Origin-Resource-Policy","same-origin")
        if self.headers.get("X-Forwarded-Proto","https").split(",")[0].strip()=="https": self.send_header("Strict-Transport-Security","max-age=31536000; includeSubDomains")
        super().end_headers()
    def _session(self):
        jar=http.cookies.SimpleCookie()
        try: jar.load(self.headers.get("Cookie",""))
        except http.cookies.CookieError: return None
        if COOKIE not in jar: return None
        parts=jar[COOKIE].value.split(".")
        if len(parts)!=3: return None
        expiry,nonce,sig=parts
        if not expiry.isdigit() or int(expiry)<int(time.time()): return None
        expected=signature(self.server.session_secret,expiry+"."+nonce)
        if not hmac.compare_digest(sig,expected): return None
        return {"nonce":nonce,"csrf":signature(self.server.session_secret,"csrf:"+nonce)}
    def _auth(self): return self._session() is not None
    def _send(self,status,body,ctype="application/json; charset=utf-8"):
        raw=body.encode() if isinstance(body,str) else json.dumps(body,ensure_ascii=False).encode()
        self.send_response(status); self.send_header("Content-Type",ctype); self.send_header("Content-Length",str(len(raw)))
        self.send_header("X-Content-Type-Options","nosniff"); self.send_header("Cache-Control","no-store")
        self.send_header("Content-Security-Policy","default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; connect-src 'self'; img-src 'self' data:")
        self.end_headers(); self.wfile.write(raw)
    def _json_cookie(self,status,body,cookie):
        raw=json.dumps(body,ensure_ascii=False).encode()
        self.send_response(status); self.send_header("Content-Type","application/json; charset=utf-8")
        self.send_header("Content-Length",str(len(raw))); self.send_header("Cache-Control","no-store")
        self.send_header("X-Content-Type-Options","nosniff"); self.send_header("Set-Cookie",cookie)
        self.end_headers(); self.wfile.write(raw)
    def _origin_ok(self):
        origin=self.headers.get("Origin","")
        host=self.headers.get("Host","").split(",")[0].strip().lower()
        forwarded_host=self.headers.get("X-Forwarded-Host","").split(",")[0].strip().lower()
        p=urlparse(origin)
        allowed_hosts={value for value in (host,forwarded_host) if value}
        # Back4app terminates public TLS at its proxy. The browser Origin must
        # remain HTTPS and match either the forwarded public host or Host.
        # Do not require X-Forwarded-Proto: some proxy hops report their
        # internal HTTP connection even when the public request is HTTPS.
        return bool(p.scheme=="https" and p.netloc and p.netloc.lower() in allowed_hosts)
    def do_GET(self):
        path=urlparse(self.path).path
        if path=="/healthz": self._send(200,{"ok":True,"service":"tubemind-cloud-preview"}); return
        if path=="/": self._send(200,DASHBOARD.read_text(encoding="utf-8"),"text/html; charset=utf-8"); return
        if path=="/api/auth/session":
            s=self._session()
            self._send(200,{"authenticated":True,"csrf_token":s["csrf"]}) if s else self._send(401,{"error":"Login required"})
            return
        if path=="/api/status":
            if not self._auth():
                self._send(401,{"error":"Login required"})
                return
            provider=os.getenv("TUBEMIND_AI_PROVIDER","disabled").strip().lower()
            if provider=="cloudflare_workers_ai":
                account_ok=bool(re.fullmatch(r"[a-fA-F0-9]{32}",os.getenv("CLOUDFLARE_ACCOUNT_ID","").strip()))
                token_ok=len(os.getenv("CLOUDFLARE_API_TOKEN","").strip())>=20
                state="configured" if account_ok and token_ok else "incomplete"
            elif provider=="disabled":
                state="disabled"
            else:
                state="unsupported"
            self._send(200,{"provider":provider,"state":state,"storage":"postgresql" if self.server.engine.is_postgres else "ephemeral_sqlite","persistent_storage":bool(self.server.engine.is_postgres),"model":"@cf/zai-org/glm-4.7-flash" if provider=="cloudflare_workers_ai" else None})
            return
        if path.startswith("/api/jobs/") and path.endswith("/export"):
            if not self._auth():
                self._send(401,{"error":"Login required"})
                return
            parts=path.strip("/").split("/")
            if len(parts)!=4:
                self._send(404,{"error":"Not found"})
                return
            try:
                job=self.server.engine.get_job(parts[2])
            except Exception:
                self._send(404,{"error":"Job not found"})
                return
            names={"scriptwriter":"كاتب السيناريو","director":"المخرج الفني","seo":"خبير SEO","shorts":"منتج المقاطع القصيرة","planner":"مخطط الإنتاج","researcher":"باحث المحتوى","fact_checker":"مراجع الأدلة","quality_editor":"مراجع جودة السيناريو","voice_director":"مخرج التعليق الصوتي","subtitle_editor":"محرر الترجمة","editor":"مخطط المونتاج","thumbnail_designer":"مصمم الصورة المصغرة","publisher_assistant":"مساعد النشر","analytics_analyst":"محلل الأداء"}
            sections=[f"# {job['title']}","",f"- معرف المهمة: `{job['id']}`",f"- الحالة: `{job['status']}`",""]
            for artifact in job["artifacts"]:
                step=next((item for item in job["steps"] if item["step_no"]==artifact["step_no"]),{})
                agent_id=(step.get("input") or {}).get("agent_id","")
                result=artifact.get("result") or {}
                output=result.get("output") or {}
                generated=output.get("text") if isinstance(output,dict) else str(output)
                sections.extend([f"## {names.get(agent_id,agent_id or step.get('skill','مخرج المرحلة'))}","",generated or "_لا يوجد نص قابل للتصدير لهذه المرحلة._",""])
            if not job["artifacts"]:
                sections.extend(["لم يتم إنشاء مخرجات بعد."])
            raw="\n".join(sections).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type","text/markdown; charset=utf-8")
            self.send_header("Content-Disposition",f"attachment; filename=tubemind-{job['id']}.md")
            self.send_header("Content-Length",str(len(raw)))
            self.send_header("Cache-Control","no-store")
            self.send_header("X-Content-Type-Options","nosniff")
            self.end_headers()
            self.wfile.write(raw)
            return
        if path.startswith("/api/media/"):
            self._send(404,{"error":"Local media is disabled in cloud preview; durable object storage is not configured."}); return
        super().do_GET()
    def do_POST(self):
        path=urlparse(self.path).path
        if path=="/auth/login":
            data=self._body(); password=data.get("password","")
            if not isinstance(password,str) or len(password)>512: self._send(400,{"error":"Invalid credentials"}); return
            address=self.client_address[0]; now=int(time.time())
            with LOCK:
                state=FAILURES.get(address,{"count":0,"until":0})
                if state["until"]>now: self._send(429,{"error":"Too many login attempts. Try again in 15 minutes."}); return
                if not hmac.compare_digest(password,self.server.owner_password):
                    state["count"]+=1
                    if state["count"]>=5: state={"count":0,"until":now+900}
                    FAILURES[address]=state; self._send(401,{"error":"Invalid credentials"}); return
                FAILURES.pop(address,None)
            expiry=str(now+TTL); nonce=secrets.token_urlsafe(24); payload=expiry+"."+nonce
            sig=signature(self.server.session_secret,payload)
            cookie=COOKIE+"="+payload+"."+sig+"; Path=/; Max-Age="+str(TTL)+"; Secure; HttpOnly; SameSite=Strict"
            self._json_cookie(200,{"authenticated":True},cookie); return
        if path=="/auth/logout":
            self._json_cookie(200,{"ok":True},COOKIE+"=; Path=/; Max-Age=0; Secure; HttpOnly; SameSite=Strict"); return
        if not self._auth(): self._send(401,{"error":"Login required"}); return
        s=self._session()
        if not s or not hmac.compare_digest(self.headers.get("X-CSRF-Token",""),s["csrf"]) or not self._origin_ok():
            self._send(403,{"error":"CSRF validation failed. Reload the page and try again."}); return
        if path.startswith("/api/media/"): self._send(404,{"error":"Media operations are not enabled in cloud preview."}); return
        super().do_POST()
def serve():
    password=os.getenv("TUBEMIND_OWNER_PASSWORD",""); secret=os.getenv("TUBEMIND_SESSION_SECRET","")
    if len(password)<16: raise RuntimeError("TUBEMIND_OWNER_PASSWORD must contain at least 16 characters.")
    if len(secret)<32: raise RuntimeError("TUBEMIND_SESSION_SECRET must contain at least 32 characters.")
    database_url=os.getenv("DATABASE_URL","").strip()
    if database_url and not database_url.startswith(("postgres://","postgresql://")):
        raise RuntimeError("DATABASE_URL must be a PostgreSQL connection string.")
    if not database_url and os.getenv("TUBEMIND_ALLOW_EPHEMERAL_STORAGE","").lower()!="true":
        raise RuntimeError("DATABASE_URL is required. Ephemeral SQLite is allowed only with explicit TUBEMIND_ALLOW_EPHEMERAL_STORAGE=true.")
    port=int(os.getenv("PORT","8765"))
    db=database_url or os.getenv("TUBEMIND_DB","/tmp/tubemind-cloud.sqlite3")
    if not database_url: Path(db).parent.mkdir(parents=True,exist_ok=True)
    server=ThreadingHTTPServer(("0.0.0.0",port),CloudHandler)
    server.owner_password=password; server.session_secret=secret
    server.engine=WorkflowEngine(db)
    server.media=MediaLibrary(os.getenv("TUBEMIND_MEDIA_DIR","/tmp/tubemind/media"))
    print("TUBEMIND AI cloud preview listening on port",port)
    try: server.serve_forever()
    except KeyboardInterrupt: pass
    finally: server.server_close()
if __name__=="__main__": serve()
