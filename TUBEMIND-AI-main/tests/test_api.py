import tempfile,unittest,threading,json,urllib.request,urllib.error
from pathlib import Path
from http.server import ThreadingHTTPServer
from tubemind.orchestration.api import Handler
from tubemind.orchestration.engine import WorkflowEngine
from tubemind.media.assets import MediaLibrary
class ApiTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory(); self.server=ThreadingHTTPServer(("127.0.0.1",0),Handler); self.server.owner_token="test-token"; self.server.engine=WorkflowEngine(str(Path(self.tmp.name)/"db.sqlite")); self.server.media=MediaLibrary(Path(self.tmp.name)/"media"); self.thread=threading.Thread(target=self.server.serve_forever,daemon=True); self.thread.start(); self.base="http://127.0.0.1:"+str(self.server.server_port)
 def tearDown(self): self.server.shutdown(); self.server.server_close(); self.tmp.cleanup()
 def req(self,path,method="GET",body=None,auth=True):
  data=json.dumps(body).encode() if body is not None else None; headers={"Authorization":"Bearer test-token"} if auth else {}
  if data: headers["Content-Type"]="application/json"
  request=urllib.request.Request(self.base+path,data=data,headers=headers,method=method)
  try:
   with urllib.request.urlopen(request) as r: return r.status,json.loads(r.read())
  except urllib.error.HTTPError as e: return e.code,json.loads(e.read())
 def test_dashboard_and_auth(self):
  with urllib.request.urlopen(self.base+"/") as r: self.assertIn(b"TUBEMIND AI",r.read())
  self.assertEqual(self.req("/api/jobs",auth=False)[0],401)
 def test_create_and_read_job(self):
  status,j=self.req("/api/jobs","POST",{"pipeline":"script_and_shorts","brief":"فكرة"}); self.assertEqual(status,201); self.assertEqual(len(j["steps"]),5); self.assertEqual(self.req("/api/jobs/"+j["id"])[0],200)
 def test_media_capabilities_are_owner_protected(self):
  self.assertEqual(self.req("/api/media/capabilities",auth=False)[0],401)
  status,data=self.req("/api/media/capabilities"); self.assertEqual(status,200); self.assertTrue(data["local_only"])
 def test_subtitle_export_endpoint(self):
  status,data=self.req("/api/media/subtitles/srt","POST",{"cues":[{"start":0,"end":1.5,"text":"اختبار"}]})
  self.assertEqual(status,201); self.assertTrue(Path(data["path"]).is_file())
 def test_invalid_media_import_is_client_error(self):
  status,data=self.req("/api/media/assets/import","POST",{"source_path":str(Path(self.tmp.name)/"missing.png")})
  self.assertEqual(status,400); self.assertIn("error",data)
 def test_generated_file_download_is_owner_protected(self):
  file=Path(self.tmp.name)/"media"/"renders"/"sample.srt"; file.write_text("subtitle",encoding="utf-8")
  request=urllib.request.Request(self.base+"/api/media/files/sample.srt",headers={"Authorization":"Bearer test-token"})
  with urllib.request.urlopen(request) as response: self.assertEqual(response.read(),b"subtitle")
  self.assertEqual(self.req("/api/media/files/sample.srt",auth=False)[0],401)
 def test_unknown_route(self): self.assertEqual(self.req("/api/nope")[0],404)
if __name__=="__main__": unittest.main()
