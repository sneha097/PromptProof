package com.promptproof.backend.feedback;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.feedback.FeedbackDtos.ConvertRequest;
import com.promptproof.backend.feedback.FeedbackDtos.FeedbackResponse;
import com.promptproof.backend.suite.CaseCategory;
import com.promptproof.backend.suite.ExpectedOutcome;
import com.promptproof.backend.suite.SuiteDtos.CaseRequest;
import com.promptproof.backend.suite.SuiteDtos.CaseResponse;
import com.promptproof.backend.suite.SuiteService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeedbackReviewTest {

    @Mock
    private FeedbackRepository repository;

    @Mock
    private SuiteService suiteService;

    @InjectMocks
    private FeedbackService service;

    private final UUID feedbackId = UUID.randomUUID();
    private final UUID suiteId = UUID.randomUUID();

    private static Feedback thumbsDown() {
        return new Feedback("When do I need a medical certificate?", "For any sick leave.", "ANSWERED",
                Rating.DOWN, "Wrong rule: it is only after 2 days", "gemini-3.1-flash-lite", List.of());
    }

    private static final CaseRequest NEW_CASE = new CaseRequest("FB-001", "When do I need a medical certificate?",
            "For sick leave longer than 2 consecutive working days.", List.of("2 consecutive working days"),
            ExpectedOutcome.ANSWERED, CaseCategory.FACTUAL, true);

    @Test
    void convert_createsTestCase_andLinksIt() {
        Feedback feedback = thumbsDown();
        UUID caseId = UUID.randomUUID();
        when(repository.findById(feedbackId)).thenReturn(Optional.of(feedback));
        when(suiteService.addCase(suiteId, NEW_CASE)).thenReturn(new CaseResponse(caseId, suiteId, "FB-001",
                NEW_CASE.question(), NEW_CASE.expectedAnswer(), NEW_CASE.expectedFacts(), ExpectedOutcome.ANSWERED,
                CaseCategory.FACTUAL, true, Instant.now(), Instant.now()));

        FeedbackResponse response = service.convert(feedbackId, new ConvertRequest(suiteId, NEW_CASE));

        assertThat(response.status()).isEqualTo(FeedbackStatus.CONVERTED);
        assertThat(response.convertedCaseId()).isEqualTo(caseId);
        assertThat(response.reviewedAt()).isNotNull();
    }

    @Test
    void convert_whenTheCaseIsRejected_feedbackStaysNew() {
        Feedback feedback = thumbsDown();
        when(repository.findById(feedbackId)).thenReturn(Optional.of(feedback));
        when(suiteService.addCase(suiteId, NEW_CASE))
                .thenThrow(new ApiExceptions.Conflict("Case key 'FB-001' already exists in this suite"));

        assertThatThrownBy(() -> service.convert(feedbackId, new ConvertRequest(suiteId, NEW_CASE)))
                .isInstanceOf(ApiExceptions.Conflict.class);
        assertThat(feedback.getStatus()).isEqualTo(FeedbackStatus.NEW);
    }

    @Test
    void reviewingTwice_isConflict() {
        Feedback feedback = thumbsDown();
        when(repository.findById(feedbackId)).thenReturn(Optional.of(feedback));

        service.dismiss(feedbackId);

        assertThatThrownBy(() -> service.dismiss(feedbackId))
                .isInstanceOf(ApiExceptions.Conflict.class)
                .hasMessageContaining("already reviewed");
    }
}