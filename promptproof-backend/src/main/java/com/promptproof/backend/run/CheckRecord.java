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

    protected CheckRecord() {
        // required by JPA
    }

    public CheckRecord(String evaluator, boolean passed, double score, String reason) {
        this.evaluator = evaluator;
        this.passed = passed;
        this.score = score;
        this.reason = reason;
    }

    public String getEvaluator() { return evaluator; }
    public boolean isPassed() { return passed; }
    public double getScore() { return score; }
    public String getReason() { return reason; }
}