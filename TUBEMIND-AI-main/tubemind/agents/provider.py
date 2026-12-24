"""Optional Ollama provider; loopback-only and disabled until configured."""
from __future__ import annotations
import json, os, urllib.request, urllib.error
from urllib.parse import urlparse
class ProviderError(RuntimeError): pass
class OllamaProvider:
 def __init__(self,base_url=None,model=None,timeout=180):
  self.base_url=(base_url or os.getenv("TUBEMIND_OLLAMA_URL","http://127.0.0.1:11434")).rstrip("/")
  if urlparse(self.base_url).port is None: self.base_url += ":11434"
  parsed=urlparse(self.base_url)
  if parsed.scheme!="http" or parsed.hostname not in {"127.0.0.1","localhost","::1"} or parsed.port not in {None,11434}: raise ProviderError("For safety, Ollama must run on this computer at localhost:11434")
  self.model=model or os.getenv("TUBEMIND_OLLAMA_MODEL","").strip(); self.timeout=timeout
 def generate(self,system,prompt):
  if not self.model: raise ProviderError("No local model selected. Set TUBEMIND_OLLAMA_MODEL after installing a model in Ollama.")
  body=json.dumps({"model":self.model,"stream":False,"messages":[{"role":"system","content":system},{"role":"user","content":prompt}],"options":{"temperature":0.7}}).encode()
  req=urllib.request.Request(self.base_url+"/api/chat",data=body,headers={"Content-Type":"application/json"},method="POST")
  try:
   with urllib.request.urlopen(req,timeout=self.timeout) as response: data=json.loads(response.read(5000000))
  except urllib.error.URLError as exc: raise ProviderError("Could not reach local Ollama. Check that Ollama is running and the model is installed.") from exc
  except (TimeoutError,json.JSONDecodeError) as exc: raise ProviderError(f"Local model response failed: {exc}") from exc
  message=data.get("message",{}).get("content")
  if not isinstance(message,str) or not message.strip(): raise ProviderError("Local model returned an empty response")
  return {"text":message,"provider":"ollama-local","model":self.model}
