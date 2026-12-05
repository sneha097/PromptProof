package com.promptproof.backend.comparison;

import com.promptproof.backend.comparison.ComparisonDtos.CaseDiff;
import com.promptproof.backend.comparison.ComparisonDtos.Verdict;
import com.promptproof.backend.run.ResultStatus;
import com.promptproof.backend.run.RunDtos.CheckResponse;
import com.promptproof.backend.run.RunDtos.ResultResponse;
import com.promptproof.backend.suite.CaseCategory;
import com.promptproof.backend.suite.ExpectedOutcome;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.promptproof.backend.run.ResultStatus.ERROR;
import static com.promptproof.backend.run.ResultStatus.FAILED;
import static com.promptproof.backend.run.ResultStatus.PASSED;
import static org.assertj.core.api.Assertions.assertThat;

class CaseDifferTest {

    private static ResultResponse result(String caseKey, ResultStatus status, String failingReason) {
        List<CheckResponse> checks = failingReason == null
                ? List.of(new CheckResponse("outcome_match", true, 1.0, "ok"))
                : List.of(new CheckResponse("factual_accuracy", false, 0.0, failingReason));
        return new ResultResponse(UUID.randomUUID(), null, caseKey, CaseCategory.FACTUAL, "Question " + caseKey,
                ExpectedOutcome.ANSWERED, List.of("24 days"), status, status == PASSED ? 1.0 : 0.5,
                "ANSWERED", "answer", "gemini-3.1-flash-lite", 4, 900L, 800L, null, checks, Instant.now());
    }

    @Test
    void classify_coversEveryTransition() {
        assertThat(CaseDiffer.classify(PASSED, FAILED)).isEqualTo(ChangeType.REGRESSION);
        assertThat(CaseDiffer.classify(FAILED, PASSED)).isEqualTo(ChangeType.FIX);
        assertThat(CaseDiffer.classify(FAILED, FAILED)).isEqualTo(ChangeType.STILL_FAILING);
        assertThat(CaseDiffer.classify(PASSED, PASSED)).isEqualTo(ChangeType.STILL_PASSING);
        assertThat(CaseDiffer.classify(PASSED, ERROR)).isEqualTo(ChangeType.INCONCLUSIVE);
        assertThat(CaseDiffer.classify(ERROR, PASSED)).isEqualTo(ChangeType.INCONCLUSIVE);
        assertThat(CaseDiffer.classify(null, PASSED)).isEqualTo(ChangeType.ADDED);
        assertThat(CaseDiffer.classify(PASSED, null)).isEqualTo(ChangeType.REMOVED);
    }

    @Test
    void diff_matchesByCaseKey_andListsRegressionsFirst() {
        List<ResultResponse> baseline = List.of(
                result("TC-001", PASSED, null),
                result("TC-002", FAILED, "Missing 1 of 1 expected fact(s): 6 days"),
                result("TC-003", PASSED, null));
        List<ResultResponse> current = List.of(
                result("TC-004", PASSED, null),
                result("TC-002", PASSED, null),
                result("TC-001", FAILED, "Missing 1 of 1 expected fact(s): 24 days"));

        List<CaseDiff> diffs = CaseDiffer.diff(baseline, current);

        assertThat(diffs).extracting(CaseDiff::caseKey).containsExactly("TC-001", "TC-002", "TC-004", "TC-003");
        assertThat(diffs).extracting(CaseDiff::change).containsExactly(
                ChangeType.REGRESSION, ChangeType.FIX, ChangeType.ADDED, ChangeType.REMOVED);
        assertThat(diffs.get(0).currentReason()).contains("24 days");
        assertThat(diffs.get(3).currentStatus()).isNull();
    }

    @Test
    void verdict_regressionsOutweighFixes() {
        assertThat(CaseDiffer.verdict(Map.of(ChangeType.REGRESSION, 1L, ChangeType.FIX, 3L))).isEqualTo(Verdict.REGRESSED);
        assertThat(CaseDiffer.verdict(Map.of(ChangeType.FIX, 1L))).isEqualTo(Verdict.IMPROVED);
        assertThat(CaseDiffer.verdict(Map.of(ChangeType.INCONCLUSIVE, 5L))).isEqualTo(Verdict.UNCHANGED);
    }
}