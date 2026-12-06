package com.promptproof.backend.evaluation;

/** An evaluator could not produce a verdict right now (e.g. its model is unreachable). The check is skipped. */
public class EvaluatorUnavailableException extends RuntimeException {

    public EvaluatorUnavailableException(String message) {
        super(message);
    }

    public EvaluatorUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}