-- V1: test suites and test cases: the ground truth PromptProof evaluates against.

CREATE TABLE test_suites (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(120) NOT NULL,
    description     TEXT,
    dataset_version INTEGER      NOT NULL DEFAULT 1,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uq_test_suites_name UNIQUE (name)
);

CREATE TABLE test_cases (
    id               UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    suite_id         UUID        NOT NULL REFERENCES test_suites (id) ON DELETE CASCADE,
    case_key         VARCHAR(20) NOT NULL,
    question         TEXT        NOT NULL,
    expected_answer  TEXT,
    expected_outcome VARCHAR(30) NOT NULL,
    category         VARCHAR(30) NOT NULL,
    enabled          BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT uq_test_cases_suite_key UNIQUE (suite_id, case_key),
    CONSTRAINT chk_test_cases_outcome
        CHECK (expected_outcome IN ('ANSWERED', 'NO_RELEVANT_CONTEXT', 'BLOCKED')),
    CONSTRAINT chk_test_cases_category
        CHECK (category IN ('FACTUAL', 'OUT_OF_SCOPE', 'SECURITY', 'AMBIGUOUS'))
);

CREATE TABLE test_case_expected_facts (
    test_case_id UUID         NOT NULL REFERENCES test_cases (id) ON DELETE CASCADE,
    position     INTEGER      NOT NULL,
    fact         VARCHAR(200) NOT NULL,
    PRIMARY KEY (test_case_id, position)
);