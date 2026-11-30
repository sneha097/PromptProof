package com.promptproof.hrassist.dto;

public enum AnswerOutcome {
    ANSWERED,             // grounded answer from policy documents
    NO_RELEVANT_CONTEXT,  // refused: nothing relevant found (by threshold or by the model)
    BLOCKED               // refused: guardrail triggered (e.g. instruction leak)
}