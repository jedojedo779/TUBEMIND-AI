"""Validated transcript parsing and edit-decision analysis.

Independent TUBEMIND implementation; upstream repository remains untouched.
"""
from __future__ import annotations
import json, re
from pathlib import Path
from typing import Iterable

class TranscriptError(ValueError):
    pass

def parse_timestamp(value: str) -> float:
    value=value.strip().replace(",", ".")
    parts=value.split(":")
    try:
        if len(parts)==3:
            h,m,s=parts; result=int(h)*3600+int(m)*60+float(s)
        elif len(parts)==2:
            m,s=parts; result=int(m)*60+float(s)
        else: raise ValueError
    except (ValueError,TypeError) as exc:
        raise TranscriptError(f"Invalid timestamp: {value!r}") from exc
    if result<0: raise TranscriptError("Timestamp cannot be negative")
    return result

def _normalise_segments(rows: Iterable[dict]) -> list[tuple[float,float,str]]:
    cues=[]
    for index,row in enumerate(rows):
        if not isinstance(row,dict): raise TranscriptError(f"Segment {index} must be an object")
        try: start=float(row["start"]); end=float(row["end"])
        except (KeyError,TypeError,ValueError) as exc: raise TranscriptError(f"Segment {index} needs numeric start and end") from exc
        text=str(row.get("text") or "").strip()
        if start<0 or end<=start: raise TranscriptError(f"Segment {index} has invalid interval {start}..{end}")
        if text: cues.append((start,end,text))
    cues.sort(key=lambda c:(c[0],c[1]))
    return cues

def parse_transcript(source: str | Path, *, format: str | None = None) -> list[tuple[float,float,str]]:
    path=Path(source) if isinstance(source,Path) else None
    if path is not None:
        raw=path.read_text(encoding="utf-8-sig",errors="strict"); fmt=(format or path.suffix.lstrip(".")).lower()
    else:
        raw=str(source); fmt=(format or "").lower()
    if fmt=="json" or (not fmt and raw.lstrip().startswith(("[","{"))):
        try: data=json.loads(raw)
        except json.JSONDecodeError as exc: raise TranscriptError(f"Malformed transcript JSON: {exc.msg}") from exc
        rows=data if isinstance(data,list) else data.get("segments") if isinstance(data,dict) else None
        if not isinstance(rows,list): raise TranscriptError("JSON transcript must be a segment list or an object with 'segments'")
        return _normalise_segments(rows)
    cues=[]; current=None
    timing=re.compile(r"^\s*(?:(\d{1,2}):)?\d{1,2}:\d{2}[.,]\d{1,3}\s*-->\s*(?:(\d{1,2}):)?\d{1,2}:\d{2}[.,]\d{1,3}")
    for line in raw.splitlines():
        match=timing.match(line)
        if match:
            if current and current[2]: cues.append((current[0],current[1]," ".join(current[2])))
            times=re.findall(r"\d{1,2}:\d{2}(?::\d{2})?[.,]\d{1,3}",line)
            current=[parse_timestamp(times[0]),parse_timestamp(times[1]),[]]
        elif current is not None and line.strip() and not line.strip().isdigit() and not line.startswith(("NOTE","WEBVTT")):
            current[2].append(re.sub(r"<[^>]+>","",line.strip()))
    if current and current[2]: cues.append((current[0],current[1]," ".join(current[2])))
    if not cues: raise TranscriptError("No timestamped transcript cues found")
    return _normalise_segments([{"start":a,"end":b,"text":t} for a,b,t in cues])

def merge_intervals(intervals: Iterable[tuple[float,float]]) -> list[tuple[float,float]]:
    ordered=sorted((float(a),float(b)) for a,b in intervals if b>a); merged=[]
    for start,end in ordered:
        if not merged or start>merged[-1][1]: merged.append([start,end])
        else: merged[-1][1]=max(merged[-1][1],end)
    return [(a,b) for a,b in merged]

def analyse_edit(cues: list[tuple[float,float,str]], floor: float=0.45) -> dict:
    if floor<0: raise ValueError("floor must be non-negative")
    if not cues: raise TranscriptError("Cannot analyse an empty transcript")
    filler=re.compile(r"^[\W_]*(?:(?:um+|uh+|er+|ah+|so|okay|ok|right|yeah|like|anyway|basically|actually|you know|i mean)[\W_]*)+$",re.I)
    cuts=[]
    for i,(start,end,text) in enumerate(cues):
        if filler.match(text): cuts.append({"kind":"FILLER","start":start,"end":end,"why":text[:48]})
        if i:
            gap=start-cues[i-1][1]
            if gap>floor:
                pad=floor/2
                cuts.append({"kind":"DEAD","start":cues[i-1][1]+pad,"end":start-pad,"why":f"{gap:.2f}s gap"})
        if text and not filler.match(text):
            previous=next((c for c in reversed(cues[:i]) if c[2] and not filler.match(c[2])),None)
            if previous:
                words=lambda s: re.findall(r"[^\W_]+",s.casefold(),re.UNICODE)[:5]
                if len(words(previous[2]))>=3 and words(previous[2])==words(text):
                    cuts.append({"kind":"REPEAT","start":previous[0],"end":previous[1],"why":"repeated opening"})
    intervals=merge_intervals((c["start"],c["end"]) for c in cuts)
    removed=sum(b-a for a,b in intervals); duration=max(e for _,e,_ in cues)
    return {"duration":round(duration,3),"cuts":sorted(cuts,key=lambda c:c["start"]),"removed":round(removed,3),"out":round(max(0,duration-removed),3)}
