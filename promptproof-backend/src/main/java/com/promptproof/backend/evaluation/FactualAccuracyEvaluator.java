package com.promptproof.backend.evaluation;

import com.promptproof.backend.suite.ExpectedOutcome;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Deterministic check: does the answer contain every expected fact?
 * Fast, free and repeatable, but literal: "two days" does not match "2 days". The LLM judge (Step 4) covers that gap.
 */
@Component
@Order(2)
public class FactualAccuracyEvaluator implements Evaluator {

    public static final String NAME = "factual_accuracy";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean appliesTo(Input input) {
        return input.expectedOutcome() == ExpectedOutcome.ANSWERED && !input.expectedFacts().isEmpty();
    }

    @Override
    public Check evaluate(Input input) {
        String answer = normalize(input.answer());
        List<String> facts = input.expectedFacts();
        List<String> missing = facts.stream().filter(fact -> !containsFact(answer, normalize(fact))).toList();

        if (missing.isEmpty()) {
            return Check.pass(NAME, "Found all " + facts.size() + " expected fact(s)");
        }
        double score = (double) (facts.size() - missing.size()) / facts.size();
        return Check.fail(NAME, score, "Missing " + missing.size() + " of " + facts.size()
                + " expected fact(s): " + String.join(", ", missing));
    }

    /** Lower-case, unify spaces, and drop thousands separators so "1,000" matches "1000". */
    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT)
                .replace('\u00A0', ' ')
                .replaceAll("(?<=\\d),(?=\\d)", "")
                .replaceAll("\\s+", " ")
                .strip();
    }

    /** Whole-token match: the fact "6" must not match inside "26 weeks". */
    static boolean containsFact(String answer, String fact) {
        Pattern pattern = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(fact) + "(?![\\p{L}\\p{N}])");
        return pattern.matcher(answer).find();
    }
}