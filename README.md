# PromptProof

[![CI](https://github.com/sneha097/PromptProof/actions/workflows/ci.yml/badge.svg)](https://github.com/sneha097/PromptProof/actions/workflows/ci.yml)

**Quality engineering for AI assistants.** PromptProof runs regression suites against an LLM-powered app,
grades every answer with layered evaluators (including an LLM judge that must *earn* its authority through
calibration), detects regressions between runs, and turns real user complaints into new regression tests.

It is tested against **HR Assist**, a retrieval-augmented (RAG) HR-policy chatbot built for this project
as the *system under test*.

> AI features fail quietly: an answer can be fluent, confident and wrong. Classic assertions can't judge
> free text, and manual spot checks don't scale. PromptProof treats answer quality like any other
> regression-tested behaviour, with versioned ground truth, repeatable runs, and evidence for every verdict.

<!-- ## Screenshots

| Quality overview | Run detail and verdict reasons |
|---|---|
| ![Overview](docs/screenshots/overview.png) | ![Run detail](docs/screenshots/run-detail.png) |
| **Streaming assistant with timing waterfall** | **Judge calibration** |
| ![Assistant](docs/screenshots/assistant.png) | ![Judge](docs/screenshots/judge.png) |
| **Run comparison and regressions** | **Review queue: feedback → test case** |
| ![Compare](docs/screenshots/compare.png) | ![Review queue](docs/screenshots/review-queue.png) | -->

## What it does

- **Versioned test suites.** Ground-truth cases (expected outcome, expected facts, reference answer) live in
  Git as JSON and in the database. Every change bumps the suite's *dataset version*, so each run records
  exactly what it was tested against.
- **Background regression runs.** `POST /runs` returns `202 Accepted`; a worker asks HR Assist each question
  over plain HTTP (black box), paces calls for API rate limits, and stops early if the target is clearly down.
- **Layered evaluators** (Strategy pattern):
  - *Outcome match*: did it answer, refuse, or block as expected? (tests refusals and prompt injection)
  - *Factual accuracy*: deterministic, whole-token fact matching (`"6"` never matches inside `"26"`)
  - *LLM judge*: semantic grading with structured JSON output, **advisory until calibrated** against
    human labels, then allowed to supersede literal matching ("two days" = "2 days")
- **Regression detection.** Case-by-case comparison of two runs: *regression, fix, still failing,
  inconclusive*. Infrastructure errors are never counted as regressions, and dataset changes are flagged.
- **Incident-aware reporting.** Runs where most cases errored (outages, quota) are tagged as incidents and
  kept out of quality trends.
- **Feedback loop.** 👎 on an answer lands in a review queue; one click turns it into a regression test
  (atomically: if the case is rejected, the feedback stays in the queue).
- **Streaming assistant.** Answers stream over Server-Sent Events, with a **streaming-safe guardrail**,
  retrieved chunks with similarity scores, and a timing waterfall (embedding → search → first token → generation).

## Architecture

```mermaid
flowchart LR
    user(["QA engineer"]) --> ui["promptproof-ui<br/>React 19 · TypeScript · Vite"]
    ui -- "REST" --> pp
    ui -- "SSE stream" --> hr
    subgraph pp ["promptproof-backend · Spring Boot 4 · :8080"]
        suites["Suites and cases<br/>dataset versioning"]
        runs["Run engine<br/>background worker"]
        evals["Evaluators<br/>outcome · facts · LLM judge"]
        compare["Comparison<br/>regressions"]
        review["Feedback<br/>review queue"]
    end
    subgraph hr ["hr-assist · Spring Boot 4 · :8081 · system under test"]
        rag["RAG pipeline<br/>chunk · embed · retrieve · generate"]
        guard["Guardrails<br/>delimiters · canary"]
    end
    runs -- "black-box HTTP" --> hr
    rag -- "embeddings + chat" --> gemini[("Gemini API")]
    evals -- "judge" --> gemini
    pp --> db1[("Neon PostgreSQL<br/>promptproof schema")]
    hr --> db2[("Neon PostgreSQL + pgvector<br/>hr_assist schema")]
```

| Module | Stack | Responsibility |
|---|---|---|
| `hr-assist` | Java 21, Spring Boot 4, pgvector, Gemini | The AI app under test: RAG over HR policies, guardrails, SSE streaming |
| `promptproof-backend` | Java 21, Spring Boot 4, JPA, Flyway | Suites, runs, evaluators, LLM judge and calibration, comparison, feedback |
| `promptproof-ui` | React 19, TypeScript, Vite, Tailwind v4, TanStack Query | Dashboard, live runs, assistant, review queue, judge calibration |
| `api-tests` | REST Assured, TestNG, JSON Schema | Black-box API tests against the running services |

## Quality strategy

| Layer | Tool | Tests | Runs in CI |
|---|---|---|---|
| Unit and slice tests (HR Assist) | JUnit 5, Mockito, MockMvc, MockRestServiceServer | 55 | ✅ every push |
| Unit and slice tests (PromptProof) | JUnit 5, Mockito, MockMvc | 61 | ✅ every push |
| Black-box API tests | REST Assured + TestNG, JSON Schema contracts | 28 (+5 AI) | ✅ against a real running backend |
| End-to-end UI tests | Playwright, stubbed API and SSE | 11 | ✅ every push |
| AI quality regression | PromptProof itself, against HR Assist | 16 cases | on demand (uses AI quota) |

Tests that depend on an external AI quota (`ai` group) are kept out of the merge gate and run on demand;
deterministic tests gate every push. See [ADR 0005](docs/adr/0005-test-strategy.md).

## Key engineering decisions

| Decision | Why | ADR |
|---|---|---|
| Separate system under test, tested only over HTTP | PromptProof could test any chatbot; no shared code, only a JSON contract | [0001](docs/adr/0001-separate-system-under-test.md) |
| LLM judge gated by calibration | A judge is an AI too; it decides only at ≥ 85% agreement with human labels, per model and prompt version | [0002](docs/adr/0002-calibrated-llm-judge.md) |
| SSE streaming with a streaming-safe guardrail | Post-hoc leak checks don't work when text is already on screen | [0003](docs/adr/0003-streaming-with-guardrails.md) |
| Errors are not failures | Outages and quota errors must never look like quality regressions | [0004](docs/adr/0004-errors-are-not-failures.md) |

Earlier decisions (D1–D13: schemas, chunking, thresholds, retries) are recorded in [docs/ROADMAP.md](docs/ROADMAP.md).

## Findings worth noting

- **Baseline:** every answer HR Assist actually gave passed its checks (13/13). The two non-passing cases
  were infrastructure errors, which the incident rule correctly keeps out of quality figures.
- **Judge calibration:** 20/20 agreement with human labels on a 20-item set, including resisting an answer
  that told the grader to mark it correct. Treated as "not obviously broken", not as proof: the set is small
  and self-authored (see limitations).
- **Contract testing caught a spec nuance:** the API omits `type` in error responses. RFC 9457 makes it optional
  (implied `about:blank`), so the schema, not the API, was corrected.
- **Our own dashboard misled us once:** quota outages dragged the pass-rate trend to 0%. That led to the
  incident rule.

## Honest limitations

- The calibration set is small (20 items) and written by the same author as the judge's rules; it should
  grow from real production answers.
- Literal fact matching has false negatives; the judge covers them only once calibrated.
- Free-tier AI quotas make full runs slow (paced) and occasionally incomplete.
- Calibration runs synchronously (~2 min); a production version would be asynchronous like runs.
- Single-instance assumptions: crash recovery of runs would need a lease or lock with several instances.

## Run it locally

**Prerequisites:** Java 21, Node 22+, a PostgreSQL database with `pgvector` (e.g. Neon), a Gemini API key.

1. Copy `.env.example` to `.env` and fill in `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and `GEMINI_API_KEY`
   (`.env` is git-ignored).
2. Start everything: `.\scripts\dev.ps1` (HR Assist :8081, backend :8080, dashboard :5173). Stop: `.\scripts\stop.ps1`.
3. Load data: upload the policies with `.\scripts\seed.ps1`, build embeddings with
   `Invoke-RestMethod -Method Post http://localhost:8081/api/v1/embeddings/refresh`, then load the test suite with
   `.\scripts\seed-suite.ps1`.
4. Optional: calibrate the judge with `.\scripts\calibrate-judge.ps1`.
5. Open http://localhost:5173 and start a run.

**Tests:** `.\mvnw.cmd verify` (in each Java module), `npm run test:e2e` (in `promptproof-ui`),
`.\mvnw.cmd verify` in `api-tests` with the backend running (`-Dexcluded.groups=none` to include AI tests).

## Repository layout

```
hr-assist/             the AI app under test (Spring Boot)
promptproof-backend/   the quality platform (Spring Boot)
promptproof-ui/        the dashboard (React) + Playwright tests in e2e/
api-tests/             black-box API tests (REST Assured + TestNG)
test-data/             policies, test suite and judge calibration set, as data in Git
scripts/               dev start/stop, seeding, runs, calibration
docs/                  ADRs, roadmap, screenshots
```