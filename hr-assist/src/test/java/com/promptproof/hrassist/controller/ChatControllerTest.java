package com.promptproof.hrassist.controller;

import com.promptproof.hrassist.dto.AnswerOutcome;
import com.promptproof.hrassist.dto.ChatResponse;
import com.promptproof.hrassist.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatController.class)
class ChatControllerTest {

    private static final String CHAT_URL = "/api/v1/chat";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ChatService chatService;

    private static String body(String question) {
        return "{\"question\":\"" + question + "\"}";
    }

    @Test
    void validQuestion_returns200WithAnswerAndMetadata() throws Exception {
        when(chatService.answer(anyString())).thenReturn(new ChatResponse(
                "Employees receive 24 days of annual leave.",
                List.of(),
                new ChatResponse.Metadata("mock", 1, 0, null, null, AnswerOutcome.ANSWERED)));

        mockMvc.perform(post(CHAT_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("How many annual leave days do I get?")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Employees receive 24 days of annual leave."))
                .andExpect(jsonPath("$.sources").isEmpty())
                .andExpect(jsonPath("$.metadata.model").value("mock"))
                .andExpect(jsonPath("$.metadata.retrievedChunks").value(0));
    }

    @Test
    void blankQuestion_returns400ProblemDetail_andServiceIsNeverCalled() throws Exception {
        mockMvc.perform(post(CHAT_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("   ")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.question").value("question must not be blank"));

        verifyNoInteractions(chatService);
    }

    @Test
    void malformedJson_returns400MalformedRequest() throws Exception {
        mockMvc.perform(post(CHAT_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"));

        verifyNoInteractions(chatService);
    }

    @Test
    void questionAtMaxLength_1000Chars_isAccepted() throws Exception {
        when(chatService.answer(anyString())).thenReturn(new ChatResponse(
                "ok", List.of(), new ChatResponse.Metadata("mock", 0, 0, null, null, AnswerOutcome.ANSWERED)));

        mockMvc.perform(post(CHAT_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("a".repeat(1000))))
                .andExpect(status().isOk());
    }

    @Test
    void questionOverMaxLength_1001Chars_isRejected() throws Exception {
        mockMvc.perform(post(CHAT_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("a".repeat(1001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.question").value("question must be at most 1000 characters"));

        verifyNoInteractions(chatService);
    }
}