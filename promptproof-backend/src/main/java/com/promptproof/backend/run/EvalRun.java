package com.promptproof.backend.run;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "eval_runs")
public class EvalRun {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "suite_id", nullable = false)
    private UUID suiteId;

    @Column(name = "suite_name", nullable = false, length = 120)
    private String suiteName;

    @Column(name = "dataset_version", nullable = false)
    private int datasetVersion;

    @Column(length = 120)
    private String label;

    @Column(name = "target_url", nullable = false, length = 300)
    private String targetUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RunStatus status;

    @Column(name = "total_cases", nullable = false)
    private int totalCases;

    @Column(name = "completed_cases", nullable = false)
    private int completedCases;

    @Column(name = "passed_cases", nullable = false)
    private int passedCases;

    @Column(name = "failed_cases", nullable = false)
    private int failedCases;

    @Column(name = "error_cases", nullable = false)
    private int errorCases;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected EvalRun() {
        // required by JPA
    }

    public EvalRun(UUID suiteId, String suiteName, int datasetVersion, String label, String targetUrl, int totalCases) {
        this.suiteId = suiteId;
        this.suiteName = suiteName;
        this.datasetVersion = datasetVersion;
        this.label = label;
        this.targetUrl = targetUrl;
        this.totalCases = totalCases;
        this.status = RunStatus.QUEUED;
    }

    public void start() {
        if (status != RunStatus.QUEUED) {
            throw new IllegalStateException("Run is " + status + ", expected QUEUED");
        }
        status = RunStatus.RUNNING;
        startedAt = Instant.now();
    }

    public void recordResult(ResultStatus result) {
        completedCases++;
        switch (result) {
            case PASSED -> passedCases++;
            case FAILED -> failedCases++;
            case ERROR -> errorCases++;
        }
    }

    public void complete() {
        status = RunStatus.COMPLETED;
        finishedAt = Instant.now();
    }

    public void fail(String message) {
        status = RunStatus.FAILED;
        errorMessage = message;
        finishedAt = Instant.now();
    }

    public boolean isFinished() {
        return status == RunStatus.COMPLETED || status == RunStatus.FAILED;
    }

    public UUID getId() { return id; }
    public UUID getSuiteId() { return suiteId; }
    public String getSuiteName() { return suiteName; }
    public int getDatasetVersion() { return datasetVersion; }
    public String getLabel() { return label; }
    public String getTargetUrl() { return targetUrl; }
    public RunStatus getStatus() { return status; }
    public int getTotalCases() { return totalCases; }
    public int getCompletedCases() { return completedCases; }
    public int getPassedCases() { return passedCases; }
    public int getFailedCases() { return failedCases; }
    public int getErrorCases() { return errorCases; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
}