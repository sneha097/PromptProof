import { expect, test } from "@playwright/test";
import type { Feedback } from "../src/api/types";
import { json, makeCase, makeFeedback, mockApi } from "./fixtures";

/** A tiny in-memory backend: review actions change state, and refetches see the change. */
async function reviewBackend(page: import("@playwright/test").Page) {
  const state: { feedback: Feedback[]; convertBodies: unknown[] } = {
    feedback: [makeFeedback(), makeFeedback({ id: "fb-up", rating: "UP", question: "Thumbs-up item" })],
    convertBodies: [],
  };

  await page.route("**/api/v1/feedback", (route) => json(route, state.feedback));
  await page.route("**/api/v1/suites/*/cases", (route) => json(route, [makeCase()]));
  await page.route("**/api/v1/feedback/*/convert", (route) => {
    const body = route.request().postDataJSON() as { testCase: { expectedFacts: string[] } };
    state.convertBodies.push(body);
    if (body.testCase.expectedFacts.length === 0) {
      return json(
        route,
        {
          title: "Business rule violated",
          status: 422,
          detail: "A case expecting an ANSWERED outcome needs at least one expected fact to check",
        },
        422,
      );
    }
    state.feedback = state.feedback.map((item) =>
      item.id === "fb-1" ? { ...item, status: "CONVERTED", convertedCaseId: "case-fb-1" } : item,
    );
    return json(route, state.feedback[0]);
  });
  await page.route("**/api/v1/feedback/*/dismiss", (route) => {
    state.feedback = state.feedback.map((item) => (item.id === "fb-1" ? { ...item, status: "DISMISSED" } : item));
    return json(route, state.feedback[0]);
  });
  return state;
}

test.beforeEach(async ({ page }) => {
  await mockApi(page);
});

test("a thumbs-down becomes a regression test, with the backend's business rule shown in the form", async ({ page }) => {
  const backend = await reviewBackend(page);
  await page.goto("/review");

  // Only NEW thumbs-down items are counted and queued; the thumbs-up item is not.
  await expect(page.getByRole("link", { name: /Review queue/ })).toContainText("1");
  await expect(page.getByRole("button", { name: /To review/ })).toContainText("1");

  await page.getByRole("button", { name: "Convert to test case" }).click();
  await expect(page.getByRole("heading", { name: "Convert to a regression test" })).toBeVisible();
  await expect(page.getByLabel("Case key")).toHaveValue("FB-001"); // next free FB-### key in the suite
  await expect(page.getByLabel("Question")).toHaveValue("When do I need a medical certificate for sick leave?");

  await page.getByLabel(/Correct answer/).fill("For sick leave longer than 2 consecutive working days.");
  await page.getByRole("button", { name: "Create test case" }).click();
  await expect(page.getByText("needs at least one expected fact")).toBeVisible(); // the 422, shown in the form

  await page.getByLabel(/Expected facts/).fill("2 consecutive working days");
  await page.getByRole("button", { name: "Create test case" }).click();

  await expect(page.getByRole("heading", { name: "Convert to a regression test" })).toHaveCount(0);
  await expect(page.getByText(/Nothing to review/)).toBeVisible();
  await page.getByRole("button", { name: /Converted/ }).click();
  await expect(page.getByText(/Became a regression test/)).toBeVisible();

  expect(backend.convertBodies.at(-1)).toMatchObject({
    suiteId: "suite-1",
    testCase: { caseKey: "FB-001", expectedFacts: ["2 consecutive working days"], expectedOutcome: "ANSWERED" },
  });
});

test("dismissing removes the item from the queue", async ({ page }) => {
  await reviewBackend(page);
  await page.goto("/review");

  await page.getByRole("button", { name: "Dismiss", exact: true }).click();
  await expect(page.getByText(/Nothing to review/)).toBeVisible();
  await page.getByRole("button", { name: /Dismissed/ }).click();
  await expect(page.getByText("When do I need a medical certificate for sick leave?")).toBeVisible();
});