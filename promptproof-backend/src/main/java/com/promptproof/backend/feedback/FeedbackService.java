package com.promptproof.backend.feedback;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.feedback.FeedbackDtos.ConvertRequest;
import com.promptproof.backend.feedback.FeedbackDtos.FeedbackRequest;
import com.promptproof.backend.feedback.FeedbackDtos.FeedbackResponse;
import com.promptproof.backend.suite.SuiteDtos.CaseResponse;
import com.promptproof.backend.suite.SuiteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class FeedbackService {

    private final FeedbackRepository repository;
    private final SuiteService suiteService;

    public FeedbackService(FeedbackRepository repository, SuiteService suiteService) {
        this.repository = repository;
        this.suiteService = suiteService;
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
        return FeedbackResponse.from(require(id));
    }

    /**
     * Creates the test case and marks the feedback CONVERTED in ONE transaction:
     * if the case is rejected (duplicate key, missing facts), the feedback stays NEW.
     */
    @Transactional
    public FeedbackResponse convert(UUID id, ConvertRequest request) {
        Feedback feedback = require(id);
        requireNew(feedback);
        CaseResponse created = suiteService.addCase(request.suiteId(), request.testCase());
        feedback.markConverted(created.id());
        repository.flush();
        return FeedbackResponse.from(feedback);
    }

    @Transactional
    public FeedbackResponse dismiss(UUID id) {
        Feedback feedback = require(id);
        requireNew(feedback);
        feedback.dismiss();
        repository.flush();
        return FeedbackResponse.from(feedback);
    }

    private Feedback require(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ApiExceptions.NotFound("Feedback", id));
    }

    private static void requireNew(Feedback feedback) {
        if (feedback.getStatus() != FeedbackStatus.NEW) {
            throw new ApiExceptions.Conflict("This feedback was already reviewed (" + feedback.getStatus() + ")");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}