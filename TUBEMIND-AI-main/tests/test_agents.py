import unittest
from tubemind.agents.catalog import AGENTS
from tubemind.agents.pipelines import build_pipeline, list_pipelines
from tubemind.agents.runtime import run_agent
from tubemind.agents.provider import OllamaProvider,ProviderError
class FakeProvider:
 def __init__(self): self.prompts=[]
 def generate(self,system,prompt):
  self.prompts.append(prompt)
  return {"text":"مخرج تجريبي","provider":"fake","model":"test"}
class AgentTests(unittest.TestCase):
 def test_catalog_contains_specialist_roles(self):
  expected={"planner","researcher","fact_checker","scriptwriter","quality_editor","director","voice_director","subtitle_editor","editor","seo","thumbnail_designer","shorts","publisher_assistant","analytics_analyst"}
  self.assertTrue(expected.issubset(AGENTS))
 def test_runtime_injectable(self):
  result=run_agent("scriptwriter","اكتب مقدمة",{"topic":"التعلم"},FakeProvider())
  self.assertEqual(result["provider"],"fake"); self.assertIn("كاتب السيناريو",result["agent_name"])
 def test_runtime_formats_prompt_with_real_line_breaks(self):
  provider=FakeProvider()
  run_agent("scriptwriter","اكتب مقدمة",{"topic":"التعلم"},provider)
  self.assertIn("\n",provider.prompts[0])
  self.assertNotIn("\\n",provider.prompts[0])
 def test_unknown_agent(self):
  with self.assertRaises(ValueError): run_agent("admin","do anything",provider=FakeProvider())
 def test_pipeline_chains_previous_output(self):
  steps=build_pipeline("youtube_episode","موضوع الحلقة")
  self.assertEqual(len(steps),12); self.assertEqual(steps[1]["input"]["context"],{"$previous_output":True})
  self.assertEqual([s["input"]["agent_id"] for s in steps[:5]],["researcher","fact_checker","scriptwriter","quality_editor","director"])
 def test_short_pipeline_checks_evidence_and_language_before_shorts(self):
  steps=build_pipeline("script_and_shorts","موضوع الحلقة")
  self.assertEqual([s["input"]["agent_id"] for s in steps],["researcher","fact_checker","scriptwriter","quality_editor","shorts"])
 def test_evidence_pipeline_is_reviewable_and_ordered(self):
  steps=build_pipeline("evidence_to_episode","موضوع الحلقة",{"sources":[{"title":"مصدر","excerpt":"مقتطف موثق"}]})
  ids=[step["input"]["agent_id"] for step in steps]
  self.assertEqual(ids[:5],["researcher","fact_checker","scriptwriter","quality_editor","director"])
  self.assertEqual(len(ids),12); self.assertTrue(all(step["skill"]=="agent.generate" for step in steps))
 def test_post_publish_analytics_is_separate(self):
  steps=build_pipeline("post_publish_review","حلل التقرير")
  self.assertEqual([s["input"]["agent_id"] for s in steps],["analytics_analyst"])
 def test_pipeline_listing_is_copy(self):
  items=list_pipelines(); items[0]["name"]="mutated"
  self.assertNotEqual(items[0]["name"],list_pipelines()[0]["name"])
 def test_provider_rejects_remote_host(self):
  with self.assertRaises(ProviderError): OllamaProvider("http://example.com:11434","model")
if __name__=="__main__": unittest.main()
