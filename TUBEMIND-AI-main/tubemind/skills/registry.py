"""Allowlisted local skill registry. No network, publishing, or provider calls."""
from __future__ import annotations
from .contracts import SkillRequest, SkillResult
from . import transcript, packaging, retention, trends
from tubemind.agents.runtime import run_agent

SKILLS={"transcript.edit": "Parse transcript and propose non-destructive edit decisions.","transcript.chapters":"Create draft chapter boundaries from a transcript.","package.title":"Lint a title and thumbnail pairing.","script.hook":"Score a hook as an advisory heuristic.","analytics.retention":"Summarise a supplied retention CSV.","research.trends":"Rank supplied public-video observations against channel medians.","agent.generate":"Run a role-based local AI agent using the configured private provider."}

def execute(request:SkillRequest)->SkillResult:
    try:
        data=request.input
        if request.skill=="agent.generate": result=run_agent(data.get("agent_id",""),data.get("task",""),data.get("context"))
        elif request.skill=="transcript.edit":
            cues=transcript.parse_transcript(data.get("content",""),format=data.get("format"))
            result=transcript.analyse_edit(cues,float(data.get("floor",.45)))
        elif request.skill=="package.title": result=packaging.check_title(data.get("title",""),data.get("thumbnail"))
        elif request.skill=="script.hook": result=packaging.score_hook(data.get("hook",""))
        elif request.skill=="analytics.retention": result=retention.analyse_retention(data.get("csv",""),axis=data.get("axis","percent"),duration_seconds=data.get("duration_seconds"))
        elif request.skill=="research.trends": result=trends.analyse_trends(data.get("videos",[]),minimum_multiple=float(data.get("minimum_multiple",1.5)))
        elif request.skill=="transcript.chapters":
            cues=transcript.parse_transcript(data.get("content",""),format=data.get("format"))
            target=int(data.get("target",7))
            if not 3<=target<=30: raise ValueError("target must be between 3 and 30")
            duration=max(end for _,end,_ in cues); points=[0.0]
            candidates=sorted(((cues[i][0]-cues[i-1][1],cues[i][0]) for i in range(1,len(cues))),key=lambda item:(-item[0],item[1]))
            for _,point in candidates:
                if len(points)>=target: break
                if point-points[-1]>=10 and duration-point>=10 and all(abs(point-p)>=10 for p in points): points.append(point)
            points.sort(); chapters=[]
            for i,point in enumerate(points):
                end=points[i+1] if i+1<len(points) else duration
                if end-point<10: continue
                hh=int(point//3600); mm=int(point%3600//60); ss=int(point%60)
                label=f"{hh}:{mm:02d}:{ss:02d}" if hh else f"{mm}:{ss:02d}"
                words=" ".join(t for a,b,t in cues if a>=point and b<=end)
                chapters.append({"start":round(point,2),"label":label,"draft_title":words[:70] or "Section","seconds":round(end-point,2)})
            result={"valid":len(chapters)>=3 and bool(chapters) and chapters[0]["start"]==0 and all(c["seconds"]>=10 for c in chapters),"chapters":chapters,"titles_are_drafts":True}
        else: raise ValueError(f"Unknown skill: {request.skill}")
        return SkillResult(request.request_id,request.skill,"succeeded",result)
    except Exception as exc:
        return SkillResult(request.request_id,request.skill,"failed",error={"type":type(exc).__name__,"message":str(exc)})
