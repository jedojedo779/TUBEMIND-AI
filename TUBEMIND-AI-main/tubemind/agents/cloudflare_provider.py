"""Optional Cloudflare Workers AI provider; never enabled implicitly.

The default is pinned to a model listed as available on Workers Free. The
application cannot inspect an account's billing plan or aggregate daily neuron
usage; keep the Cloudflare account on Workers Free to prevent paid overages.
"""
from __future__ import annotations

import json
import os
import re
import urllib.request
import urllib.error
from urllib.parse import quote


class CloudflareProviderError(RuntimeError):
    pass


# Deliberately narrow allowlist: do not let an environment override silently
# switch the app to a model that requires a paid plan.
FREE_FIRST_MODEL = "@cf/zai-org/glm-4.7-flash"


def _content_text(value):
    """Normalize text returned as a string or content-block list."""
    if isinstance(value, str):
        return value.strip()
    if isinstance(value, list):
        parts = []
        for item in value:
            if isinstance(item, str):
                parts.append(item)
            elif isinstance(item, dict):
                part = item.get("text")
                if isinstance(part, str):
                    parts.append(part)
        return "\n".join(part.strip() for part in parts if part and part.strip()).strip()
    return ""


def _extract_response_text(payload):
    """Accept Workers AI native and OpenAI-compatible chat response shapes."""
    if not isinstance(payload, dict):
        return ""

    candidates = [payload.get("result"), payload]
    for result in candidates:
        if not isinstance(result, dict):
            continue

        for key in ("response", "generated_text", "output_text", "text"):
            text = _content_text(result.get(key))
            if text:
                return text

        choices = result.get("choices")
        if isinstance(choices, list):
            for choice in choices:
                if not isinstance(choice, dict):
                    continue
                message = choice.get("message")
                if isinstance(message, dict):
                    text = _content_text(message.get("content"))
                    if text:
                        return text
                text = _content_text(choice.get("text"))
                if text:
                    return text
    return ""


class CloudflareWorkersAIProvider:
    def __init__(self, account_id=None, api_token=None, model=None, timeout=90):
        self.account_id = account_id or os.getenv("CLOUDFLARE_ACCOUNT_ID", "").strip()
        self.api_token = api_token or os.getenv("CLOUDFLARE_API_TOKEN", "").strip()
        self.model = (model or os.getenv("TUBEMIND_CLOUDFLARE_MODEL", FREE_FIRST_MODEL)).strip()
        self.timeout = timeout
        if not re.fullmatch(r"[a-fA-F0-9]{32}", self.account_id):
            raise CloudflareProviderError("Set a valid CLOUDFLARE_ACCOUNT_ID (32 hexadecimal characters).")
        if len(self.api_token) < 20:
            raise CloudflareProviderError("Set CLOUDFLARE_API_TOKEN on the server; never in the browser.")
        if self.model != FREE_FIRST_MODEL:
            raise CloudflareProviderError(
                "This free-first build only permits @cf/zai-org/glm-4.7-flash. "
                "Changing models requires a separate cost and access review."
            )

    def generate(self, system, prompt):
        url = (
            "https://api.cloudflare.com/client/v4/accounts/"
            + self.account_id
            + "/ai/run/"
            + quote(self.model, safe="@/.-_")
        )
        body = json.dumps({
            "messages": [
                {"role": "system", "content": system},
                {"role": "user", "content": prompt},
            ],
            "stream": False,
            "chat_template_kwargs": {"enable_thinking": False},
        }).encode()
        req = urllib.request.Request(
            url,
            data=body,
            headers={
                "Authorization": "Bearer " + self.api_token,
                "Content-Type": "application/json",
                "Accept": "application/json",
            },
            method="POST",
        )
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as response:
                payload = json.loads(response.read(2_000_000))
        except urllib.error.HTTPError as exc:
            raise CloudflareProviderError(
                "Cloudflare Workers AI request failed (HTTP "
                + str(exc.code)
                + "). Check model access and daily usage limits."
            ) from exc
        except (urllib.error.URLError, TimeoutError) as exc:
            raise CloudflareProviderError(
                "Could not reach Cloudflare Workers AI. Check network and provider status."
            ) from exc
        except (json.JSONDecodeError, ValueError) as exc:
            raise CloudflareProviderError("Cloudflare Workers AI returned an invalid response.") from exc

        text = _extract_response_text(payload)
        if not text:
            raise CloudflareProviderError("Cloudflare Workers AI returned no text in a recognized response field.")
        return {"text": text, "provider": "cloudflare-workers-ai", "model": self.model}
