# ADR 0002: The LLM judge must earn authority through calibration

**Status:** accepted

## Context
Literal fact matching misses correct answers worded differently ("two days" vs "2 days"). An LLM judge
fixes that, but it is itself an AI that can be wrong, lenient, or manipulated by the text it grades.

## Decision
- The judge returns structured JSON (verdict, score, reasoning) at temperature 0; graded text is delimited
  and treated as data.
- It is **advisory** by default. It becomes **decisive** only when the latest calibration for the exact
  (model, prompt version) pair reaches ≥ 85% pass/fail agreement with human labels, with ≥ 90% of items graded.
- When decisive, it supersedes literal fact matching; the outcome check stays decisive.
- False passes (judge lenient) are tracked separately from false fails, because they hide real bugs.

## Consequences
- Changing the model or prompt automatically returns the judge to advisory until recalibrated.
- The calibration set must grow from real answers to stay meaningful.