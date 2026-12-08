import { expect, test } from "@playwright/test";
import { json, makeCase, makeFeedback, mockApi } from "./fixtures";

test.beforeEach(async ({ page }) => {
  await mockApi(page);
  await page.route("**/api/v1/suites/*/cases", (route) => json(route, [makeCase()]));
  await page.route("**/api/v1/judge/status", (route) =>
    json(route, {
      configured: false,
      model: "gemini-3.1-flash-lite",
      promptVersion: "judge-v1",
      decisiveRequested: true,
      decisive: false,
      minAgreement: 0.85,
      latestCalibration: null,
    }),
  );
  await page.route("**/api/v1/judge/calibrations", (route) => json(route, []));
});

test("every sidebar link opens its page, and both services report online", async ({ page }) => {
  await page.goto("/");

  const pages: Array<[link: RegExp, heading: string]> = [
    [/Test suites/, "Test suites"],
    [/Review queue/, "Review queue"],
    [/Judge/, "LLM judge"],
    [/HR Assist/, "HR Assist"],
    [/Overview/, "Quality overview"],
  ];
  for (const [link, heading] of pages) {
    await page.getByRole("link", { name: link }).click();
    await expect(page.getByRole("heading", { name: heading, level: 1 })).toBeVisible();
  }

  await expect(page.getByText("online")).toHaveCount(2);
});

test("the review badge counts only new thumbs-down feedback", async ({ page }) => {
  await page.route("**/api/v1/feedback", (route) =>
    json(route, [
      makeFeedback({ id: "a" }),
      makeFeedback({ id: "b" }),
      makeFeedback({ id: "c", rating: "UP" }),
      makeFeedback({ id: "d", status: "CONVERTED" }),
    ]),
  );

  await page.goto("/");

  await expect(page.getByRole("link", { name: /Review queue/ })).toContainText("2");
});