package com.promptproof.backend.feedback;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.feedback.FeedbackDtos.FeedbackRequest;
import com.promptproof.backend.feedback.FeedbackDtos.FeedbackResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class FeedbackService {

    private final FeedbackRepository repository;

    public FeedbackService(FeedbackRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public FeedbackResponse record(FeedbackRequest request) {
        List<String> sources = request.sources() == null
                ? List.of()
                : request.sources().stream().map(String::strip).toList();
        Feedback feedback = new Feedback(request.question().strip(), blankToNull(request.answer()),
                blankToNull(request.outcome()), request.rating(), blankToNull(request.comment()),
                blankToNull(request.model()), sources);
        return FeedbackResponse.from(repository.saveAndFlush(feedback));
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponse> list(Rating rating) {
        List<Feedback> items = rating == null
                ? repository.findTop100ByOrderByCreatedAtDesc()
                : repository.findTop100ByRatingOrderByCreatedAtDesc(rating);
        return items.stream().map(FeedbackResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public FeedbackResponse get(UUID id) {
        return repository.findById(id)
                .map(FeedbackResponse::from)
                .orElseThrow(() -> new ApiExceptions.NotFound("Feedback", id));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}