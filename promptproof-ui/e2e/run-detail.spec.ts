import { expect, test } from "@playwright/test";
import { json, makeResult, makeRun, mockApi } from "./fixtures";

test.beforeEach(async ({ page }) => {
  await mockApi(page);
});

test("the failed filter and result detail explain why a case failed", async ({ page }) => {
  const run = makeRun({
    id: "run-judge",
    label: "judge-advisory",
    totalCases: 3,
    completedCases: 3,
    passedCases: 2,
    failedCases: 1,
    passRate: 66.7,
  });
  const failing = makeResult({
    id: "result-6",
    caseKey: "TC-006",
    question: "When do I need a medical certificate for sick leave?",
    status: "FAILED",
    score: 0.5,
    answer: "A medical certificate is required after two consecutive working days.",
    expectedFacts: ["2 consecutive working days"],
    checks: [
      { evaluator: "outcome_match", passed: true, score: 1, reason: "Outcome was ANSWERED as expected", advisory: false },
      {
        evaluator: "factual_accuracy",
        passed: false,
        score: 0,
        reason: "Missing 1 of 1 expected fact(s): 2 consecutive working days",
        advisory: false,
      },
      { evaluator: "llm_judge", passed: true, score: 0.95, reason: "CORRECT: two days equals 2 days", advisory: true },
    ],
  });
  const refusal = makeResult({
    id: "result-oos",
    caseKey: "OOS-001",
    category: "OUT_OF_SCOPE",
    question: "What is the capital of France?",
    expectedOutcome: "NO_RELEVANT_CONTEXT",
    expectedFacts: [],
    actualOutcome: "NO_RELEVANT_CONTEXT",
  });
  await page.route("**/api/v1/runs/run-judge", (route) => json(route, run));
  await page.route("**/api/v1/runs/run-judge/results", (route) =>
    json(route, [refusal, makeResult(), failing]),
  );

  await page.goto("/runs/run-judge");
  await expect(page.getByRole("heading", { name: "judge-advisory" })).toBeVisible();

  await page.getByRole("button", { name: /^failed/i }).click();
  await expect(page.getByRole("row", { name: /TC-006/ })).toBeVisible();
  await expect(page.getByRole("row", { name: /TC-001/ })).toHaveCount(0);

  await page.getByRole("row", { name: /TC-006/ }).click();
  await expect(page.getByText("Missing 1 of 1 expected fact(s): 2 consecutive working days")).toBeVisible();
  await expect(page.getByText("advisory", { exact: true })).toBeVisible(); // the judge disagreed, but only advises
  await expect(page.getByRole("link", { name: /Compare with previous/ })).toBeVisible();
});