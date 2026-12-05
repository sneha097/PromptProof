-- V3: user feedback on assistant answers, a snapshot of each answer plus a rating.
-- Thumbs-down items become a review queue for new regression test cases (Step 5).

CREATE TABLE assistant_feedback (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    question      TEXT         NOT NULL,
    answer        TEXT,
    outcome       VARCHAR(30),
    rating        VARCHAR(10)  NOT NULL,
    comment       TEXT,
    model         VARCHAR(100),
    cited_sources TEXT         NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'NEW',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_feedback_rating CHECK (rating IN ('UP', 'DOWN')),
    CONSTRAINT chk_feedback_status CHECK (status IN ('NEW', 'CONVERTED', 'DISMISSED'))
);

CREATE INDEX idx_feedback_rating_created ON assistant_feedback (rating, created_at DESC);