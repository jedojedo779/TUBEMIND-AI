"""Owner-local media asset library with bounded, explicit imports."""
from __future__ import annotations
import json, mimetypes, shutil, uuid
from pathlib import Path

ALLOWED={".png",".jpg",".jpeg",".webp",".gif",".mp4",".mov",".mkv",".webm",".mp3",".wav",".m4a",".aac",".flac",".ogg",".srt",".vtt"}
MAX_IMPORT_BYTES=500*1024*1024

class MediaError(ValueError): pass

class MediaLibrary:
 def __init__(self,root="data/media"):
  self.root=Path(root).resolve()
  self.assets=self.root/"assets"; self.renders=self.root/"renders"; self.models=self.root/"models"
  for p in (self.assets,self.renders,self.models): p.mkdir(parents=True,exist_ok=True)
  self.index=self.root/"assets.json"
  if not self.index.exists(): self.index.write_text("[]",encoding="utf-8")
 def _items(self):
  try: data=json.loads(self.index.read_text(encoding="utf-8"))
  except (OSError,json.JSONDecodeError) as exc: raise MediaError("Asset index is unreadable") from exc
  if not isinstance(data,list): raise MediaError("Asset index is invalid")
  return data
 def list_assets(self): return self._items()
 def import_file(self,source_path,name=None):
  try: source=Path(source_path).expanduser().resolve(strict=True)
  except (OSError,TypeError,ValueError) as exc: raise MediaError("Selected source file could not be found") from exc
  if not source.is_file(): raise MediaError("Selected source is not a file")
  if source.suffix.lower() not in ALLOWED: raise MediaError("Unsupported media file extension")
  size=source.stat().st_size
  if size<=0 or size>MAX_IMPORT_BYTES: raise MediaError("File must be between 1 byte and 500 MB")
  asset_id=uuid.uuid4().hex
  safe_name=Path(name or source.name).name
  if not safe_name or safe_name in {".",".."}: raise MediaError("Invalid asset name")
  target=self.assets/(asset_id+source.suffix.lower())
  try: shutil.copy2(source,target)
  except OSError as exc: raise MediaError("Could not copy the selected media file") from exc
  kind=("image" if source.suffix.lower() in {".png",".jpg",".jpeg",".webp",".gif"} else
        "video" if source.suffix.lower() in {".mp4",".mov",".mkv",".webm"} else
        "audio" if source.suffix.lower() in {".mp3",".wav",".m4a",".aac",".flac",".ogg"} else "subtitle")
  item={"id":asset_id,"name":safe_name,"kind":kind,"extension":source.suffix.lower(),
        "size_bytes":size,"mime_type":mimetypes.guess_type(source.name)[0] or "application/octet-stream",
        "path":str(target.relative_to(self.root)).replace("\\","/")}
  items=self._items(); items.append(item); self._save(items)
  return item
 def _save(self,items):
  temp=self.index.with_suffix(".tmp")
  temp.write_text(json.dumps(items,ensure_ascii=False,indent=2),encoding="utf-8")
  temp.replace(self.index)
 def resolve_asset(self,asset_id,kind=None):
  for item in self._items():
   if item.get("id")==asset_id:
    if kind and item.get("kind")!=kind: raise MediaError("Asset has the wrong media type")
    path=(self.root/item["path"]).resolve()
    if self.root not in path.parents or not path.is_file(): raise MediaError("Asset file is missing or outside the media library")
    return path
  raise MediaError("Asset not found")
