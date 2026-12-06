package com.promptproof.backend.run;

import com.promptproof.backend.suite.CaseCategory;
import com.promptproof.backend.suite.ExpectedOutcome;

import java.util.List;
import java.util.UUID;

/** An immutable copy of one test case, taken when the run starts. The worker never touches live entities. */
public record CasePlan(UUID testCaseId, String caseKey, CaseCategory category, String question,
                       String expectedAnswer, ExpectedOutcome expectedOutcome, List<String> expectedFacts) {

    /** For callers that have no reference answer (e.g. older tests). */
    public CasePlan(UUID testCaseId, String caseKey, CaseCategory category, String question,
                    ExpectedOutcome expectedOutcome, List<String> expectedFacts) {
        this(testCaseId, caseKey, category, question, null, expectedOutcome, expectedFacts);
    }
}