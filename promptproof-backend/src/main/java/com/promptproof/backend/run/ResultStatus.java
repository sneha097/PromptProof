package com.promptproof.backend.run;

public enum ResultStatus {
    PASSED,  // every applicable check passed
    FAILED,  // HR Assist answered, but at least one check failed: a quality problem
    ERROR    // no answer could be obtained: an infrastructure problem
}