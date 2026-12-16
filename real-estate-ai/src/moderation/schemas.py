"""Draft internal contract; backend must map its DTOs to this snapshot."""

from decimal import Decimal
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, model_validator

POLICY_VERSION = "moderation-v1"
PROMPT_VERSION = "moderation-prompt-v1-draft"
IssueCode = Literal[
    "MISSING_REQUIRED_FIELD", "INVALID_PRICE", "INVALID_AREA",
    "TITLE_LENGTH_INVALID", "DESCRIPTION_LENGTH_INVALID", "INSUFFICIENT_IMAGES",
    "INVALID_ATTRIBUTE", "DUPLICATE_TITLE_SUSPECTED", "AREA_CONFLICT",
    "PRICE_CONFLICT", "ADDRESS_CONFLICT", "OUT_OF_SCOPE", "SPAM_SUSPECTED",
    "POLICY_VIOLATION_SUSPECTED", "CLAIM_REQUIRES_VERIFICATION",
    "PROMPT_INJECTION_SUSPECTED",
]


class ContractModel(BaseModel):
    model_config = ConfigDict(extra="forbid")


class ListingSnapshot(ContractModel):
    title: str = Field(max_length=2000)
    description: str = Field(max_length=20000)
    transaction_type: Literal["sale", "rent"]
    property_type: str = Field(min_length=1, max_length=100)
    price_mode: Literal["fixed", "negotiable"]
    price: Decimal | None = Field(default=None, allow_inf_nan=False)
    price_basis: Literal["total", "per_m2", "per_month", "per_year", "other"] | None = None
    currency: Literal["VND"] = "VND"
    area_m2: Decimal = Field(allow_inf_nan=False)
    area_type: Literal["land", "construction", "usable"]
    address: str = Field(max_length=2000)
    image_count: int = Field(ge=0, le=1000)
    attributes: dict[str, str | int | float | bool | None] = Field(default_factory=dict)
    legal_declaration: str | None = Field(default=None, max_length=5000)


class ModerationRequest(ContractModel):
    task_id: str = Field(min_length=1, max_length=100, pattern=r"^[a-zA-Z0-9_-]+$")
    listing_id: int = Field(gt=0)
    listing_version: int = Field(gt=0)
    policy_version: Literal["moderation-v1"] = POLICY_VERSION
    listing: ListingSnapshot


class Evidence(ContractModel):
    source: Literal["listing", "rule", "title_lookup"]
    field: str = Field(min_length=1, max_length=100)
    quote: str | None = Field(default=None, max_length=20000)
    related_listing_id: int | None = Field(default=None, gt=0)


class ModerationIssue(ContractModel):
    code: IssueCode
    severity: Literal["low", "medium", "high"]
    message: str = Field(min_length=1, max_length=2000)
    evidence: list[Evidence] = Field(min_length=1, max_length=20)
    suggested_action: Literal["request_changes", "human_review"]


class AnalysisResult(ContractModel):
    """Only analysis fields are supplied by a future model adapter."""

    issues: list[ModerationIssue] = Field(default_factory=list, max_length=100)
    requires_human_review: bool
    review_reason: str | None = Field(default=None, max_length=2000)

    @model_validator(mode="after")
    def review_requires_reason(self):
        if self.requires_human_review and not (self.review_reason or "").strip():
            raise ValueError("Human review requires a reason")
        return self


class TitleMatch(ContractModel):
    listing_id: int = Field(gt=0)
    title: str = Field(max_length=2000)


class TitleLookupResult(ContractModel):
    listing_id: int = Field(gt=0)
    listing_version: int = Field(gt=0)
    matches: list[TitleMatch] = Field(max_length=20)


class ModerationResponse(AnalysisResult):
    task_id: str
    listing_id: int
    listing_version: int
    policy_version: str = POLICY_VERSION
    prompt_version: str = PROMPT_VERSION
    model: str
    title_lookup: TitleLookupResult
    # Deliberately no final status: Spring Boot applies the business decision.
