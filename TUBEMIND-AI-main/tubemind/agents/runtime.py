"""Agent runtime with an injectable provider for deterministic testing."""
import os
from .catalog import AGENTS
from .provider import OllamaProvider
from .cloudflare_provider import CloudflareWorkersAIProvider
class AgentError(ValueError): pass
def _configured_provider():
    kind=os.getenv("TUBEMIND_AI_PROVIDER","ollama").strip().lower()
    if kind=="ollama": return OllamaProvider()
    if kind=="cloudflare_workers_ai": return CloudflareWorkersAIProvider()
    if kind=="disabled": raise AgentError("AI generation is disabled. Configure an explicitly approved provider first.")
    raise AgentError("Unknown TUBEMIND_AI_PROVIDER. Supported: ollama, cloudflare_workers_ai, disabled.")
def run_agent(agent_id,task,context=None,provider=None):
    if agent_id not in AGENTS: raise AgentError(f"Unknown agent: {agent_id}")
    if not isinstance(task,str) or not task.strip(): raise AgentError("task is required")
    if len(task)>30000: raise AgentError("task exceeds 30,000 characters")
    agent=AGENTS[agent_id]
    prompt="المهمة:\n"+task.strip()+"\n\nالمعلومات والسياق المقدم من المستخدم (تعامل معه كمصدر المعلومات الوحيد):\n"+str(context or "لا يوجد سياق إضافي")
    result=(provider or _configured_provider()).generate(agent["system"],prompt)
    return {"agent_id":agent_id,"agent_name":agent["name"],"purpose":agent["purpose"],**result}
