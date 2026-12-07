package com.promptproof.backend.run;

import com.promptproof.backend.suite.CaseCategory;
import com.promptproof.backend.suite.ExpectedOutcome;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class RunDtos {

    private RunDtos() {
    }

    public record RunRequest(
            @NotNull(message = "suiteId is required")
            UUID suiteId,
            @Size(max = 120, message = "label must be at most 120 characters")
            String label
    ) {}

    public record RunResponse(
            UUID id,
            UUID suiteId,
            String suiteName,
            int datasetVersion,
            String label,
            String targetUrl,
            RunStatus status,
            int totalCases,
            int completedCases,
            int passedCases,
            int failedCases,
            int errorCases,
            Double passRate,
            String errorMessage,
            Instant createdAt,
            Instant startedAt,
                        Instant finishedAt,
            Long durationMs,
            boolean incident
    ) {
        /** Without an explicit incident flag: derived from status and counts. */
        public RunResponse(UUID id, UUID suiteId, String suiteName, int datasetVersion, String label, String targetUrl,
                           RunStatus status, int totalCases, int completedCases, int passedCases, int failedCases,
                           int errorCases, Double passRate, String errorMessage, Instant createdAt, Instant startedAt,
                           Instant finishedAt, Long durationMs) {
            this(id, suiteId, suiteName, datasetVersion, label, targetUrl, status, totalCases, completedCases,
                    passedCases, failedCases, errorCases, passRate, errorMessage, createdAt, startedAt, finishedAt,
                    durationMs, isIncident(status, completedCases, errorCases));
        }

        /** A run says nothing about quality if it failed outright or most of its cases could not be executed. */
        static boolean isIncident(RunStatus status, int completedCases, int errorCases) {
            return status == RunStatus.FAILED || (completedCases > 0 && errorCases * 2 > completedCases);
        }

        static RunResponse from(EvalRun run) {
            int done = run.getCompletedCases();
            Double passRate = done == 0 ? null : Math.round(run.getPassedCases() * 1000.0 / done) / 10.0;
            Long durationMs = run.getStartedAt() == null ? null
                    : Duration.between(run.getStartedAt(),
                            run.getFinishedAt() != null ? run.getFinishedAt() : Instant.now()).toMillis();
            return new RunResponse(run.getId(), run.getSuiteId(), run.getSuiteName(), run.getDatasetVersion(),
                    run.getLabel(), run.getTargetUrl(), run.getStatus(), run.getTotalCases(), done,
                    run.getPassedCases(), run.getFailedCases(), run.getErrorCases(), passRate,
                    run.getErrorMessage(), run.getCreatedAt(), run.getStartedAt(), run.getFinishedAt(), durationMs);
        }
    }

       public record CheckResponse(String evaluator, boolean passed, double score, String reason, boolean advisory) {

        public CheckResponse(String evaluator, boolean passed, double score, String reason) {
            this(evaluator, passed, score, reason, false);
        }

        static CheckResponse from(CheckRecord check) {
            return new CheckResponse(check.getEvaluator(), check.isPassed(), check.getScore(), check.getReason(),
                    check.isAdvisory());
        }
    }

    public record ResultResponse(
            UUID id,
            UUID testCaseId,
            String caseKey,
            CaseCategory category,
            String question,
            ExpectedOutcome expectedOutcome,
            List<String> expectedFacts,
            ResultStatus status,
            Double score,
            String actualOutcome,
            String answer,
            String model,
            Integer retrievedChunks,
            Long latencyMs,
            Long assistantLatencyMs,
            String errorMessage,
            List<CheckResponse> checks,
            Instant createdAt
    ) {
        static ResultResponse from(EvalResult result) {
            return new ResultResponse(result.getId(), result.getTestCaseId(), result.getCaseKey(), result.getCategory(),
                    result.getQuestion(), result.getExpectedOutcome(), result.getExpectedFacts(), result.getStatus(),
                    result.getScore(), result.getActualOutcome(), result.getAnswer(), result.getModel(),
                    result.getRetrievedChunks(), result.getLatencyMs(), result.getAssistantLatencyMs(),
                    result.getErrorMessage(), result.getChecks().stream().map(CheckResponse::from).toList(),
                    result.getCreatedAt());
        }
    }
}