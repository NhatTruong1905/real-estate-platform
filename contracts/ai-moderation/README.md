# AI moderation — draft internal contract

Snapshot schemas exported from `real-estate-ai/src/moderation/schemas.py`:

- `request.schema.json`: Spring Boot worker → FastAPI.
- `response.schema.json`: validated analysis → Spring Boot decision policy.

These contracts do not change public Web/Mobile APIs. Listing IDs, versions and task
IDs belong to backend tasks, not to model-generated output. A successful analysis
response does not grant publication rights; Spring Boot must recheck current version,
staff decisions and policy before committing a state change and mail outbox events.

Backend title lookup must derive listing ownership from the DB and only return exact
normalized-title matches belonging to the same owner, excluding the current listing.
The adapter contract and proposed endpoint are documented in
[moderation README](../../real-estate-ai/src/moderation/README.md).

Regenerate both JSON schemas when changing Pydantic models; do not edit exported
schemas independently. This is preparation for integration, not a deployed backend API.
