package com.promptproof.backend.suite;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.suite.SuiteDtos.CaseRequest;
import com.promptproof.backend.suite.SuiteDtos.CaseResponse;
import com.promptproof.backend.suite.SuiteDtos.SuiteRequest;
import com.promptproof.backend.suite.SuiteDtos.SuiteResponse;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class SuiteService {

    private final TestSuiteRepository suiteRepository;
    private final TestCaseRepository caseRepository;

    public SuiteService(TestSuiteRepository suiteRepository, TestCaseRepository caseRepository) {
        this.suiteRepository = suiteRepository;
        this.caseRepository = caseRepository;
    }

    // ---------------- suites ----------------

    @Transactional
    public SuiteResponse createSuite(SuiteRequest request) {
        String name = request.name().strip();
        if (suiteRepository.existsByNameIgnoreCase(name)) {
            throw new ApiExceptions.Conflict("A suite named '" + name + "' already exists");
        }
        TestSuite suite = suiteRepository.saveAndFlush(new TestSuite(name, blankToNull(request.description())));
        return SuiteResponse.from(suite, 0);
    }

    @Transactional(readOnly = true)
    public List<SuiteResponse> listSuites() {
        return suiteRepository.findAll(Sort.by("name")).stream()
                .map(suite -> SuiteResponse.from(suite, caseRepository.countBySuiteId(suite.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public SuiteResponse getSuite(UUID suiteId) {
        TestSuite suite = requireSuite(suiteId);
        return SuiteResponse.from(suite, caseRepository.countBySuiteId(suiteId));
    }

    @Transactional
    public void deleteSuite(UUID suiteId) {
        suiteRepository.delete(requireSuite(suiteId)); // cases and facts go via ON DELETE CASCADE
    }

    // ---------------- cases ----------------

    @Transactional
    public CaseResponse addCase(UUID suiteId, CaseRequest request) {
        TestSuite suite = requireSuite(suiteId);
        if (caseRepository.existsBySuiteIdAndCaseKey(suiteId, request.caseKey())) {
            throw new ApiExceptions.Conflict("Case key '" + request.caseKey() + "' already exists in this suite");
        }
        TestCase testCase = new TestCase(suite, request.caseKey());
        applyRequest(testCase, request);
        caseRepository.save(testCase);
        suite.bumpDatasetVersion();
        caseRepository.flush();
        return CaseResponse.from(testCase);
    }

    @Transactional(readOnly = true)
    public List<CaseResponse> listCases(UUID suiteId) {
        requireSuite(suiteId);
        return caseRepository.findBySuiteIdOrderByCaseKeyAsc(suiteId).stream().map(CaseResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CaseResponse getCase(UUID suiteId, UUID caseId) {
        return CaseResponse.from(requireCase(suiteId, caseId));
    }

    @Transactional
    public CaseResponse updateCase(UUID suiteId, UUID caseId, CaseRequest request) {
        TestCase testCase = requireCase(suiteId, caseId);
        boolean keyChanged = !testCase.getCaseKey().equals(request.caseKey());
        if (keyChanged && caseRepository.existsBySuiteIdAndCaseKey(suiteId, request.caseKey())) {
            throw new ApiExceptions.Conflict("Case key '" + request.caseKey() + "' already exists in this suite");
        }
        testCase.changeKey(request.caseKey());
        applyRequest(testCase, request);
        testCase.getSuite().bumpDatasetVersion();
        caseRepository.flush();
        return CaseResponse.from(testCase);
    }

    @Transactional
    public void deleteCase(UUID suiteId, UUID caseId) {
        TestCase testCase = requireCase(suiteId, caseId);
        testCase.getSuite().bumpDatasetVersion();
        caseRepository.delete(testCase);
    }

    // ---------------- helpers ----------------

    private void applyRequest(TestCase testCase, CaseRequest request) {
        List<String> facts = request.expectedFacts() == null
                ? List.of()
                : request.expectedFacts().stream().map(String::strip).toList();
        if (request.expectedOutcome() == ExpectedOutcome.ANSWERED && facts.isEmpty()) {
            throw new ApiExceptions.BusinessRule(
                    "A case expecting an ANSWERED outcome needs at least one expected fact to check");
        }
        testCase.apply(request.question().strip(), blankToNull(request.expectedAnswer()), facts,
                request.expectedOutcome(), request.category(), request.enabled() == null || request.enabled());
    }

    private TestSuite requireSuite(UUID suiteId) {
        return suiteRepository.findById(suiteId)
                .orElseThrow(() -> new ApiExceptions.NotFound("Suite", suiteId));
    }

    private TestCase requireCase(UUID suiteId, UUID caseId) {
        return caseRepository.findByIdAndSuiteId(caseId, suiteId)
                .orElseThrow(() -> new ApiExceptions.NotFound("Test case", caseId));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}