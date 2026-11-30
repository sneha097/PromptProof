package com.promptproof.backend.suite;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.suite.SuiteDtos.CaseRequest;
import com.promptproof.backend.suite.SuiteDtos.CaseResponse;
import com.promptproof.backend.suite.SuiteDtos.SuiteRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SuiteServiceTest {

    @Mock
    private TestSuiteRepository suiteRepository;

    @Mock
    private TestCaseRepository caseRepository;

    private SuiteService service;
    private final UUID suiteId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new SuiteService(suiteRepository, caseRepository);
    }

    private static CaseRequest caseRequest(List<String> facts, ExpectedOutcome outcome) {
        return new CaseRequest("TC-001", "How many annual leave days do I get?", null, facts,
                outcome, CaseCategory.FACTUAL, null);
    }

    @Test
    void addCase_bumpsDatasetVersion_andTrimsFacts() {
        TestSuite suite = new TestSuite("HR Policy Regression", null);
        when(suiteRepository.findById(suiteId)).thenReturn(Optional.of(suite));

        CaseResponse response = service.addCase(suiteId, caseRequest(List.of("  24 days "), ExpectedOutcome.ANSWERED));

        assertThat(suite.getDatasetVersion()).isEqualTo(2);
        assertThat(response.expectedFacts()).containsExactly("24 days");
        assertThat(response.enabled()).isTrue();
        verify(caseRepository).save(any(TestCase.class));
    }

    @Test
    void addCase_answeredWithoutFacts_isRejected() {
        when(suiteRepository.findById(suiteId)).thenReturn(Optional.of(new TestSuite("S", null)));

        assertThatThrownBy(() -> service.addCase(suiteId, caseRequest(List.of(), ExpectedOutcome.ANSWERED)))
                .isInstanceOf(ApiExceptions.BusinessRule.class);
        verify(caseRepository, never()).save(any());
    }

    @Test
    void addCase_duplicateKey_isConflict() {
        when(suiteRepository.findById(suiteId)).thenReturn(Optional.of(new TestSuite("S", null)));
        when(caseRepository.existsBySuiteIdAndCaseKey(suiteId, "TC-001")).thenReturn(true);

        assertThatThrownBy(() -> service.addCase(suiteId, caseRequest(List.of("24 days"), ExpectedOutcome.ANSWERED)))
                .isInstanceOf(ApiExceptions.Conflict.class);
    }

    @Test
    void createSuite_duplicateName_isConflict() {
        when(suiteRepository.existsByNameIgnoreCase("HR Policy Regression")).thenReturn(true);

        assertThatThrownBy(() -> service.createSuite(new SuiteRequest(" HR Policy Regression ", null)))
                .isInstanceOf(ApiExceptions.Conflict.class);
        verify(suiteRepository, never()).saveAndFlush(any());
    }
}