# PromptProof — Roadmap & Engineering Decisions

## Decisions
| # | Decision | Reason |
|---|---|---|
| D1 | Credentials load from root `.env` via `spring.config.import`; never committed | Survives terminal restarts; keeps secrets out of Git |
| D2 | Schema changes via **Flyway** (`spring-boot-starter-flyway`), `ddl-auto=validate` | Versioned, repeatable migrations; Hibernate never alters tables |
| D3 | `document_chunks` created **without** an embedding column; added in a later migration once the embedding model is chosen | Vector dimension depends on the embedding model |
| D4 | Document status tracked on `documents.status`; no `ingestion_jobs` table until processing becomes async | Avoid premature complexity |
| D5 | Upload supports `.md` / `.txt` first; PDF later | Fictional policies are authored by us; PDF adds effort without evaluation value |
| D6 | Tests are written with each feature (`@WebMvcTest` slices, unit tests, context test) | Catch regressions early; avoid a testing backlog |
| D7 | Build a **vertical slice** before full breadth | Working end-to-end loop early; reduces delivery risk |
| D8 | Spring Boot **4.1.x** (not 3.5.x) | 3.5 OSS support ended June 2026; Boot 4 is the base for Spring AI 2.0 |
| D9 | Errors use **RFC 9457 Problem Details** (`application/problem+json`) | Standard, consistent error format across all endpoints |

## Build order
1. ✅ HR Assist — chat API (mock), validation, error handling, tests
2. ✅ HR Assist — Flyway V1 schema, document upload & chunking (6 policies ingested)
3. 🔄 HR Assist — choose embedding/LLM provider → migration adds `embedding vector(N)` → RAG
4. **Vertical slice:** PromptProof backend with 1 suite → 1 test case → run against HR Assist → 1 deterministic factual-accuracy evaluator → persisted result
5. Remaining four evaluators + weighted scoring
6. Baselines and regression comparison
7. REST Assured + TestNG framework
8. React dashboard
9. GitHub Actions (Neon CI branch), docs, demo polish

## Future experiments
- Chunking: sentence-aligned overlap and section-heading prefixes vs current word-aligned overlap. Measure retrieval/answer quality with PromptProof before changing.