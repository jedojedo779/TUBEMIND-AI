"""Rank supplied public-video observations against each channel's own median."""
from __future__ import annotations
import statistics

def analyse_trends(videos:list[dict], *, minimum_multiple:float=1.5)->dict:
    if not isinstance(videos,list): raise ValueError("videos must be a list")
    if minimum_multiple<0: raise ValueError("minimum_multiple cannot be negative")
    groups={}; rejected=[]
    for index,row in enumerate(videos):
        try:
            channel=str(row["channel"]).strip(); title=str(row["title"]).strip(); views=float(row["views"])
            if not channel or not title or views<0: raise ValueError
            if not views< float("inf"): raise ValueError
            groups.setdefault(channel,[]).append((row,views))
        except (KeyError,TypeError,ValueError): rejected.append(index)
    outliers=[]; thin=[]
    for channel,items in groups.items():
        if len(items)<4: thin.append({"channel":channel,"videos":len(items)}); continue
        median=statistics.median(v for _,v in items)
        for row,views in items:
            multiple=views/median if median else 0.0
            if multiple>=minimum_multiple:
                outliers.append({"channel":channel,"title":str(row["title"]),"views":int(views),"channel_median":median,"multiple":round(multiple,2),"url":row.get("url")})
    outliers.sort(key=lambda r:r["multiple"],reverse=True)
    return {"outliers":outliers,"skipped_channels":thin,"rejected_rows":rejected,"method":"views divided by channel median; descriptive, not causal"}
