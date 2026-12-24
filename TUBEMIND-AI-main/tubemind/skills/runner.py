"""JSON-lines entry point for deterministic skill adapters."""
from __future__ import annotations
import json,sys
from .contracts import validate_request
from .registry import execute,SKILLS

def main()->int:
    if len(sys.argv)>1 and sys.argv[1]=="--list":
        print(json.dumps({"skills":SKILLS},ensure_ascii=False,indent=2)); return 0
    try: payload=json.load(sys.stdin); request=validate_request(payload)
    except Exception as exc:
        print(json.dumps({"status":"failed","error":{"type":type(exc).__name__,"message":str(exc)}},ensure_ascii=False)); return 2
    result=execute(request); print(json.dumps(result.to_dict(),ensure_ascii=False)); return 0 if result.status=="succeeded" else 1
if __name__=="__main__": raise SystemExit(main())
