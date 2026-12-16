"""Deterministic baseline checks; catalog/upload validation belongs to backend."""

from src.moderation.schemas import Evidence, ListingSnapshot, ModerationIssue


def normalize_title(title: str) -> str:
    return " ".join(title.split()).casefold()


def check_rules(listing: ListingSnapshot) -> list[ModerationIssue]:
    issues = []

    def add(code, field, message):
        issues.append(ModerationIssue(
            code=code, severity="medium", message=message,
            evidence=[Evidence(source="rule", field=field)],
            suggested_action="request_changes",
        ))

    if not 10 <= len(listing.title.strip()) <= 150:
        add("TITLE_LENGTH_INVALID", "title", "Tiêu đề cần có 10–150 ký tự sau trim.")
    if not 50 <= len(listing.description.strip()) <= 10000:
        add("DESCRIPTION_LENGTH_INVALID", "description", "Mô tả cần có 50–10.000 ký tự sau trim.")
    if listing.image_count < 1:
        add("INSUFFICIENT_IMAGES", "image_count", "Cần ít nhất một ảnh tải lên thành công.")
    if not listing.address.strip():
        add("MISSING_REQUIRED_FIELD", "address", "Cần địa chỉ bất động sản.")
    if not listing.property_type.strip():
        add("MISSING_REQUIRED_FIELD", "property_type", "Cần loại bất động sản.")
    if listing.area_m2 <= 0:
        add("INVALID_AREA", "area_m2", "Diện tích phải lớn hơn 0.")
    if listing.price_mode == "fixed" and (
        listing.price is None or listing.price <= 0 or listing.price_basis is None
    ):
        add("INVALID_PRICE", "price", "Giá cụ thể cần số tiền dương và cơ sở tính giá.")
    return issues
