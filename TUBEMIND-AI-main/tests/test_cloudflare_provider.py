import json
import unittest
from unittest.mock import patch

from tubemind.agents.cloudflare_provider import (
    CloudflareProviderError,
    CloudflareWorkersAIProvider,
    FREE_FIRST_MODEL,
)


class FakeResponse:
    def __init__(self, payload):
        self.payload = json.dumps(payload).encode()

    def __enter__(self):
        return self

    def __exit__(self, *args):
        return False

    def read(self, limit):
        return self.payload[:limit]


class CloudflareProviderTests(unittest.TestCase):
    def setUp(self):
        self.account_id = "a" * 32
        self.token = "t" * 40

    def test_defaults_to_free_listed_multilingual_model(self):
        provider = CloudflareWorkersAIProvider(account_id=self.account_id, api_token=self.token)
        self.assertEqual(provider.model, FREE_FIRST_MODEL)

    def test_rejects_models_outside_free_first_allowlist(self):
        with self.assertRaises(CloudflareProviderError):
            CloudflareWorkersAIProvider(
                account_id=self.account_id,
                api_token=self.token,
                model="@cf/meta/llama-3.3-70b-instruct-fp8-fast",
            )

    def test_requires_valid_server_credentials(self):
        with self.assertRaises(CloudflareProviderError):
            CloudflareWorkersAIProvider(account_id="bad", api_token=self.token)
        with self.assertRaises(CloudflareProviderError):
            CloudflareWorkersAIProvider(account_id=self.account_id, api_token="short")

    def _generate_with_payload(self, payload):
        with patch("tubemind.agents.cloudflare_provider.urllib.request.urlopen") as urlopen:
            urlopen.return_value = FakeResponse(payload)
            provider = CloudflareWorkersAIProvider(account_id=self.account_id, api_token=self.token)
            return provider.generate("أنت كاتب", "اكتب مقدمة"), urlopen.call_args.args[0]

    def test_reads_workers_ai_native_response(self):
        result, request = self._generate_with_payload({"result": {"response": "نص عربي تجريبي"}})
        self.assertEqual(result["text"], "نص عربي تجريبي")
        self.assertIn(FREE_FIRST_MODEL, request.full_url)

    def test_reads_openai_compatible_chat_completion_response(self):
        result, request = self._generate_with_payload({
            "result": {
                "choices": [
                    {"message": {"role": "assistant", "content": "سيناريو عربي من النموذج"}}
                ]
            }
        })
        self.assertEqual(result["text"], "سيناريو عربي من النموذج")
        payload = json.loads(request.data)
        self.assertEqual(payload["messages"][1]["content"], "اكتب مقدمة")
        self.assertFalse(payload["stream"])
        self.assertFalse(payload["chat_template_kwargs"]["enable_thinking"])

    def test_reads_text_content_blocks(self):
        result, _ = self._generate_with_payload({
            "result": {"choices": [{"message": {"content": [{"type": "text", "text": "الجزء الأول"}, {"type": "text", "text": "الجزء الثاني"}]}}]}
        })
        self.assertEqual(result["text"], "الجزء الأول\nالجزء الثاني")

    def test_rejects_empty_model_response(self):
        with self.assertRaises(CloudflareProviderError):
            self._generate_with_payload({"result": {"response": "  ", "choices": []}})


if __name__ == "__main__":
    unittest.main()
