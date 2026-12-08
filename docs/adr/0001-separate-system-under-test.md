# ADR 0001: The AI app is a separate system under test, tested only over HTTP

**Status:** accepted

## Context
PromptProof must judge an AI assistant's quality. It could call the assistant's Java classes directly,
or treat it as a black box.

## Decision
HR Assist is a separate service. PromptProof knows only its URL and JSON contract, and declares its own
minimal view of the response (tolerant reader: unknown fields are ignored). No code is shared.

## Consequences
- PromptProof could test any chatbot, in any language, without changes to its core.
- HR Assist evolved (e.g. it gained `promptVersion`) without breaking PromptProof.
- Some duplication (e.g. the outcome enum) is accepted on purpose: services share a contract, not code.