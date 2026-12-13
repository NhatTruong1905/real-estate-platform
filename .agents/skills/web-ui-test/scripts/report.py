"""Create UI QA run ledgers and reports. Does not access the application."""
import argparse
import json
import re
import uuid
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
REPORTS = ROOT / "docs/ui-test-reports"
LOCAL = ROOT / ".agents/private/web-ui-test/accounts.json"
VN = timezone(timedelta(hours=7))


def now():
    return datetime.now(VN)


def clean(value):
    secrets = []
    if LOCAL.exists():
        accounts = json.loads(LOCAL.read_text(encoding="utf-8-sig"))
        secrets = [a["password"] for a in accounts.get("accounts", {}).values() if a.get("password")]

    def walk(item):
        if isinstance(item, dict):
            return {k: "[REDACTED]" if re.search(r"password|token|cookie|authorization|secret", k, re.I) else walk(v) for k, v in item.items()}
        if isinstance(item, list):
            return [walk(v) for v in item]
        if isinstance(item, str):
            for secret in secrets:
                item = item.replace(secret, "[REDACTED]")
            return re.sub(r"Bearer\s+[^\s\"']+", "Bearer [REDACTED]", item, flags=re.I)
        return item
    return walk(value)


def disposition(data):
    cases, fixtures = data.get("cases", []), data.get("test_data", [])
    if any(f.get("cleanup_status") not in {"CLEANED", "NOT_CREATED"} for f in fixtures):
        return "CLEANUP_REQUIRED"
    if data.get("bugs") or any(c.get("status") == "FAIL" for c in cases):
        return "FAIL"
    if not cases or any(c.get("status") == "BLOCKED" for c in cases):
        return "BLOCKED"
    if any(c.get("status") != "PASS" for c in cases):
        return "INCOMPLETE"
    if any(not c.get("steps") or not c.get("expected") or not c.get("actual") for c in cases):
        return "INCOMPLETE"
    return "PASS"


def init_run(feature, base_url):
    stamp = now()
    slug = re.sub(r"[^\w-]+", "-", feature.lower(), flags=re.U).strip("-")[:65] or "ui"
    run_id = stamp.strftime("%H%M%S") + "_" + slug + "_" + uuid.uuid4().hex[:8]
    folder = REPORTS / stamp.strftime("%Y-%m-%d") / run_id
    (folder / "assets").mkdir(parents=True, exist_ok=False)
    data = {"run_id": run_id, "feature": feature, "base_url": base_url, "started_at": stamp.isoformat(),
            "status": "RUNNING", "scope": [], "accounts": [], "cases": [], "bugs": [], "test_data": [], "limitations": [], "notes": []}
    (folder / "run.json").write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(folder)


def as_text(value):
    if isinstance(value, str):
        return value
    return json.dumps(value, indent=2, ensure_ascii=False)


def finish_run(folder):
    folder = Path(folder).resolve()
    if not folder.is_relative_to(REPORTS.resolve()):
        raise ValueError("Run must be inside docs/ui-test-reports")
    ledger = folder / "run.json"
    data = clean(json.loads(ledger.read_text(encoding="utf-8-sig")))
    if data.get("finished_at"):
        raise ValueError("Run already finalized; create a new run for retest")
    stamp = now()
    data["status"] = disposition(data)
    data["finished_at"] = stamp.isoformat()
    log_type = "log_success" if data["status"] == "PASS" else "log_error"
    filename = f"{log_type}_{stamp:%Y-%m-%d_%H%M%S}.md"
    lines = [f"# {log_type}: {data.get('feature', 'UI QA')}", "",
             f"- Kết quả: **{data['status']}**", f"- Run: `{data['run_id']}`",
             f"- Bắt đầu: {data.get('started_at')}", f"- Kết thúc: {data['finished_at']} (giờ Việt Nam)",
             f"- URL: {data.get('base_url')}", f"- Tài khoản/vai trò: {as_text(data.get('accounts', []))}", "",
             "## Phạm vi", "", as_text(data.get("scope", [])), "", "## Ca đã kiểm tra", ""]
    for case in data.get("cases", []):
        lines += [f"### {case.get('id', '?')}: {case.get('title', '')} — {case.get('status', 'NOT_RUN')}", ""]
        for key, label in [("steps", "Thao tác"), ("expected", "Mong đợi"), ("actual", "Thực tế"), ("evidence", "Bằng chứng")]:
            lines += [f"**{label}**: {as_text(case.get(key, 'Chưa ghi nhận'))}", ""]
    lines += ["## Lỗi và cách tái hiện", ""]
    for bug in data.get("bugs", []):
        lines += [f"### {bug.get('id', '?')}: {bug.get('title', '')}", ""]
        for key in ["severity", "url", "preconditions", "steps", "expected", "actual", "attempts", "reproduced", "impact", "evidence", "hypothesis"]:
            lines += [f"- **{key}**: {as_text(bug.get(key, 'Chưa ghi nhận'))}"]
        lines += [""]
    if not data.get("bugs"):
        lines += ["Không ghi nhận bug được xác minh trong phạm vi đã thực hiện; xem các ca bị chặn và giới hạn bên dưới.", ""]
    lines += ["## Dữ liệu test và dọn dẹp", "", as_text(data.get("test_data", [])), "",
              "## Phần chưa test / giới hạn", "", as_text(data.get("limitations", [])), "",
              "## Ghi chú", "", as_text(data.get("notes", [])), ""]
    # Save the scrubbed ledger too; do not only sanitize the final Markdown.
    ledger.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    report = folder / filename
    report.write_text("\n".join(lines), encoding="utf-8")
    print(report)


def self_check():
    case = {"status": "PASS", "steps": ["click"], "expected": "visible", "actual": "visible"}
    assert disposition({}) == "BLOCKED"
    assert disposition({"cases": [case]}) == "PASS"
    assert disposition({"cases": [case], "test_data": [{"cleanup_status": "CREATED"}]}) == "CLEANUP_REQUIRED"
    assert disposition({"cases": [case], "bugs": [{"title": "bug"}]}) == "FAIL"
    assert disposition({"cases": [{"status": "NOT_RUN"}]}) == "INCOMPLETE"
    assert disposition({"cases": [{"status": "PASS"}]}) == "INCOMPLETE"
    print("Report helper checks passed; no application test was run and no report was created.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    start = commands.add_parser("init")
    start.add_argument("--feature", required=True)
    start.add_argument("--base-url", default="http://localhost:5173")
    finish = commands.add_parser("finish")
    finish.add_argument("--run", required=True)
    commands.add_parser("self-check")
    args = parser.parse_args()
    if args.command == "init": init_run(args.feature, args.base_url)
    elif args.command == "finish": finish_run(args.run)
    else: self_check()
