package com.promptproof.backend.run;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EvalRunRepository extends JpaRepository<EvalRun, UUID> {

    List<EvalRun> findTop50ByOrderByCreatedAtDesc();

    List<EvalRun> findTop50BySuiteIdOrderByCreatedAtDesc(UUID suiteId);

    List<EvalRun> findByStatusIn(Collection<RunStatus> statuses);
}