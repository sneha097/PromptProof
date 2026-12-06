package com.promptproof.backend.judge;

import com.promptproof.backend.evaluation.EvaluatorUnavailableException;

public class JudgeUnavailableException extends EvaluatorUnavailableException {

    public JudgeUnavailableException(String message) {
        super(message);
    }

    public JudgeUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}