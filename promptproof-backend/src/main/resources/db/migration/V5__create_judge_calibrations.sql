-- V5: calibration of the LLM judge against human labels.
-- A calibration is tied to the judge's model and prompt version: changing either requires a new one.

CREATE TABLE judge_calibrations (
    id                  UUID             PRIMARY KEY DEFAULT gen_random_uuid(),
    judge_model         VARCHAR(100)     NOT NULL,
    prompt_version      VARCHAR(30)      NOT NULL,
    total_items         INTEGER          NOT NULL,
    graded_items        INTEGER          NOT NULL,
    exact_agreement     DOUBLE PRECISION,
    pass_fail_agreement DOUBLE PRECISION,
    false_passes        INTEGER          NOT NULL,
    false_fails         INTEGER          NOT NULL,
    min_agreement       DOUBLE PRECISION NOT NULL,
    trusted             BOOLEAN          NOT NULL,
    created_at          TIMESTAMPTZ      NOT NULL DEFAULT now()
);

CREATE INDEX idx_judge_calibrations_judge ON judge_calibrations (judge_model, prompt_version, created_at DESC);

CREATE TABLE judge_calibration_items (
    calibration_id   UUID             NOT NULL REFERENCES judge_calibrations (id) ON DELETE CASCADE,
    position         INTEGER          NOT NULL,
    item_key         VARCHAR(20)      NOT NULL,
    question         TEXT             NOT NULL,
    reference_answer TEXT             NOT NULL,
    assistant_answer TEXT             NOT NULL,
    human_label      VARCHAR(20)      NOT NULL,
    judge_label      VARCHAR(20),
    judge_score      DOUBLE PRECISION,
    reasoning        TEXT,
    error            TEXT,
    PRIMARY KEY (calibration_id, position)
);