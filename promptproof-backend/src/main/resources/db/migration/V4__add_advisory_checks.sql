-- V4: a check can be advisory: recorded and shown, but not part of the PASSED/FAILED decision.
-- Used for the LLM judge until its calibration proves it trustworthy.

ALTER TABLE eval_checks ADD COLUMN advisory BOOLEAN NOT NULL DEFAULT FALSE;