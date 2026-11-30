package com.promptproof.hrassist.ai;

public interface ChatModelClient {

    String chatModel();

    ChatCompletion generate(String systemInstruction, String userMessage);

    record ChatCompletion(String text, String model, Integer promptTokens, Integer completionTokens) {}
}