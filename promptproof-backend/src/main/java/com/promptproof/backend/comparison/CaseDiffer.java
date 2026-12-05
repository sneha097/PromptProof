package com.promptproof.backend.comparison;

import com.promptproof.backend.comparison.ComparisonDtos.CaseDiff;
import com.promptproof.backend.comparison.ComparisonDtos.Verdict;
import com.promptproof.backend.run.ResultStatus;
import com.promptproof.backend.run.RunDtos.CheckResponse;
import com.promptproof.backend.run.RunDtos.ResultResponse;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Pure comparison logic: two runs' results in, classified per-case differences out. No Spring, no database. */
public final class CaseDiffer {

    private CaseDiffer() {
    }

    public static List<CaseDiff> diff(List<ResultResponse> baseline, List<ResultResponse> current) {
        Map<String, ResultResponse> before = byCaseKey(baseline);
        Map<String, ResultResponse> after = byCaseKey(current);

        Set<String> caseKeys = new TreeSet<>(before.keySet());
        caseKeys.addAll(after.keySet());

        return caseKeys.stream()
                .map(key -> toDiff(before.get(key), after.get(key)))
                .sorted(Comparator.comparing(CaseDiff::change).thenComparing(CaseDiff::caseKey))
                .toList();
    }

    static ChangeType classify(ResultStatus before, ResultStatus after) {
        if (before == null) {
            return ChangeType.ADDED;
        }
        if (after == null) {
            return ChangeType.REMOVED;
        }
        if (before == ResultStatus.ERROR || after == ResultStatus.ERROR) {
            return ChangeType.INCONCLUSIVE;
        }
        if (before == ResultStatus.PASSED) {
            return after == ResultStatus.PASSED ? ChangeType.STILL_PASSING : ChangeType.REGRESSION;
        }
        return after == ResultStatus.PASSED ? ChangeType.FIX : ChangeType.STILL_FAILING;
    }

    static Verdict verdict(Map<ChangeType, Long> counts) {
        if (counts.getOrDefault(ChangeType.REGRESSION, 0L) > 0) {
            return Verdict.REGRESSED;
        }
        if (counts.getOrDefault(ChangeType.FIX, 0L) > 0) {
            return Verdict.IMPROVED;
        }
        return Verdict.UNCHANGED;
    }

    private static Map<String, ResultResponse> byCaseKey(List<ResultResponse> results) {
        // case_key is unique per run (database constraint), so no merge function is needed.
        return results.stream().collect(Collectors.toMap(ResultResponse::caseKey, Function.identity()));
    }

    private static CaseDiff toDiff(ResultResponse before, ResultResponse after) {
        ResultResponse reference = after != null ? after : before;
        return new CaseDiff(
                reference.caseKey(),
                reference.category(),
                reference.question(),
                before == null ? null : before.status(),
                after == null ? null : after.status(),
                before == null ? null : before.score(),
                after == null ? null : after.score(),
                classify(before == null ? null : before.status(), after == null ? null : after.status()),
                after == null ? null : reasonOf(after));
    }

    /** Why the current result is not a pass: its error, or the first failing check's reason. */
    private static String reasonOf(ResultResponse result) {
        if (result.errorMessage() != null) {
            return result.errorMessage();
        }
        return result.checks().stream()
                .filter(check -> !check.passed())
                .map(CheckResponse::reason)
                .findFirst()
                .orElse(null);
    }
}