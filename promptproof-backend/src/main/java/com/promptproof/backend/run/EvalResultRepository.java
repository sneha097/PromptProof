package com.promptproof.backend.run;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EvalResultRepository extends JpaRepository<EvalResult, UUID> {

    List<EvalResult> findByRunIdOrderByCaseKeyAsc(UUID runId);
}