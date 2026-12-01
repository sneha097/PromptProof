package com.promptproof.backend.hrassist;

/** PromptProof could not get an answer from HR Assist: an infrastructure problem, not a quality failure. */
public class HrAssistException extends RuntimeException {

    public HrAssistException(String message) {
        super(message);
    }

    public HrAssistException(String message, Throwable cause) {
        super(message, cause);
    }
}