"""Subtitle formatting and export helpers."""
from __future__ import annotations
import re
class SubtitleError(ValueError): pass
def _stamp(seconds,comma=True):
 if not isinstance(seconds,(int,float)) or seconds<0: raise SubtitleError("Subtitle times must be non-negative numbers")
 ms=round(seconds*1000); hours,rem=divmod(ms,3600000); minutes,rem=divmod(rem,60000); secs,millis=divmod(rem,1000)
 sep="," if comma else "."
 return f"{hours:02d}:{minutes:02d}:{secs:02d}{sep}{millis:03d}"
def build_srt(cues):
 if not isinstance(cues,list) or not cues: raise SubtitleError("At least one subtitle cue is required")
 lines=[]; previous_end=-1
 for i,cue in enumerate(cues,1):
  if not isinstance(cue,dict): raise SubtitleError("Each cue must be an object")
  start,end,text=cue.get("start"),cue.get("end"),cue.get("text")
  if not isinstance(start,(int,float)) or not isinstance(end,(int,float)) or start<0 or end<=start: raise SubtitleError(f"Invalid time range in cue {i}")
  if start<previous_end: raise SubtitleError(f"Cue {i} overlaps the previous cue")
  if not isinstance(text,str) or not text.strip() or len(text)>1000: raise SubtitleError(f"Invalid text in cue {i}")
  lines.extend([str(i),f"{_stamp(start)} --> {_stamp(end)}",text.strip(),""])
  previous_end=end
 return "\n".join(lines).rstrip()+"\n"
def write_srt(cues,destination):
 content=build_srt(cues); path=destination
 path.parent.mkdir(parents=True,exist_ok=True); path.write_text(content,encoding="utf-8-sig")
 return path
