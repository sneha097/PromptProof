package com.promptproof.backend.run;

import com.promptproof.backend.hrassist.ChatReply;
import com.promptproof.backend.suite.CaseCategory;
import com.promptproof.backend.suite.ExpectedOutcome;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "eval_results")
public class EvalResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "test_case_id")
    private UUID testCaseId;

    @Column(name = "case_key", nullable = false, length = 20)
    private String caseKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CaseCategory category;

    @Column(nullable = false, columnDefinition = "text")
    private String question;

    @Enumerated(EnumType.STRING)
    @Column(name = "expected_outcome", nullable = false, length = 30)
    private ExpectedOutcome expectedOutcome;

    /** Display-only snapshot, newline-separated. */
    @Column(name = "expected_facts", nullable = false, columnDefinition = "text")
    private String expectedFacts;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ResultStatus status;

    @Column
    private Double score;

    @Column(name = "actual_outcome", length = 30)
    private String actualOutcome;

    @Column(columnDefinition = "text")
    private String answer;

    @Column(length = 100)
    private String model;

    @Column(name = "retrieved_chunks")
    private Integer retrievedChunks;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "assistant_latency_ms")
    private Long assistantLatencyMs;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @ElementCollection
    @CollectionTable(name = "eval_checks", joinColumns = @JoinColumn(name = "result_id"))
    @OrderColumn(name = "position")
    @BatchSize(size = 50)
    private List<CheckRecord> checks = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EvalResult() {
        // required by JPA
    }

    private EvalResult(UUID runId, CasePlan plan) {
        this.runId = runId;
        this.testCaseId = plan.testCaseId();
        this.caseKey = plan.caseKey();
        this.category = plan.category();
        this.question = plan.question();
        this.expectedOutcome = plan.expectedOutcome();
        this.expectedFacts = String.join("\n", plan.expectedFacts());
    }

    /** HR Assist answered; the checks decide PASSED or FAILED. */
    public static EvalResult evaluated(UUID runId, CasePlan plan, ChatReply reply, long latencyMs, List<CheckRecord> checks) {
        EvalResult result = new EvalResult(runId, plan);
              // Advisory checks (the LLM judge, until calibrated) are stored and shown but never decide the verdict.
        List<CheckRecord> deciding = checks.stream().filter(check -> !check.isAdvisory()).toList();
        result.status = deciding.stream().allMatch(CheckRecord::isPassed) ? ResultStatus.PASSED : ResultStatus.FAILED;
        double average = deciding.stream().mapToDouble(CheckRecord::getScore).average().orElse(0.0);
        result.score = Math.round(average * 10_000) / 10_000.0;
        result.actualOutcome = reply.outcome();
        result.answer = reply.answer();
        result.model = reply.metadata().model();
        result.retrievedChunks = reply.metadata().retrievedChunks();
        result.assistantLatencyMs = reply.metadata().latencyMs();
        result.latencyMs = latencyMs;
        result.checks.addAll(checks);
        return result;
    }

    /** No answer could be obtained: recorded as ERROR, never as FAILED. */
    public static EvalResult error(UUID runId, CasePlan plan, long latencyMs, String errorMessage) {
        EvalResult result = new EvalResult(runId, plan);
        result.status = ResultStatus.ERROR;
        result.latencyMs = latencyMs;
        result.errorMessage = errorMessage;
        return result;
    }

    public UUID getId() { return id; }
    public UUID getRunId() { return runId; }
    public UUID getTestCaseId() { return testCaseId; }
    public String getCaseKey() { return caseKey; }
    public CaseCategory getCategory() { return category; }
    public String getQuestion() { return question; }
    public ExpectedOutcome getExpectedOutcome() { return expectedOutcome; }
    public List<String> getExpectedFacts() {
        return expectedFacts.isEmpty() ? List.of() : List.of(expectedFacts.split("\n"));
    }
    public ResultStatus getStatus() { return status; }
    public Double getScore() { return score; }
    public String getActualOutcome() { return actualOutcome; }
    public String getAnswer() { return answer; }
    public String getModel() { return model; }
    public Integer getRetrievedChunks() { return retrievedChunks; }
    public Long getLatencyMs() { return latencyMs; }
    public Long getAssistantLatencyMs() { return assistantLatencyMs; }
    public String getErrorMessage() { return errorMessage; }
    public List<CheckRecord> getChecks() { return checks; }
    public Instant getCreatedAt() { return createdAt; }
}