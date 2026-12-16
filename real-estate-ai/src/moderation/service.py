"""Application orchestration with replaceable, explicitly configured adapters."""

from typing import Protocol

from src.moderation.rules import check_rules
from src.moderation.schemas import (
    AnalysisResult, Evidence, ModerationIssue, ModerationRequest,
    ModerationResponse, TitleLookupResult,
)


class AnalysisUnavailable(RuntimeError):
    pass


class Analyzer(Protocol):
    model_name: str

    async def analyze(self, request: ModerationRequest, titles: TitleLookupResult) -> AnalysisResult: ...


class TitleLookup(Protocol):
    async def lookup(self, request: ModerationRequest) -> TitleLookupResult: ...


class ModerationService:
    def __init__(self, titles: TitleLookup, analyzer: Analyzer | None = None):
        self.titles = titles
        self.analyzer = analyzer

    async def analyze(self, request: ModerationRequest) -> ModerationResponse:
        if self.analyzer is None:
            raise AnalysisUnavailable("Model adapter is not configured")
        titles = await self.titles.lookup(request)
        result = AnalysisResult.model_validate(
            await self.analyzer.analyze(request, titles)
        )
        # Model evidence can only quote fields of the current listing. Rule/tool
        # evidence is created by application code, never accepted from the model.
        data = request.listing.model_dump()
        for issue in result.issues:
            for evidence in issue.evidence:
                value = data.get(evidence.field)
                if (evidence.source != "listing" or not evidence.quote or
                        not isinstance(value, str) or evidence.quote not in value or
                        evidence.related_listing_id is not None):
                    raise AnalysisUnavailable("Model returned invalid evidence")
        issues = check_rules(request.listing) + result.issues
        if titles.matches:
            issues.append(ModerationIssue(
                code="DUPLICATE_TITLE_SUSPECTED", severity="medium",
                message="Tiêu đề trùng với tin khác của cùng người đăng; cần đối chiếu.",
                suggested_action="human_review",
                evidence=[Evidence(source="title_lookup", field="title", quote=match.title,
                                   related_listing_id=match.listing_id) for match in titles.matches],
            ))
        human = result.requires_human_review or any(
            issue.suggested_action == "human_review" for issue in issues
        )
        return ModerationResponse(
            task_id=request.task_id, listing_id=request.listing_id,
            listing_version=request.listing_version, issues=issues,
            requires_human_review=human,
            review_reason=(result.review_reason or "Cần staff kiểm tra bằng chứng.") if human else None,
            model=self.analyzer.model_name, title_lookup=titles,
        )
