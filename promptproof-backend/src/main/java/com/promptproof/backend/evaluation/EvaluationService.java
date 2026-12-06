package com.promptproof.backend.evaluation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class EvaluationService {

    private static final Logger log = LoggerFactory.getLogger(EvaluationService.class);

    private final List<Evaluator> evaluators;

    /** Spring injects every Evaluator bean, sorted by @Order. */
    public EvaluationService(List<Evaluator> evaluators) {
        this.evaluators = List.copyOf(evaluators);
    }

    public List<Evaluator.Check> evaluate(Evaluator.Input input) {
        List<Evaluator.Check> checks = new ArrayList<>();
        Set<String> superseded = new HashSet<>();

        for (Evaluator evaluator : evaluators) {
            if (!evaluator.appliesTo(input)) {
                continue;
            }
            try {
                Evaluator.Check check = evaluator.evaluate(input);
                checks.add(check);
                if (!check.advisory()) {
                    superseded.addAll(evaluator.supersedes());
                }
            } catch (EvaluatorUnavailableException e) {
                // Degrade gracefully: the other evaluators still decide. Bugs (other exceptions) still surface.
                log.warn("Evaluator {} skipped: {}", evaluator.name(), e.getMessage());
            }
        }

        if (superseded.isEmpty()) {
            return List.copyOf(checks);
        }
        // A decisive evaluator replaces the ones it supersedes: they are kept for transparency, as advisory.
        return checks.stream()
                .map(check -> superseded.contains(check.evaluator()) && !check.advisory()
                        ? new Evaluator.Check(check.evaluator(), check.passed(), check.score(),
                                check.reason() + " (advisory: superseded by a calibrated evaluator)", true)
                        : check)
                .toList();
    }
}