package com.promptproof.backend.comparison;

import com.promptproof.backend.run.ResultStatus;
import com.promptproof.backend.run.RunDtos.RunResponse;
import com.promptproof.backend.suite.CaseCategory;

import java.util.List;
import java.util.Map;

public final class ComparisonDtos {

    private ComparisonDtos() {
    }

    public enum Verdict {
        REGRESSED,  // at least one case went from passing to failing
        IMPROVED,   // no regressions and at least one fix
        UNCHANGED   // neither
    }

    public record CaseDiff(
            String caseKey,
            CaseCategory category,
            String question,
            ResultStatus baselineStatus,
            ResultStatus currentStatus,
            Double baselineScore,
            Double currentScore,
            ChangeType change,
            String currentReason
    ) {}

    public record ComparisonResponse(
            RunResponse baseline,
            RunResponse current,
            boolean datasetChanged,
            Double passRateDelta,
            Verdict verdict,
            Map<ChangeType, Long> counts,
            List<CaseDiff> cases
    ) {}
}