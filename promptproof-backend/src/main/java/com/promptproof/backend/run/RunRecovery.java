package com.promptproof.backend.run;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Runs live only in this process's worker thread, so any run still QUEUED or RUNNING at startup can never finish.
 * Assumes a single instance; several instances would need a lease or lock instead.
 */
@Component
public class RunRecovery {

    private static final Logger log = LoggerFactory.getLogger(RunRecovery.class);

    private final RunStore runStore;

    public RunRecovery(RunStore runStore) {
        this.runStore = runStore;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void failInterruptedRuns() {
        int count = runStore.failInterruptedRuns();
        if (count > 0) {
            log.warn("Marked {} unfinished run(s) as FAILED after restart", count);
        }
    }
}