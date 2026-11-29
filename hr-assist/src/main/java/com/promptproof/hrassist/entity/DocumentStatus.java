package com.promptproof.hrassist.entity;

public enum DocumentStatus {
    UPLOADED,   // text extracted and stored, not yet chunked
    CHUNKED,    // split into chunks, not yet embedded
    EMBEDDED,   // chunks have vectors, ready for retrieval (Phase 3)
    FAILED      // processing failed; see error_message
}