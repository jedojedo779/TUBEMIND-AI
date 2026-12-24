"""Defensive audience-retention CSV analysis with explicit axis units."""
from __future__ import annotations
import csv, io, math

def analyse_retention(source:str, *, axis:str="percent", duration_seconds:float|None=None)->dict:
    if axis not in {"percent","seconds"}: raise ValueError("axis must be 'percent' or 'seconds'")
    if axis=="percent" and duration_seconds is not None and duration_seconds<=0: raise ValueError("duration_seconds must be positive")
    rows=[]
    for row in csv.reader(io.StringIO(source)):
        nums=[]
        for cell in row:
            raw=cell.strip().replace("%","").replace(",","")
            try:
                value=float(raw)
                if math.isfinite(value): nums.append(value)
            except ValueError: pass
        if len(nums)>=2:
            x,y=nums[0],nums[1]
            if 0<=y<=100: rows.append((x,y))
    if len(rows)<2: raise ValueError("CSV must contain at least two numeric position/retention rows")
    rows.sort(key=lambda p:p[0])
    if any(a[0]==b[0] for a,b in zip(rows,rows[1:])): raise ValueError("Duplicate retention positions are not supported")
    if axis=="percent" and any(x<0 or x>100 for x,_ in rows): raise ValueError("Percent axis positions must be between 0 and 100")
    cutoff=30.0 if axis=="seconds" else (30/duration_seconds*100 if duration_seconds else 10.0)
    start=rows[0][1]
    hook_points=[y for x,y in rows if x<=cutoff]
    hook_end=hook_points[-1] if hook_points else start
    drops=[]
    for (x0,y0),(x1,y1) in zip(rows,rows[1:]):
        span=x1-x0
        if span<=0: continue
        drop=y0-y1
        if drop>0: drops.append({"from":x0,"to":x1,"lost":round(drop,2),"rate":drop/span})
    cliffs=sorted(drops,key=lambda d:d["rate"],reverse=True)[:5]
    for item in cliffs:
        item["at_seconds"]=round(item["from"]*duration_seconds/100,1) if axis=="percent" and duration_seconds else (round(item["from"],1) if axis=="seconds" else None)
    middle=[d["rate"] for d in drops if d["from"]>cutoff]
    return {"points":len(rows),"axis":axis,"start":start,"end":rows[-1][1],"hook_loss":round(start-hook_end,2),"cliffs":cliffs,"mean_middle_drop_per_unit":round(sum(middle)/len(middle),4) if middle else 0,"interpretation":"Descriptive signal only; not causal evidence."}
