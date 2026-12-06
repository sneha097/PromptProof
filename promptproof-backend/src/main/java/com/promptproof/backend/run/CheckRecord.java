package com.promptproof.backend.run;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** One evaluator's stored verdict for one result (a row in eval_checks). */
@Embeddable
public class CheckRecord {

    @Column(name = "evaluator", nullable = false, length = 50)
    private String evaluator;

    @Column(name = "passed", nullable = false)
    private boolean passed;

    @Column(name = "score", nullable = false)
    private double score;

    @Column(name = "reason", nullable = false, columnDefinition = "text")
    private String reason;

    /** Advisory checks are shown but excluded from the PASSED/FAILED decision and the score. */
    @Column(name = "advisory", nullable = false)
    private boolean advisory;

    protected CheckRecord() {
        // required by JPA
    }

    public CheckRecord(String evaluator, boolean passed, double score, String reason) {
        this(evaluator, passed, score, reason, false);
    }

    public CheckRecord(String evaluator, boolean passed, double score, String reason, boolean advisory) {
        this.evaluator = evaluator;
        this.passed = passed;
        this.score = score;
        this.reason = reason;
        this.advisory = advisory;
    }

    public String getEvaluator() { return evaluator; }
    public boolean isPassed() { return passed; }
    public double getScore() { return score; }
    public String getReason() { return reason; }
    public boolean isAdvisory() { return advisory; }
}