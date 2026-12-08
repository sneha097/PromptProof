# ADR 0003: Stream answers over SSE, with a streaming-safe guardrail

**Status:** accepted

## Context
Users wait 2–5 s for a full answer. Streaming improves perceived speed, but the existing guardrail
(a canary string detecting system-prompt leaks) checked the *finished* answer, too late once text is on screen.

## Decision
- A new `POST /api/v1/chat/stream` emits Server-Sent Events: `meta`, `token`, `done`, `failure`.
  The non-streaming endpoint is unchanged (it is the stable interface for automated runs).
- A `CanaryGuard` holds back the last (canary length − 1) characters, so a canary is detected before any part
  of it is sent, even if split across chunks.
- Retries happen only before the first token; mid-stream errors become a `failure` event, since the HTTP
  status is already 200.

## Consequences
- Text before a leaked canary can reach the screen; placing the canary early in the instructions keeps that
  window small. A strict alternative is to buffer until a safety check passes.