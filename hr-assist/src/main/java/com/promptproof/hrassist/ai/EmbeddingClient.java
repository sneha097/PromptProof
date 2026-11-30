package com.promptproof.hrassist.ai;

import java.util.List;

public interface EmbeddingClient {

    String embeddingModel();

    int dimensions();

    /** Embeds a user question for retrieval. */
    float[] embedQuery(String question);

    /** Embeds document chunks for storage; results are in the same order as the input. */
    List<float[]> embedDocuments(List<DocumentText> documents);

    record DocumentText(String title, String text) {}
}