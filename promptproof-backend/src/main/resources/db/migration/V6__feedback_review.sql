-- V6: review outcome of feedback items. A converted item records which test case it became.

ALTER TABLE assistant_feedback ADD COLUMN converted_case_id UUID REFERENCES test_cases (id) ON DELETE SET NULL;
ALTER TABLE assistant_feedback ADD COLUMN reviewed_at TIMESTAMPTZ;