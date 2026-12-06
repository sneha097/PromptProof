package com.promptproof.backend.judge;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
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
@Table(name = "judge_calibrations")
public class JudgeCalibration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "judge_model", nullable = false, length = 100)
    private String judgeModel;

    @Column(name = "prompt_version", nullable = false, length = 30)
    private String promptVersion;

    @Column(name = "total_items", nullable = false)
    private int totalItems;

    @Column(name = "graded_items", nullable = false)
    private int gradedItems;

    @Column(name = "exact_agreement")
    private Double exactAgreement;

    @Column(name = "pass_fail_agreement")
    private Double passFailAgreement;

    @Column(name = "false_passes", nullable = false)
    private int falsePasses;

    @Column(name = "false_fails", nullable = false)
    private int falseFails;

    @Column(name = "min_agreement", nullable = false)
    private double minAgreement;

    @Column(nullable = false)
    private boolean trusted;

    @ElementCollection
    @CollectionTable(name = "judge_calibration_items", joinColumns = @JoinColumn(name = "calibration_id"))
    @OrderColumn(name = "position")
    @BatchSize(size = 50)
    private List<CalibrationItem> items = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JudgeCalibration() {
        // required by JPA
    }

    public JudgeCalibration(String judgeModel, String promptVersion, List<CalibrationItem> items, double minAgreement) {
        CalibrationMetrics.Metrics metrics = CalibrationMetrics.compute(items);
        this.judgeModel = judgeModel;
        this.promptVersion = promptVersion;
        this.items.addAll(items);
        this.totalItems = metrics.total();
        this.gradedItems = metrics.graded();
        this.exactAgreement = metrics.exactAgreement();
        this.passFailAgreement = metrics.passFailAgreement();
        this.falsePasses = metrics.falsePasses();
        this.falseFails = metrics.falseFails();
        this.minAgreement = minAgreement;
        this.trusted = metrics.meets(minAgreement);
    }

    public UUID getId() { return id; }
    public String getJudgeModel() { return judgeModel; }
    public String getPromptVersion() { return promptVersion; }
    public int getTotalItems() { return totalItems; }
    public int getGradedItems() { return gradedItems; }
    public Double getExactAgreement() { return exactAgreement; }
    public Double getPassFailAgreement() { return passFailAgreement; }
    public int getFalsePasses() { return falsePasses; }
    public int getFalseFails() { return falseFails; }
    public double getMinAgreement() { return minAgreement; }
    public boolean isTrusted() { return trusted; }
    public List<CalibrationItem> getItems() { return items; }
    public Instant getCreatedAt() { return createdAt; }
}