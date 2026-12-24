"""Safe local capability checks, Piper TTS, and FFmpeg slideshow rendering."""
from __future__ import annotations
import shutil, subprocess, uuid
from pathlib import Path
from .assets import MediaLibrary,MediaError

class MediaToolError(RuntimeError): pass

def capabilities():
 ffmpeg=shutil.which("ffmpeg"); ffprobe=shutil.which("ffprobe"); piper=shutil.which("piper")
 return {"ffmpeg":{"available":bool(ffmpeg),"path":ffmpeg},"ffprobe":{"available":bool(ffprobe),"path":ffprobe},
         "piper":{"available":bool(piper),"path":piper},"local_only":True,
         "features":{"asset_library":True,"srt_export":True,"tts_generation":bool(piper),"slideshow_render":bool(ffmpeg)}}

def generate_speech(text,model_path,library:MediaLibrary,voice_name="narration",timeout=180):
 if not isinstance(text,str) or not text.strip() or len(text)>20000: raise MediaToolError("Text must contain 1 to 20,000 characters")
 piper=shutil.which("piper")
 if not piper: raise MediaToolError("Piper is not installed. Install/configure the local Piper executable first.")
 model=Path(model_path).expanduser().resolve(strict=True)
 if not model.is_file() or model.suffix.lower()!=".onnx": raise MediaToolError("Select a valid local Piper .onnx voice model")
 output=library.renders/(uuid.uuid4().hex+".wav")
 try:
  run=subprocess.run([piper,"--model",str(model),"--output_file",str(output)],input=text, text=True,
                     capture_output=True,timeout=timeout,check=False)
 except subprocess.TimeoutExpired as exc:
  output.unlink(missing_ok=True); raise MediaToolError("Piper timed out while generating audio") from exc
 if run.returncode!=0 or not output.is_file() or output.stat().st_size==0:
  output.unlink(missing_ok=True); raise MediaToolError("Piper failed: "+(run.stderr or "no diagnostic output")[-1200:])
 return {"path":str(output),"name":voice_name,"size_bytes":output.stat().st_size,"format":"wav"}

def render_slideshow(asset_ids,library:MediaLibrary,duration_per_image=5,audio_asset_id=None,width=1280,height=720,fps=30):
 if not isinstance(asset_ids,list) or not 1<=len(asset_ids)<=30: raise MediaToolError("Choose between 1 and 30 image assets")
 if not 1<=float(duration_per_image)<=60: raise MediaToolError("Each image duration must be between 1 and 60 seconds")
 if width not in (1280,1920) or height not in (720,1080) or fps not in (24,25,30,50,60): raise MediaToolError("Unsupported render dimensions or frame rate")
 ffmpeg=shutil.which("ffmpeg")
 if not ffmpeg: raise MediaToolError("FFmpeg is not installed. Install the local FFmpeg executable first.")
 images=[library.resolve_asset(asset_id,"image") for asset_id in asset_ids]
 audio=library.resolve_asset(audio_asset_id,"audio") if audio_asset_id else None
 output=library.renders/(uuid.uuid4().hex+".mp4")
 cmd=[ffmpeg,"-hide_banner","-loglevel","error","-y"]
 for path in images: cmd.extend(["-loop","1","-t",str(float(duration_per_image)),"-i",str(path)])
 if audio: cmd.extend(["-i",str(audio)])
 filters=[]
 for i in range(len(images)):
  filters.append(f"[{i}:v]scale={width}:{height}:force_original_aspect_ratio=decrease,pad={width}:{height}:(ow-iw)/2:(oh-ih)/2,setsar=1,fps={fps},format=yuv420p[v{i}]")
 concat="".join(f"[v{i}]" for i in range(len(images)))+f"concat=n={len(images)}:v=1:a=0[vout]"
 filters.append(concat)
 cmd.extend(["-filter_complex",";".join(filters),"-map","[vout]"])
 if audio:
  cmd.extend(["-map",f"{len(images)}:a:0","-c:a","aac","-shortest"])
 else: cmd.extend(["-t",str(float(duration_per_image)*len(images))])
 cmd.extend(["-c:v","libx264","-preset","veryfast","-crf","23","-pix_fmt","yuv420p","-movflags","+faststart",str(output)])
 try: run=subprocess.run(cmd,capture_output=True,text=True,timeout=900,check=False)
 except subprocess.TimeoutExpired as exc:
  output.unlink(missing_ok=True); raise MediaToolError("FFmpeg render exceeded the 15-minute limit") from exc
 if run.returncode!=0 or not output.is_file() or output.stat().st_size==0:
  output.unlink(missing_ok=True); raise MediaToolError("FFmpeg render failed: "+(run.stderr or "no diagnostic output")[-2000:])
 return {"path":str(output),"size_bytes":output.stat().st_size,"duration_seconds":None if audio else float(duration_per_image)*len(images),"format":"mp4","images":len(images),"audio_included":bool(audio)}
