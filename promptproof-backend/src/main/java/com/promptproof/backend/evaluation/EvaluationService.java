package com.promptproof.backend.evaluation;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EvaluationService {

    private final List<Evaluator> evaluators;

    /** Spring injects every Evaluator bean, sorted by @Order. */
    public EvaluationService(List<Evaluator> evaluators) {
        this.evaluators = List.copyOf(evaluators);
    }

    public List<Evaluator.Check> evaluate(Evaluator.Input input) {
        return evaluators.stream()
                .filter(evaluator -> evaluator.appliesTo(input))
                .map(evaluator -> evaluator.evaluate(input))
                .toList();
    }
}