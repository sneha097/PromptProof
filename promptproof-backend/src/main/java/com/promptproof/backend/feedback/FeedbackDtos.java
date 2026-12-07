package com.promptproof.backend.feedback;

import com.promptproof.backend.suite.SuiteDtos.CaseRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class FeedbackDtos {

    private FeedbackDtos() {
    }

    public record FeedbackRequest(
            @NotBlank(message = "question must not be blank")
            @Size(max = 2000, message = "question must be at most 2000 characters")
            String question,
            @Size(max = 20000, message = "answer must be at most 20000 characters")
            String answer,
            @Size(max = 30, message = "outcome must be at most 30 characters")
            String outcome,
            @NotNull(message = "rating is required")
            Rating rating,
            @Size(max = 1000, message = "comment must be at most 1000 characters")
            String comment,
            @Size(max = 100, message = "model must be at most 100 characters")
            String model,
            @Size(max = 20, message = "at most 20 sources")
            List<@NotBlank @Size(max = 300) String> sources
    ) {}

    /** Turn a feedback item into a regression test case in the given suite. */
    public record ConvertRequest(
            @NotNull(message = "suiteId is required")
            UUID suiteId,
            @NotNull(message = "testCase is required")
            @Valid
            CaseRequest testCase
    ) {}

    public record FeedbackResponse(
            UUID id,
            String question,
            String answer,
            String outcome,
            Rating rating,
            String comment,
            String model,
            List<String> sources,
            FeedbackStatus status,
            Instant createdAt,
            UUID convertedCaseId,
            Instant reviewedAt
    ) {
        /** For callers that do not track review details (e.g. older tests). */
        public FeedbackResponse(UUID id, String question, String answer, String outcome, Rating rating,
                                String comment, String model, List<String> sources, FeedbackStatus status,
                                Instant createdAt) {
            this(id, question, answer, outcome, rating, comment, model, sources, status, createdAt, null, null);
        }

        static FeedbackResponse from(Feedback feedback) {
            return new FeedbackResponse(feedback.getId(), feedback.getQuestion(), feedback.getAnswer(),
                    feedback.getOutcome(), feedback.getRating(), feedback.getComment(), feedback.getModel(),
                    feedback.getSources(), feedback.getStatus(), feedback.getCreatedAt(),
                    feedback.getConvertedCaseId(), feedback.getReviewedAt());
        }
    }
}