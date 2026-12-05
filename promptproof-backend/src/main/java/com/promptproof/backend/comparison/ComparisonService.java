package com.promptproof.backend.comparison;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.comparison.ComparisonDtos.CaseDiff;
import com.promptproof.backend.comparison.ComparisonDtos.ComparisonResponse;
import com.promptproof.backend.run.EvalRun;
import com.promptproof.backend.run.EvalRunRepository;
import com.promptproof.backend.run.RunDtos.RunResponse;
import com.promptproof.backend.run.RunStatus;
import com.promptproof.backend.run.RunStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ComparisonService {

    private final RunStore runStore;
    private final EvalRunRepository runRepository;

    public ComparisonService(RunStore runStore, EvalRunRepository runRepository) {
        this.runStore = runStore;
        this.runRepository = runRepository;
    }

    /** Compares a run with an explicit baseline, or with the previous completed run of the same suite. */
    @Transactional(readOnly = true)
    public ComparisonResponse compare(UUID runId, UUID baselineId) {
        RunResponse current = runStore.getRun(runId);
        requireFinished(current);

        UUID resolvedBaselineId = baselineId != null ? baselineId : previousCompletedRun(current);
        if (resolvedBaselineId.equals(runId)) {
            throw new ApiExceptions.BusinessRule("A run cannot be compared with itself");
        }
        RunResponse baseline = runStore.getRun(resolvedBaselineId);
        requireFinished(baseline);
        if (!baseline.suiteId().equals(current.suiteId())) {
            throw new ApiExceptions.BusinessRule("The two runs belong to different suites and cannot be compared");
        }

        List<CaseDiff> cases = CaseDiffer.diff(runStore.getResults(baseline.id()), runStore.getResults(current.id()));

        Map<ChangeType, Long> counts = new EnumMap<>(ChangeType.class);
        for (ChangeType type : ChangeType.values()) {
            counts.put(type, 0L);
        }
        cases.forEach(diff -> counts.merge(diff.change(), 1L, Long::sum));

        Double passRateDelta = baseline.passRate() == null || current.passRate() == null
                ? null
                : Math.round((current.passRate() - baseline.passRate()) * 10) / 10.0;

        return new ComparisonResponse(baseline, current,
                baseline.datasetVersion() != current.datasetVersion(),
                passRateDelta, CaseDiffer.verdict(counts), counts, cases);
    }

    private UUID previousCompletedRun(RunResponse current) {
        return runRepository
                .findFirstBySuiteIdAndStatusAndCreatedAtBeforeOrderByCreatedAtDesc(
                        current.suiteId(), RunStatus.COMPLETED, current.createdAt())
                .map(EvalRun::getId)
                .orElseThrow(() -> new ApiExceptions.BusinessRule(
                        "There is no earlier completed run of this suite to compare with"));
    }

    private static void requireFinished(RunResponse run) {
        if (run.status() == RunStatus.QUEUED || run.status() == RunStatus.RUNNING) {
            throw new ApiExceptions.BusinessRule("Run " + run.id() + " is still " + run.status()
                    + "; compare it once it has finished");
        }
    }
}