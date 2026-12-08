# ADR 0005: Test strategy: deterministic tests gate merges; AI-dependent tests run on demand

**Status:** accepted

## Decision
| Layer | Approach |
|---|---|
| Unit and slice | Mocks at the edges (DB, HTTP); real logic in between |
| API (black box) | REST Assured + TestNG against a real running backend in CI; JSON Schema contracts; TestNG groups |
| End to end (UI) | Playwright against the production build, every API call stubbed (including SSE); unmocked calls fail loudly |
| AI quality | PromptProof runs against HR Assist, on demand |

Tests that depend on an external AI quota (`ai` group) are excluded from CI: they can fail for reasons
unrelated to the code. When they fail, they report the external cause.

## Consequences
CI is fast and deterministic. The two sides of each API contract are tested independently:
the backend produces it (API tests), the UI consumes it (Playwright stubs).