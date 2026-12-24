import tempfile,unittest
from pathlib import Path
from unittest.mock import patch
from tubemind.media.assets import MediaLibrary,MediaError
from tubemind.media.subtitles import build_srt,write_srt,SubtitleError
from tubemind.media.tools import capabilities,generate_speech,render_slideshow,MediaToolError

class MediaLibraryTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory(); self.root=Path(self.tmp.name); self.library=MediaLibrary(self.root/"media")
 def tearDown(self): self.tmp.cleanup()
 def test_import_and_resolve_image(self):
  source=self.root/"photo.png"; source.write_bytes(b"fake-image")
  item=self.library.import_file(source,"لقطة.png")
  self.assertEqual(item["kind"],"image")
  self.assertTrue(self.library.resolve_asset(item["id"],"image").is_file())
  self.assertEqual(len(self.library.list_assets()),1)
 def test_reject_unsupported_and_empty_files(self):
  bad=self.root/"file.exe"; bad.write_bytes(b"x")
  with self.assertRaises(MediaError): self.library.import_file(bad)
  empty=self.root/"empty.wav"; empty.write_bytes(b"")
  with self.assertRaises(MediaError): self.library.import_file(empty)
 def test_asset_type_is_enforced(self):
  source=self.root/"photo.jpg"; source.write_bytes(b"x")
  item=self.library.import_file(source)
  with self.assertRaises(MediaError): self.library.resolve_asset(item["id"],"audio")

class SubtitleTests(unittest.TestCase):
 def test_srt_arabic_format_and_write(self):
  cues=[{"start":0,"end":2.25,"text":"مرحبا بالعالم"},{"start":2.5,"end":4,"text":"هذا اختبار"}]
  content=build_srt(cues)
  self.assertIn("00:00:00,000 --> 00:00:02,250",content)
  self.assertIn("مرحبا بالعالم",content)
  with tempfile.TemporaryDirectory() as tmp:
   path=write_srt(cues,Path(tmp)/"out.srt")
   self.assertTrue(path.is_file())
   self.assertTrue(path.read_bytes().startswith(b"\xef\xbb\xbf"))
 def test_overlapping_or_invalid_cues_rejected(self):
  with self.assertRaises(SubtitleError): build_srt([{"start":0,"end":3,"text":"a"},{"start":2,"end":4,"text":"b"}])
  with self.assertRaises(SubtitleError): build_srt([{"start":2,"end":1,"text":"bad"}])

class MediaToolsTests(MediaLibraryTests):
 def test_capabilities_are_explicit(self):
  result=capabilities()
  self.assertIn("ffmpeg",result); self.assertTrue(result["local_only"])
  self.assertTrue(result["features"]["srt_export"])
 def test_piper_missing_is_actionable(self):
  with patch("tubemind.media.tools.shutil.which",return_value=None):
   with self.assertRaisesRegex(MediaToolError,"Piper is not installed"):
    generate_speech("مرحبا",str(self.root/"voice.onnx"),self.library)
 def test_ffmpeg_missing_is_actionable(self):
  source=self.root/"slide.png"; source.write_bytes(b"image")
  item=self.library.import_file(source)
  with patch("tubemind.media.tools.shutil.which",return_value=None):
   with self.assertRaisesRegex(MediaToolError,"FFmpeg is not installed"):
    render_slideshow([item["id"]],self.library)
 def test_slideshow_render_uses_local_ffmpeg(self):
  source=self.root/"slide.png"; source.write_bytes(b"image")
  item=self.library.import_file(source)
  def fake_run(cmd,**kwargs):
   Path(cmd[-1]).write_bytes(b"fake-mp4")
   class Result: returncode=0; stderr=""
   return Result()
  with patch("tubemind.media.tools.shutil.which",return_value="/usr/bin/ffmpeg"),patch("tubemind.media.tools.subprocess.run",side_effect=fake_run) as run:
   result=render_slideshow([item["id"]],self.library)
  self.assertTrue(Path(result["path"]).is_file())
  self.assertIn("-filter_complex",run.call_args.args[0])
  self.assertEqual(result["format"],"mp4")

if __name__=="__main__": unittest.main()
