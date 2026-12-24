"""Multilingual title/thumbnail lint and hook scoring (heuristics, never predictions)."""
from __future__ import annotations
import re, unicodedata

STOP={"the","a","an","of","for","to","in","on","and","or","is","are","with","your","you","my","i","this","that","it","how","what","why","من","في","على","الى","إلى","عن","هذا","هذه","ما","كيف"}
VAGUE={"amazing","incredible","insane","crazy","huge","massive","ultimate","best","powerful","secret","revolutionary","رهيب","مذهل","الأفضل","سر"}
def words(text:str)->list[str]:
    return [w.casefold() for w in re.findall(r"[^\W_]+",unicodedata.normalize("NFKC",text),re.UNICODE)]
def check_title(title:str, thumbnail:str|None=None)->dict:
    if not isinstance(title,str) or not title.strip(): raise ValueError("title must be a non-empty string")
    t=title.strip(); tokens=words(t); issues=[]; good=[]; n=len(t)
    if n>100: issues.append({"code":"hard-length","message":f"{n} characters; review platform limits"})
    elif n>60: issues.append({"code":"desktop-length","message":"Title exceeds the 60-character review guideline"})
    else: good.append("Within the 60-character review guideline")
    if n>40: issues.append({"code":"mobile-length","message":"Check whether the subject survives the first 40 characters"})
    vague=sorted(set(tokens)&VAGUE)
    if vague: issues.append({"code":"vague","message":"Replace vague wording: "+", ".join(vague)})
    if not any(any(ch.isdigit() for ch in token) for token in tokens): good.append("No unsupported number inserted by the tool")
    if thumbnail is not None:
        shared=(set(tokens)-STOP)&(set(words(thumbnail))-STOP)
        if shared: issues.append({"code":"duplicate","message":"Title/thumbnail share: "+", ".join(sorted(shared))})
        if len(words(thumbnail))>4: issues.append({"code":"thumbnail-length","message":"Thumbnail text exceeds four tokens"})
    score=max(0,min(100,100-14*len(issues)+4*len(good)))
    return {"title":t,"characters":n,"score":score,"issues":issues,"positive":good,"score_is_heuristic":True}
def score_hook(hook:str)->dict:
    if not isinstance(hook,str) or not hook.strip(): raise ValueError("hook must be non-empty")
    tokens=words(hook)
    specific=min(100,34+22*sum(ch.isdigit() for ch in hook)-12*sum(w in VAGUE for w in tokens))
    address=min(100,26+20*sum(w in {"you","your","أنت","انت","لك","عندك"} for w in tokens))
    stakes=min(100,22+26*sum(w in {"lose","lost","waste","risk","stop","fail","تخسر","خسارة","توقف"} for w in tokens))
    curiosity=min(100,24+17*sum(w in {"why","how","what","which","but","nobody","لماذا","كيف","ماذا","لكن"} for w in tokens)+(18 if hook.strip().endswith(("?","؟")) else 0))
    count=len(tokens); brevity=100 if 9<=count<=24 else max(10,100-7*max(0,count-24)-11*max(0,9-count))
    props={"specificity":specific,"address":address,"stakes":stakes,"curiosity":curiosity,"brevity":brevity}
    values=list(props.values()); verdict=round(.6*(sum(values)/len(values))+.4*min(values))
    return {"hook":hook.strip(),"properties":props,"score":verdict,"rating":"strong" if verdict>=72 else "workable" if verdict>=55 else "weak","score_is_heuristic":True}
