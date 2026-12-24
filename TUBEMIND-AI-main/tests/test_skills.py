import json, unittest
from tubemind.skills.transcript import parse_transcript, analyse_edit, TranscriptError, merge_intervals
from tubemind.skills.packaging import check_title, score_hook
from tubemind.skills.retention import analyse_retention
from tubemind.skills.trends import analyse_trends
from tubemind.skills.contracts import validate_request
from tubemind.skills.registry import execute

class TranscriptTests(unittest.TestCase):
    def test_whisper_array_and_object(self):
        raw=json.dumps([{"start":0,"end":2,"text":"Hello world"}])
        self.assertEqual(parse_transcript(raw,format="json")[0],(0.0,2.0,"Hello world"))
        self.assertEqual(len(parse_transcript(json.dumps({"segments":json.loads(raw)}),format="json")),1)
    def test_srt_vtt(self):
        srt="1\n00:00:00,000 --> 00:00:02,000\nمرحبا بالعالم\n"
        vtt="WEBVTT\n\n00:00:00.000 --> 00:00:02.000\nHello world\n"
        self.assertEqual(parse_transcript(srt,format="srt")[0][2],"مرحبا بالعالم")
        self.assertEqual(parse_transcript(vtt,format="vtt")[0][2],"Hello world")
    def test_invalid_segment(self):
        with self.assertRaises(TranscriptError): parse_transcript('[{"start":2,"end":1,"text":"bad"}]',format="json")
    def test_merge_overlapping_intervals(self):
        self.assertEqual(merge_intervals([(0,3),(2,5),(8,9)]),[(0.0,5.0),(8.0,9.0)])
    def test_edit_union_not_double_counted(self):
        cues=[(0,2,"um"),(2.1,4,"um")]
        result=analyse_edit(cues,.1)
        self.assertLessEqual(result["removed"],result["duration"])

class PackagingTests(unittest.TestCase):
    def test_arabic_title_and_thumb(self):
        r=check_title("كيف تصنع فيديو بالذكاء الاصطناعي","ذكاء اصطناعي")
        self.assertIn("characters",r)
    def test_empty_title_rejected(self):
        with self.assertRaises(ValueError): check_title(" ")
    def test_arabic_hook(self):
        self.assertIn("score",score_hook("كيف تتجنب خسارة وقتك في صناعة الفيديو؟"))

class RetentionTests(unittest.TestCase):
    def test_header_and_numeric_rows(self):
        csv="Position,Retention\n0,100\n10,90\n20,80\n30,70\n40,60\n50,55\n60,50\n70,45\n"
        r=analyse_retention(csv,axis="seconds")
        self.assertEqual(r["points"],8)
        self.assertAlmostEqual(r["hook_loss"],30)
    def test_reject_duplicate_axis(self):
        with self.assertRaises(ValueError): analyse_retention("0,100\n0,90\n",axis="seconds")

class TrendTests(unittest.TestCase):
    def test_channel_median_and_thin_channels(self):
        rows=[{"channel":"A","title":f"v{i}","views":v} for i,v in enumerate([10,10,10,100])]
        rows += [{"channel":"B","title":"one","views":4}]
        r=analyse_trends(rows,minimum_multiple=2)
        self.assertEqual(r["outliers"][0]["multiple"],10.0)
        self.assertEqual(r["skipped_channels"][0]["channel"],"B")
    def test_bad_rows_reported(self):
        self.assertEqual(len(analyse_trends([{"views":"bad"}])["rejected_rows"]),1)

class ContractTests(unittest.TestCase):
    def test_registry_requires_review_and_has_no_side_effects(self):
        req=validate_request({"skill":"script.hook","request_id":"r1","input":{"hook":"How do you do this?"}})
        result=execute(req).to_dict()
        self.assertEqual(result["status"],"succeeded")
        self.assertTrue(result["requires_owner_review"])
        self.assertFalse(result["side_effects"])
    def test_unknown_skill_fails_safely(self):
        req=validate_request({"skill":"publish.now","request_id":"r2","input":{}})
        self.assertEqual(execute(req).status,"failed")
    def test_chapter_adapter_produces_draft_boundaries(self):
        srt="1\n00:00:00,000 --> 00:00:05,000\nمقدمة\n\n2\n00:00:15,000 --> 00:00:20,000\nالموضوع الأول\n\n3\n00:00:30,000 --> 00:00:35,000\nالموضوع الثاني\n\n4\n00:00:45,000 --> 00:00:50,000\nالخاتمة\n"
        req=validate_request({"skill":"transcript.chapters","request_id":"r3","input":{"content":srt,"format":"srt","target":3}})
        result=execute(req)
        self.assertEqual(result.status,"succeeded")
        self.assertTrue(result.output["valid"])
        self.assertTrue(result.requires_owner_review)

if __name__=="__main__": unittest.main()
