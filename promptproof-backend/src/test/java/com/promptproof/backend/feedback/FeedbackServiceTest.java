package com.promptproof.backend.feedback;

import com.promptproof.backend.feedback.FeedbackDtos.FeedbackRequest;
import com.promptproof.backend.feedback.FeedbackDtos.FeedbackResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeedbackServiceTest {

    @Mock
    private FeedbackRepository repository;

    @InjectMocks
    private FeedbackService service;

    @Test
    void record_trimsInput_blanksBecomeNull_andStartsAsNew() {
        when(repository.saveAndFlush(any(Feedback.class))).thenAnswer(invocation -> invocation.getArgument(0));

        FeedbackResponse response = service.record(new FeedbackRequest("  How many sick days?  ", "12 days.",
                "ANSWERED", Rating.UP, "   ", null, List.of(" leave-policy.md#2 ")));

        assertThat(response.question()).isEqualTo("How many sick days?");
        assertThat(response.comment()).isNull();
        assertThat(response.sources()).containsExactly("leave-policy.md#2");
        assertThat(response.status()).isEqualTo(FeedbackStatus.NEW);
    }

    @Test
    void list_withRating_usesFilteredQuery() {
        when(repository.findTop100ByRatingOrderByCreatedAtDesc(Rating.DOWN)).thenReturn(List.of());

        service.list(Rating.DOWN);

        verify(repository).findTop100ByRatingOrderByCreatedAtDesc(Rating.DOWN);
        verify(repository, never()).findTop100ByOrderByCreatedAtDesc();
    }
}