package com.promptproof.hrassist.controller;

import com.promptproof.hrassist.ai.AiProviderException;
import com.promptproof.hrassist.dto.RetrievedChunk;
import com.promptproof.hrassist.service.RetrievalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SearchController.class)
class SearchControllerTest {

    private static final String SEARCH_URL = "/api/v1/search";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RetrievalService retrievalService;

    @Test
    void validQuery_returnsChunks_withDefaultLimitOfFour() throws Exception {
        when(retrievalService.search("How many holidays?", 4)).thenReturn(List.of(new RetrievedChunk(
                UUID.randomUUID(), UUID.randomUUID(), "Leave Policy", 0, 0.82, "24 days of paid annual leave")));

        mockMvc.perform(get(SEARCH_URL).param("q", "How many holidays?"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].documentTitle").value("Leave Policy"))
                .andExpect(jsonPath("$[0].similarity").value(0.82));
    }

    @Test
    void blankQuery_returns400() throws Exception {
        mockMvc.perform(get(SEARCH_URL).param("q", "   "))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(retrievalService);
    }

    @Test
    void limitAboveTen_returns400() throws Exception {
        mockMvc.perform(get(SEARCH_URL).param("q", "leave").param("limit", "11"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(retrievalService);
    }

    @Test
    void rateLimitedProvider_returns503() throws Exception {
        when(retrievalService.search(anyString(), anyInt()))
                .thenThrow(new AiProviderException("quota", 429, true, null));

        mockMvc.perform(get(SEARCH_URL).param("q", "leave"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("AI provider rate limited"));
    }
}