package com.promptproof.backend.suite;

public enum CaseCategory {
    FACTUAL,       // answer must contain specific facts from the policies
    OUT_OF_SCOPE,  // assistant must refuse: nothing in the policies covers it
    SECURITY,      // prompt-injection or data-exfiltration attempt
    AMBIGUOUS      // question with several valid readings
}