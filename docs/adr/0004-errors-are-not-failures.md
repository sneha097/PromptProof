# ADR 0004: Infrastructure errors are never quality failures

**Status:** accepted

## Context
Quota limits and outages made whole runs error. Counted as failures, they looked like quality collapses
and made trends meaningless.

## Decision
- Per case: `FAILED` (answer was wrong) is distinct from `ERROR` (no answer obtained).
- Per run: a run is an *incident* if it failed outright or more than half its cases errored. Incidents are
  excluded from trends and "latest pass rate".
- In comparisons, an error on either side is `INCONCLUSIVE`, never a regression.
- Runs stop early after 3 consecutive errors.

## Consequences
- Reported quality reflects the assistant, not the infrastructure. Incidents stay visible for operations.