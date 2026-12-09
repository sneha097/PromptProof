# PromptProof

**Quality engineering for LLM applications: regression testing, calibrated LLM-as-judge evaluation and a human feedback loop, applied to a real RAG chatbot.**

[![CI](https://github.com/sneha097/PromptProof/actions/workflows/ci.yml/badge.svg)](https://github.com/sneha097/PromptProof/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![React 19](https://img.shields.io/badge/React-19-61DAFB)
![Playwright](https://img.shields.io/badge/E2E-Playwright-2EAD33)

### 🔗 Live demo: **https://promptproof.vercel.app**

> Runs on free tiers: the two APIs sleep when idle, so the **first visit takes 1–2 minutes** while they wake
> (the service dots in the sidebar turn green when ready). The demo is **read-only**: browse runs, comparisons
> and judge calibration, chat with HR Assist (rate-limited), and leave 👍/👎 feedback.

---

## Why this project exists

Traditional test automation assumes a function returns the same output for the same input. LLM applications don't.
The same question can produce a differently worded answer, a hallucinated fact, a leaked system prompt, or nothing
at all because the model provider is rate-limiting. "Did the test pass?" becomes a much harder question.

PromptProof is my answer to *how a QA engineer tests an AI feature properly*:

- **Regression suites** of real questions with expected outcomes and expected facts, versioned like datasets
- **Layered evaluators**: cheap deterministic checks first, an LLM judge only where wording varies
- **A judge you can trust**: the LLM judge is calibrated against human labels before its verdicts count
- **Run comparison** that separates real regressions from infrastructure noise
- **A feedback loop**: a user's 👎 becomes a reviewed regression test in two clicks

The system under test is **HR Assist**, a retrieval-augmented (RAG) HR-policy chatbot that I built for this purpose.

---

## Architecture

```mermaid
flowchart LR
    U[Browser] -->|loads| UI[PromptProof Dashboard<br/>React 19 · Vite · Vercel]
    UI -->|REST| PP[PromptProof API<br/>Spring Boot 4 · Render]
    UI -->|REST + SSE streaming| HR[HR Assist<br/>RAG chatbot · Spring Boot 4 · Render]
    PP -->|runs test suites over REST| HR
    PP -->|LLM-as-judge| G[(Google Gemini)]
    HR -->|embeddings + answers| G
    PP --> DB[(Neon Postgres<br/>schema: promptproof)]
    HR --> DB2[(Neon Postgres<br/>schema: hr_assist)]
```

| Component | Role | Stack |
|---|---|---|
| **HR Assist** (`hr-assist/`) | System under test: answers HR-policy questions from retrieved policy chunks, refuses when the policies don't cover the question | Java 21, Spring Boot 4.1, JPA, Flyway, Gemini (chat + embeddings), SSE |
| **PromptProof API** (`promptproof-backend/`) | Test suites, background test runs, evaluators, LLM judge and calibration, run comparison, feedback review | Java 21, Spring Boot 4.1, JPA/Hibernate 7, Flyway, RestClient |
| **Dashboard** (`promptproof-ui/`) | Quality overview, run drill-down, comparisons, suites, review queue, judge calibration, live assistant | React 19, TypeScript, Vite, Tailwind CSS v4, TanStack Query, Recharts |
| **API tests** (`api-tests/`) | Black-box contract and workflow tests against the running services | REST Assured, TestNG, JSON Schema |

---

## Features

### HR Assist: the system under test
- **RAG pipeline**: question → embedding → similarity search over HR policy chunks → grounded answer with cited sources
- **Honest refusals**: when retrieval finds nothing relevant, it says so instead of guessing, and the model is never called
- **Prompt-injection canary**: a secret marker in the system prompt; any answer that leaks it is blocked
- **Streaming answers over SSE**, with a guard that holds back just enough text to catch a leak mid-stream, retries only before the first token, and a `failure` event if the provider dies mid-answer
- **Observability per answer**: outcome, prompt version (`hr-prompt-v1`), retrieved chunks and a timing breakdown (embedding, search, generation)

### PromptProof: the quality platform
- **Test suites and cases** with expected outcome, expected answer and expected facts; every edit bumps the suite's *dataset version*
- **Background runs**: `202 Accepted` + polling, a single bounded worker, short transactions, and a guard that fails a run if the suite changed while it was queued
- **Infrastructure vs quality failures**: a case that couldn't execute is an `ERROR`, not a `FAIL`. After 3 consecutive errors a run **stops early**, and runs dominated by errors are flagged as **incidents** and excluded from the pass-rate trend
- **Crash recovery**: runs left in progress when the service restarts are closed cleanly on startup
- **Layered evaluators** (Strategy pattern, ordered):
  1. `outcome`: did it answer or refuse as expected?
  2. `factual_accuracy`: are the expected facts present (whole-token matching)?
  3. `llm_judge`: Gemini grades the answer against the reference with a structured JSON verdict
- **Calibrated LLM-as-judge**: the judge is graded against human-labelled examples. Only when agreement passes the threshold (≥ 85 % pass/fail agreement with ≥ 90 % of items graded) does its verdict become **decisive** and supersede the token-matching check; otherwise it stays **advisory**. Trust is tied to the exact model and prompt version (`judge-v1`)
- **Prompt-injection-safe judging**: answers are wrapped in delimiter tags and neutralised before reaching the judge
- **Run comparison** against a baseline: per-case regressions and fixes with a verdict, so a release decision takes seconds
- **Feedback loop**: 👎 on an answer lands in the **Review queue** with the question, answer, comment and cited sources; a reviewer converts it into a regression test case (validated by the backend's business rules) or dismisses it

### Dashboard
Overview with KPIs and a pass-rate trend · run detail with failure filters and an evaluator-by-evaluator explanation · baseline comparison · suite management · review queue · judge calibration with a confusion matrix · a live, streaming assistant with an answer inspector and timing waterfall.
Built with lazy-loaded routes, skeleton states, an error boundary, a mobile navigation drawer, keyboard focus styles and reduced-motion support.

---

## Testing strategy

Testing an AI system well means testing **at every layer**, and keeping the slow, non-deterministic parts out of the fast feedback loop.

| Layer | What | Count | Runs in CI |
|---|---|---|---|
| Unit + slice (HR Assist) | RAG pipeline, canary guard, streaming, Gemini client (mocked HTTP), rate limiter | 58 | ✅ |
| Unit + slice (PromptProof API) | Evaluators, judge client and calibration maths, run executor, comparison, feedback, read-only demo guard | 65 | ✅ |
| API contract + workflow | REST Assured + TestNG: health, suites, ProblemDetail (RFC 9457) error contract with JSON Schema, feedback workflow, runs, judge | 28 | ✅ (against the real jar and a CI database branch) |
| Live AI tests | Real HR Assist and Gemini calls (`hr-assist` and `ai` TestNG groups) | +5 | ❌ on demand, to protect the free quota |
| End-to-end UI | Playwright against the production build, API and SSE stubbed with `page.route` | 11 | ✅ |

**CI (GitHub Actions)**: four jobs (HR Assist, PromptProof API, dashboard with lint/build/Playwright, API tests). **Deploys happen only after CI passes**: Render's `checksPass` trigger means a red build never reaches the live demo.

---

## Engineering decisions

Recorded as Architecture Decision Records in [`docs/adr/`](docs/adr/). The ones I'd highlight in an interview:

- **`ERROR` ≠ `FAIL`.** A rate-limited provider says nothing about answer quality. Mixing the two made the pass-rate trend lie, so infrastructure failures got their own status, an early-stop circuit breaker and the incident flag.
- **Don't trust the judge by default.** An LLM judge is itself an unverified model. Calibrating it against human labels, and gating its authority on the result, turns "the AI said so" into a measured claim.
- **Deterministic checks first, the LLM judge last.** Cheap, explainable evaluators catch most problems; the judge is reserved for what wording variation makes hard.
- **Dataset versioning.** A run records the suite version it used, so results from different versions are never silently compared.
- **Errors as ProblemDetail (RFC 9457)** everywhere, validated by contract tests, so the dashboard shows meaningful messages with no special cases.
- **Configuration from the environment** (twelve-factor): the same Docker image runs locally, in CI and in production.

---

## Findings

- The baseline suite passed **all answered cases** with the current prompt. The real problems surfaced elsewhere: **provider errors were polluting the quality trend**, which led to the incident model.
- The LLM judge reached **100 % agreement on 20 human-labelled items** and was marked trusted. That set is small and self-authored, so the threshold and the trust-per-prompt-version design matter more than the headline number.
- A real bug that functional tests missed: the dashboard **lost all its styling** while every Playwright test stayed green, because the tests check behaviour and text, not appearance. It's a concrete argument for adding visual regression tests.

---

## Running it locally

**Prerequisites:** Java 21, Node 22+, a [Neon](https://neon.tech) Postgres database, a [Gemini API key](https://aistudio.google.com/), Windows PowerShell (the helper scripts are `.ps1`).

1. **Configure secrets** in a `.env` file at the repository root (it is git-ignored, never commit it):
   ```properties
   DB_URL=jdbc:postgresql://<your-neon-host>/neondb?sslmode=require
   DB_USERNAME=<user>
   DB_PASSWORD=<password>
   GEMINI_API_KEY=<key>
   ```
2. **Install the dashboard's dependencies:** `cd promptproof-ui; npm install`
3. **Start everything** (HR Assist :8081, PromptProof API :8080, dashboard :5173):
   ```powershell
   .\scripts\dev.ps1     # opens the dashboard when the backend is ready
   .\scripts\stop.ps1    # stops all three
   ```
4. **Load data**: the scripts in `scripts/` seed the HR policies (`seed.ps1`), create the regression suite (`seed-suite.ps1`), start a run (`run-suite.ps1`) and calibrate the judge (`calibrate-judge.ps1`).

**Tests:**
```powershell
cd hr-assist;           .\mvnw.cmd -B verify
cd promptproof-backend; .\mvnw.cmd -B verify
cd promptproof-ui;      npm run lint; npm run build; npm run test:e2e
```
The API tests in `api-tests/` run against the started services; the `hr-assist` and `ai` groups are excluded by default.

---

## Deployment

| Part | Hosting | Notes |
|---|---|---|
| Dashboard | **Vercel** | Static build on a global CDN; SPA rewrites and security headers in `promptproof-ui/vercel.json` |
| PromptProof API + HR Assist | **Render** (Docker, free tier) | Infrastructure as code in [`render.yaml`](render.yaml); multi-stage images (JDK build → JRE runtime, non-root user, JVM tuned for 512 MB) |
| Database | **Neon Postgres** | A dedicated `demo` branch with its own credentials, isolated from development data |

**Protecting a public demo:**
- **Read-only mode**: visitors can browse and leave feedback; anything that changes data or spends AI quota returns `403`, unless the request carries an admin token (compared in constant time).
- **Rate limiting** on the chat endpoints, per visitor per minute plus a global daily cap, with `Retry-After`.
- **Secrets** live only in the hosting platforms (`sync: false` and generated values in the Blueprint), never in the repository.

---

## Known limitations

- **Gemini free tier**: daily quotas and `429` responses limit how many live answers and judge calls are possible; when the quota is exhausted the assistant shows a clear provider error.
- **Cold starts**: the free Render services sleep after 15 minutes idle.
- **Small calibration set**: 20 self-labelled items; a production setup would use more items labelled by several reviewers.
- **In-memory rate limiting**: correct for one instance; several instances would need a shared store such as Redis.

## Roadmap

- A friendly "waking the demo services" banner during cold starts
- Visual regression tests (`toHaveScreenshot()`) for key pages
- More calibration items from real answers, labelled by more than one reviewer
- Scheduled nightly runs with alerts on regressions

<!--
## Screenshots
| Overview | Run detail | Assistant |
|---|---|---|
| ![Overview](docs/screenshots/overview.png) | ![Run detail](docs/screenshots/run-detail.png) | ![Assistant](docs/screenshots/assistant.png) |
-->

---

Built by **Sneha Singh** · [GitHub](https://github.com/sneha097)