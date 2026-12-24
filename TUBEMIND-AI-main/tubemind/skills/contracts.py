"""Stable JSON-friendly contracts for skill execution and artifact review."""
from __future__ import annotations
from dataclasses import dataclass, asdict
from typing import Any

@dataclass(frozen=True)
class SkillRequest:
    skill: str
    input: dict[str, Any]
    request_id: str

@dataclass(frozen=True)
class SkillResult:
    request_id: str
    skill: str
    status: str
    output: dict[str, Any] | None = None
    error: dict[str, str] | None = None
    requires_owner_review: bool = True
    side_effects: bool = False
    def to_dict(self)->dict[str,Any]: return asdict(self)

class SkillInputError(ValueError): pass

def validate_request(payload:dict[str,Any])->SkillRequest:
    if not isinstance(payload,dict): raise SkillInputError("Request must be a JSON object")
    skill=payload.get("skill"); data=payload.get("input"); request_id=payload.get("request_id")
    if not isinstance(skill,str) or not skill.strip(): raise SkillInputError("skill is required")
    if not isinstance(data,dict): raise SkillInputError("input must be an object")
    if not isinstance(request_id,str) or not request_id.strip(): raise SkillInputError("request_id is required")
    return SkillRequest(skill.strip(),data,request_id.strip())
