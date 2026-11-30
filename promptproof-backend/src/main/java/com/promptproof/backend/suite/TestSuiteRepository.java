package com.promptproof.backend.suite;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TestSuiteRepository extends JpaRepository<TestSuite, UUID> {

    boolean existsByNameIgnoreCase(String name);
}