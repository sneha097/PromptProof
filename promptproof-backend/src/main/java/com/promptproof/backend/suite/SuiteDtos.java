package com.promptproof.backend.suite;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Request and response shapes for the suites API. */
public final class SuiteDtos {

    private SuiteDtos() {
    }

    public record SuiteRequest(
            @NotBlank(message = "name must not be blank")
            @Size(max = 120, message = "name must be at most 120 characters")
            String name,
            @Size(max = 1000, message = "description must be at most 1000 characters")
            String description
    ) {}

    public record SuiteResponse(
            UUID id,
            String name,
            String description,
            int datasetVersion,
            long caseCount,
            Instant createdAt,
            Instant updatedAt
    ) {
        static SuiteResponse from(TestSuite suite, long caseCount) {
            return new SuiteResponse(suite.getId(), suite.getName(), suite.getDescription(),
                    suite.getDatasetVersion(), caseCount, suite.getCreatedAt(), suite.getUpdatedAt());
        }
    }

    public record CaseRequest(
            @NotBlank(message = "caseKey must not be blank")
            @Pattern(regexp = "[A-Z]{2,5}-\\d{3}", message = "caseKey must look like TC-001")
            String caseKey,
            @NotBlank(message = "question must not be blank")
            @Size(max = 1000, message = "question must be at most 1000 characters")
            String question,
            @Size(max = 2000, message = "expectedAnswer must be at most 2000 characters")
            String expectedAnswer,
            @Size(max = 10, message = "at most 10 expected facts")
            List<@NotBlank(message = "facts must not be blank") @Size(max = 200) String> expectedFacts,
            @NotNull(message = "expectedOutcome is required")
            ExpectedOutcome expectedOutcome,
            @NotNull(message = "category is required")
            CaseCategory category,
            Boolean enabled
    ) {}

    public record CaseResponse(
            UUID id,
            UUID suiteId,
            String caseKey,
            String question,
            String expectedAnswer,
            List<String> expectedFacts,
            ExpectedOutcome expectedOutcome,
            CaseCategory category,
            boolean enabled,
            Instant createdAt,
            Instant updatedAt
    ) {
        static CaseResponse from(TestCase testCase) {
            return new CaseResponse(testCase.getId(), testCase.getSuite().getId(), testCase.getCaseKey(),
                    testCase.getQuestion(), testCase.getExpectedAnswer(), List.copyOf(testCase.getExpectedFacts()),
                    testCase.getExpectedOutcome(), testCase.getCategory(), testCase.isEnabled(),
                    testCase.getCreatedAt(), testCase.getUpdatedAt());
        }
    }
}