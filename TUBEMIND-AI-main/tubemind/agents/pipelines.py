"""Evidence-first, approval-gated production pipelines."""
PIPELINES = [
 {"id":"youtube_episode","name":"إنتاج حلقة يوتيوب موثقة","description":"بحث من المصادر المقدمة، تدقيق الأدلة، كتابة ومراجعة السيناريو، ثم الإخراج والصوت والترجمة والمونتاج وSEO وShorts وتجهيز النشر.","agents":["researcher","fact_checker","scriptwriter","quality_editor","director","voice_director","subtitle_editor","editor","seo","thumbnail_designer","shorts","publisher_assistant"]},
 {"id":"script_and_shorts","name":"سيناريو ومقاطع قصيرة موثقة","description":"مراجعة الأدلة قبل الكتابة، تدقيق السيناريو العربي، ثم استخراج المقاطع القصيرة.","agents":["researcher","fact_checker","scriptwriter","quality_editor","shorts"]},
 {"id":"visual_plan","name":"خطة إخراج فني","description":"تحويل سيناريو موجود إلى خطة مشاهد قابلة للمراجعة.","agents":["director"]},
 {"id":"evidence_to_episode","name":"من المصادر إلى حلقة موثقة","description":"بحث وتدقيق وكتابة ومراجعة لغوية ثم مراحل الإنتاج الكاملة، مع موافقة المالك بعد كل مرحلة.","agents":["researcher","fact_checker","scriptwriter","quality_editor","director","voice_director","subtitle_editor","editor","seo","thumbnail_designer","shorts","publisher_assistant"]},
 {"id":"post_publish_review","name":"مراجعة أداء منشور","description":"تحليل ملف أداء يقدمه المالك واقتراح تجارب تحسين.","agents":["analytics_analyst"]}
]
def list_pipelines():
 return [dict(p) for p in PIPELINES]
def build_pipeline(pipeline_id,brief,context=""):
 pipelines={p["id"]:p for p in list_pipelines()}
 if pipeline_id not in pipelines: raise ValueError("Unknown production pipeline")
 if not isinstance(brief,str) or not brief.strip(): raise ValueError("brief is required")
 steps=[]
 for i,agent_id in enumerate(pipelines[pipeline_id]["agents"]):
  steps.append({"skill":"agent.generate","input":{"agent_id":agent_id,"task":brief if i==0 else "تابع المرحلة السابقة وفق دورك. حافظ على قرارات المالك ولا تضف حقائق أو مصادر غير موجودة.","context":context if i==0 else {"$previous_output":True}}})
 return steps
