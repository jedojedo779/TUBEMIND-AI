import json,tempfile,threading,unittest,urllib.request,urllib.error
from http.server import ThreadingHTTPServer
from pathlib import Path
from tubemind.orchestration.cloud import CloudHandler,signature
from tubemind.orchestration.engine import WorkflowEngine
from tubemind.media.assets import MediaLibrary
class CloudAuthTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.server=ThreadingHTTPServer(("127.0.0.1",0),CloudHandler)
  self.server.owner_password="correct horse battery staple";self.server.session_secret="s"*48
  self.server.engine=WorkflowEngine(str(Path(self.tmp.name)/"db.sqlite"));self.server.media=MediaLibrary(Path(self.tmp.name)/"media")
  self.thread=threading.Thread(target=self.server.serve_forever,daemon=True);self.thread.start();self.base="http://127.0.0.1:"+str(self.server.server_port)
 def tearDown(self):self.server.shutdown();self.server.server_close();self.tmp.cleanup()
 def post(self,path,body,headers=None):
  req=urllib.request.Request(self.base+path,data=json.dumps(body).encode(),headers={"Content-Type":"application/json",**(headers or {})},method="POST")
  try:
   with urllib.request.urlopen(req) as r:return r.status,r.headers,r.read()
  except urllib.error.HTTPError as e:return e.code,e.headers,e.read()
 def session_headers(self,csrf=True):
  expiry="9999999999";nonce="test-nonce";sig=signature(self.server.session_secret,expiry+"."+nonce)
  h={"Cookie":"tubemind_session="+expiry+"."+nonce+"."+sig,"Origin":"https://example.test","Host":"example.test","X-Forwarded-Proto":"https"}
  if csrf:h["X-CSRF-Token"]=signature(self.server.session_secret,"csrf:"+nonce)
  return h
 def test_login_rejects_wrong_password_and_sets_secure_cookie(self):
  self.assertEqual(self.post("/auth/login",{"password":"wrong"})[0],401)
  status,headers,_=self.post("/auth/login",{"password":"correct horse battery staple"})
  self.assertEqual(status,200);cookie=headers.get("Set-Cookie","")
  self.assertIn("Secure",cookie);self.assertIn("HttpOnly",cookie);self.assertIn("SameSite=Strict",cookie)
 def test_signed_session_returns_bound_csrf_token(self):
  h=self.session_headers();req=urllib.request.Request(self.base+"/api/auth/session",headers={"Cookie":h["Cookie"]})
  with urllib.request.urlopen(req) as r:data=json.loads(r.read())
  self.assertEqual(data["csrf_token"],h["X-CSRF-Token"])
 def test_origin_accepts_forwarded_public_host_behind_proxy(self):
  handler=object.__new__(CloudHandler)
  handler.headers={"Origin":"https://public.example.test","Host":"internal-service:8765","X-Forwarded-Host":"public.example.test","X-Forwarded-Proto":"http"}
  self.assertTrue(handler._origin_ok())
 def test_origin_rejects_untrusted_host(self):
  handler=object.__new__(CloudHandler)
  handler.headers={"Origin":"https://attacker.example","Host":"public.example.test","X-Forwarded-Host":"public.example.test"}
  self.assertFalse(handler._origin_ok())
 def test_workflow_mutation_requires_csrf(self):
  h=self.session_headers(False)
  self.assertEqual(self.post("/api/jobs",{"pipeline":"script_and_shorts","brief":"test"},h)[0],403)
 def test_cloud_media_is_disabled(self):
  self.assertEqual(self.post("/api/media/assets/import",{"source_path":"/etc/passwd"},self.session_headers())[0],404)
 def test_health_is_public_for_host_health_checks(self):
  with urllib.request.urlopen(self.base+"/healthz") as r:self.assertEqual(json.loads(r.read())["ok"],True)
if __name__=="__main__":unittest.main()
