package com.promptproof.backend.run;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EvalRunRepository extends JpaRepository<EvalRun, UUID> {

    List<EvalRun> findTop50ByOrderByCreatedAtDesc();

    List<EvalRun> findTop50BySuiteIdOrderByCreatedAtDesc(UUID suiteId);

    List<EvalRun> findByStatusIn(Collection<RunStatus> statuses);

    /** The most recent run of the suite with the given status that started before the given moment. */
    Optional<EvalRun> findFirstBySuiteIdAndStatusAndCreatedAtBeforeOrderByCreatedAtDesc(
            UUID suiteId, RunStatus status, Instant createdAt);
}