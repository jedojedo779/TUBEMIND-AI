"""Small local CLI for the workflow engine."""
import argparse, json, sys
from .engine import WorkflowEngine, WorkflowError
from .api import serve

def main():
    parser=argparse.ArgumentParser(description="TUBEMIND AI local workflow engine")
    parser.add_argument("--db",default="data/tubemind.sqlite3")
    sub=parser.add_subparsers(dest="command",required=True)
    sub.add_parser("list")
    server=sub.add_parser("serve"); server.add_argument("--host",default="127.0.0.1"); server.add_argument("--port",type=int,default=8765); server.add_argument("--token-file",default=".tubemind-owner-token")
    create=sub.add_parser("create"); create.add_argument("--title",default="New production"); create.add_argument("--steps",required=True,help="JSON array of {skill,input} steps")
    for name in ("enqueue","run","approve","reject","show","retry"):
        p=sub.add_parser(name); p.add_argument("job_id")
        if name in ("approve","reject"): p.add_argument("--note",default="")
    args=parser.parse_args()
    if args.command=="serve": serve(args.host,args.port,args.db,args.token_file); return 0
    engine=WorkflowEngine(args.db)
    try:
        if args.command=="list": result=engine.list_jobs()
        elif args.command=="create": result=engine.create_workflow(json.loads(args.steps),args.title)
        elif args.command=="enqueue": result=engine.enqueue(args.job_id)
        elif args.command=="run": result=engine.run_next_step(args.job_id)
        elif args.command=="approve": result=engine.decide(args.job_id,"approve",args.note)
        elif args.command=="reject": result=engine.decide(args.job_id,"reject",args.note)
        elif args.command=="retry": result=engine.retry(args.job_id)
        else: result=engine.get_job(args.job_id)
        print(json.dumps(result,ensure_ascii=False,indent=2)); return 0
    except (WorkflowError,ValueError) as exc:
        print(json.dumps({"error":str(exc)},ensure_ascii=False),file=sys.stderr); return 2
if __name__=="__main__": raise SystemExit(main())
