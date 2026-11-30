package com.promptproof.backend.common;

import java.util.UUID;

/** Domain exceptions; GlobalExceptionHandler maps each to an HTTP status. */
public final class ApiExceptions {

    private ApiExceptions() {
    }

    /** 404: the resource does not exist. */
    public static class NotFound extends RuntimeException {
        public NotFound(String resource, UUID id) {
            super(resource + " " + id + " was not found");
        }
    }

    /** 409: the request conflicts with existing data (e.g. a duplicate name). */
    public static class Conflict extends RuntimeException {
        public Conflict(String message) {
            super(message);
        }
    }

    /** 422: well-formed request that breaks a business rule. */
    public static class BusinessRule extends RuntimeException {
        public BusinessRule(String message) {
            super(message);
        }
    }
}