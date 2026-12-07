package com.promptproof.hrassist.ai;

import java.util.function.Consumer;

public interface ChatModelClient {

    String chatModel();

    ChatCompletion generate(String systemInstruction, String userMessage);

    /**
     * Generates an answer, passing each piece of text to onText as it arrives, and returns the complete answer.
     * The default does not really stream (one piece, at the end), so any client works; GeminiClient overrides it.
     */
    default ChatCompletion stream(String systemInstruction, String userMessage, Consumer<String> onText) {
        ChatCompletion completion = generate(systemInstruction, userMessage);
        onText.accept(completion.text());
        return completion;
    }

    record ChatCompletion(String text, String model, Integer promptTokens, Integer completionTokens) {}
}