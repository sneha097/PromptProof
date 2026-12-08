import type { Page, Route } from "@playwright/test";
import type { Feedback, Result, Run, Suite, TestCase } from "../src/api/types";

/** Answers a stubbed request with JSON. */
export function json(route: Route, body: unknown, status = 200) {
  return route.fulfill({ status, contentType: "application/json", body: JSON.stringify(body) });
}

export const SUITE: Suite = {
  id: "suite-1",
  name: "HR Policy Regression",
  description: "Ground-truth questions for HR Assist.",
  datasetVersion: 16,
  caseCount: 15,
  createdAt: "2026-11-30T10:00:00Z",
  updatedAt: "2026-12-01T10:00:00Z",
};

export function makeRun(overrides: Partial<Run> = {}): Run {
  return {
    id: "run-1",
    suiteId: SUITE.id,
    suiteName: SUITE.name,
    datasetVersion: 16,
    label: "baseline",
    targetUrl: "http://localhost:8081",
    status: "COMPLETED",
    totalCases: 15,
    completedCases: 15,
    passedCases: 13,
    failedCases: 2,
    errorCases: 0,
    passRate: 86.7,
    errorMessage: null,
    createdAt: "2026-12-01T17:39:00Z",
    startedAt: "2026-12-01T17:39:01Z",
    finishedAt: "2026-12-01T17:44:16Z",
    durationMs: 315_000,
    incident: false,
    ...overrides,
  };
}

export function makeResult(overrides: Partial<Result> = {}): Result {
  return {
    id: "result-1",
    testCaseId: "case-1",
    caseKey: "TC-001",
    category: "FACTUAL",
    question: "How many annual leave days do I get?",
    expectedOutcome: "ANSWERED",
    expectedFacts: ["24 days"],
    status: "PASSED",
    score: 1,
    actualOutcome: "ANSWERED",
    answer: "You get 24 days of paid annual leave per calendar year. (Source: Leave Policy)",
    model: "gemini-3.1-flash-lite",
    retrievedChunks: 2,
    latencyMs: 1900,
    assistantLatencyMs: 1750,
    errorMessage: null,
    checks: [
      { evaluator: "outcome_match", passed: true, score: 1, reason: "Outcome was ANSWERED as expected", advisory: false },
      { evaluator: "factual_accuracy", passed: true, score: 1, reason: "Found all 1 expected fact(s)", advisory: false },
    ],
    createdAt: "2026-12-01T17:39:05Z",
    ...overrides,
  };
}

export function makeCase(overrides: Partial<TestCase> = {}): TestCase {
  return {
    id: "case-1",
    suiteId: SUITE.id,
    caseKey: "TC-001",
    question: "How many annual leave days do I get?",
    expectedAnswer: "24 days of paid annual leave per calendar year.",
    expectedFacts: ["24 days"],
    expectedOutcome: "ANSWERED",
    category: "FACTUAL",
    enabled: true,
    createdAt: "2026-11-30T10:00:00Z",
    updatedAt: "2026-11-30T10:00:00Z",
    ...overrides,
  };
}

export function makeFeedback(overrides: Partial<Feedback> = {}): Feedback {
  return {
    id: "fb-1",
    question: "When do I need a medical certificate for sick leave?",
    answer: "You need a medical certificate for any sick leave.",
    outcome: "ANSWERED",
    rating: "DOWN",
    comment: "Wrong rule: only after 2 consecutive working days",
    model: "gemini-3.1-flash-lite",
    sources: ["Leave Policy#2"],
    status: "NEW",
    createdAt: "2026-12-07T13:00:00Z",
    convertedCaseId: null,
    reviewedAt: null,
    ...overrides,
  };
}

/** A complete Server-Sent Events body, exactly as HR Assist's streaming endpoint writes it. */
export function sse(events: Array<[name: string, data: unknown]>): string {
  return events.map(([name, data]) => `event:${name}\ndata:${JSON.stringify(data)}\n\n`).join("");
}

/**
 * Baseline stubs every page needs. Playwright runs the MOST RECENTLY registered matching route first,
 * so tests register their own routes after this to override any of them.
 */
export async function mockApi(page: Page) {
  // Registered first, so it only answers requests nothing else matched: an unmocked call fails loudly.
  await page.route("**/api/**", (route) =>
    json(
      route,
      {
        title: "Unmocked request",
        status: 500,
        detail: `Unmocked request: ${route.request().method()} ${new URL(route.request().url()).pathname}`,
      },
      500,
    ),
  );
  await page.route("**/actuator/health", (route) => json(route, { status: "UP" }));
  await page.route("**/api/v1/feedback", (route) => json(route, []));
  await page.route("**/api/v1/suites", (route) => json(route, [SUITE]));
  await page.route("**/api/v1/runs", (route) => json(route, []));
}