-- V2: evaluation runs, per-case results, and the individual evaluator checks behind each verdict.

CREATE TABLE eval_runs (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    suite_id        UUID         NOT NULL REFERENCES test_suites (id) ON DELETE CASCADE,
    suite_name      VARCHAR(120) NOT NULL,
    dataset_version INTEGER      NOT NULL,
    label           VARCHAR(120),
    target_url      VARCHAR(300) NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    total_cases     INTEGER      NOT NULL,
    completed_cases INTEGER      NOT NULL DEFAULT 0,
    passed_cases    INTEGER      NOT NULL DEFAULT 0,
    failed_cases    INTEGER      NOT NULL DEFAULT 0,
    error_cases     INTEGER      NOT NULL DEFAULT 0,
    error_message   TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    started_at      TIMESTAMPTZ,
    finished_at     TIMESTAMPTZ,

    CONSTRAINT chk_eval_runs_status CHECK (status IN ('QUEUED', 'RUNNING', 'COMPLETED', 'FAILED'))
);

CREATE INDEX idx_eval_runs_suite_created ON eval_runs (suite_id, created_at DESC);

CREATE TABLE eval_results (
    id                   UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    run_id               UUID        NOT NULL REFERENCES eval_runs (id) ON DELETE CASCADE,
    test_case_id         UUID        REFERENCES test_cases (id) ON DELETE SET NULL,
    case_key             VARCHAR(20) NOT NULL,
    category             VARCHAR(30) NOT NULL,
    question             TEXT        NOT NULL,
    expected_outcome     VARCHAR(30) NOT NULL,
    expected_facts       TEXT        NOT NULL,
    status               VARCHAR(20) NOT NULL,
    score                DOUBLE PRECISION,
    actual_outcome       VARCHAR(30),
    answer               TEXT,
    model                VARCHAR(100),
    retrieved_chunks     INTEGER,
    latency_ms           BIGINT,
    assistant_latency_ms BIGINT,
    error_message        TEXT,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT uq_eval_results_run_case UNIQUE (run_id, case_key),
    CONSTRAINT chk_eval_results_status CHECK (status IN ('PASSED', 'FAILED', 'ERROR'))
);

CREATE TABLE eval_checks (
    result_id UUID             NOT NULL REFERENCES eval_results (id) ON DELETE CASCADE,
    position  INTEGER          NOT NULL,
    evaluator VARCHAR(50)      NOT NULL,
    passed    BOOLEAN          NOT NULL,
    score     DOUBLE PRECISION NOT NULL,
    reason    TEXT             NOT NULL,
    PRIMARY KEY (result_id, position)
);