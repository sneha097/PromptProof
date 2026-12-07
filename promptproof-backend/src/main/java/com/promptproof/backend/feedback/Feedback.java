package com.promptproof.backend.feedback;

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
import java.util.List;
import java.util.UUID;

/** A user's rating of one assistant answer, with a snapshot of what was rated, and its review outcome. */
@Entity
@Table(name = "assistant_feedback")
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, columnDefinition = "text")
    private String question;

    @Column(columnDefinition = "text")
    private String answer;

    @Column(length = 30)
    private String outcome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Rating rating;

    @Column(columnDefinition = "text")
    private String comment;

    @Column(length = 100)
    private String model;

    /** Display-only snapshot, newline-separated "document#chunk" references. */
    @Column(name = "cited_sources", nullable = false, columnDefinition = "text")
    private String citedSources;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FeedbackStatus status;

    /** The regression test case this feedback became, if converted. */
    @Column(name = "converted_case_id")
    private UUID convertedCaseId;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Feedback() {
        // required by JPA
    }

    public Feedback(String question, String answer, String outcome, Rating rating,
                    String comment, String model, List<String> sources) {
        this.question = question;
        this.answer = answer;
        this.outcome = outcome;
        this.rating = rating;
        this.comment = comment;
        this.model = model;
        this.citedSources = String.join("\n", sources);
        this.status = FeedbackStatus.NEW;
    }

    public void markConverted(UUID testCaseId) {
        requireNew();
        this.status = FeedbackStatus.CONVERTED;
        this.convertedCaseId = testCaseId;
        this.reviewedAt = Instant.now();
    }

    public void dismiss() {
        requireNew();
        this.status = FeedbackStatus.DISMISSED;
        this.reviewedAt = Instant.now();
    }

    private void requireNew() {
        if (status != FeedbackStatus.NEW) {
            throw new IllegalStateException("Feedback " + id + " was already reviewed (" + status + ")");
        }
    }

    public UUID getId() { return id; }
    public String getQuestion() { return question; }
    public String getAnswer() { return answer; }
    public String getOutcome() { return outcome; }
    public Rating getRating() { return rating; }
    public String getComment() { return comment; }
    public String getModel() { return model; }
    public List<String> getSources() {
        return citedSources.isEmpty() ? List.of() : List.of(citedSources.split("\n"));
    }
    public FeedbackStatus getStatus() { return status; }
    public UUID getConvertedCaseId() { return convertedCaseId; }
    public Instant getReviewedAt() { return reviewedAt; }
    public Instant getCreatedAt() { return createdAt; }
}