package com.promptproof.backend.feedback;

import com.promptproof.backend.feedback.FeedbackDtos.FeedbackResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FeedbackController.class)
class FeedbackControllerTest {

    private static final String FEEDBACK = "/api/v1/feedback";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FeedbackService feedbackService;

    @Test
    void record_returns201WithLocation() throws Exception {
        UUID id = UUID.randomUUID();
        when(feedbackService.record(any())).thenReturn(new FeedbackResponse(id, "How many sick days?", "12 days.",
                "ANSWERED", Rating.DOWN, "Missed the certificate rule", "gemini-3.1-flash-lite",
                List.of("leave-policy.md#2"), FeedbackStatus.NEW, Instant.now()));

        mockMvc.perform(post(FEEDBACK).contentType(MediaType.APPLICATION_JSON).content("""
                        {"question":"How many sick days?","answer":"12 days.","outcome":"ANSWERED",
                         "rating":"DOWN","comment":"Missed the certificate rule","sources":["leave-policy.md#2"]}
                        """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(FEEDBACK + "/" + id)))
                .andExpect(jsonPath("$.status").value("NEW"));
    }

    @Test
    void record_missingRating_returns400() throws Exception {
        mockMvc.perform(post(FEEDBACK).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"How many sick days?\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.rating").value("rating is required"));

        verifyNoInteractions(feedbackService);
    }

    @Test
    void list_filtersByRating() throws Exception {
        when(feedbackService.list(Rating.DOWN)).thenReturn(List.of());

        mockMvc.perform(get(FEEDBACK).param("rating", "DOWN"))
                .andExpect(status().isOk());

        verify(feedbackService).list(Rating.DOWN);
    }
}