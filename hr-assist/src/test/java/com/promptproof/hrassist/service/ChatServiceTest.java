package com.promptproof.hrassist.service;

import com.promptproof.hrassist.dto.ChatResponse;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ChatServiceTest {

    private final ChatService chatService = new ChatService();

    @Test
    void answer_echoesQuestion_andReportsHonestMockMetadata() {
        ChatResponse response = chatService.answer("What is the sick leave policy?");

        assertThat(response.answer()).contains("What is the sick leave policy?");
        assertThat(response.sources()).isEmpty();
        assertThat(response.metadata().model()).isEqualTo("mock");
        assertThat(response.metadata().retrievedChunks()).isZero();
        assertThat(response.metadata().latencyMs()).isGreaterThanOrEqualTo(0);
        assertThat(response.metadata().promptTokens()).isNull();
        assertThat(response.metadata().completionTokens()).isNull();
    }
}