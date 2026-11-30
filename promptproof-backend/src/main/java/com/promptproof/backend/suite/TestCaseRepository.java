package com.promptproof.backend.suite;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TestCaseRepository extends JpaRepository<TestCase, UUID> {

    List<TestCase> findBySuiteIdOrderByCaseKeyAsc(UUID suiteId);

    Optional<TestCase> findByIdAndSuiteId(UUID id, UUID suiteId);

    boolean existsBySuiteIdAndCaseKey(UUID suiteId, String caseKey);

    long countBySuiteId(UUID suiteId);
}