import { expect, test } from "@playwright/test";
import { json, makeResult, makeRun, mockApi } from "./fixtures";

test.beforeEach(async ({ page }) => {
  await mockApi(page);
});

test("incident runs are tagged and excluded from the latest pass rate", async ({ page }) => {
  const outage = makeRun({
    id: "run-outage",
    label: "quota outage",
    passedCases: 2,
    failedCases: 0,
    errorCases: 13,
    passRate: 13.3,
    incident: true,
    createdAt: "2026-12-03T15:14:00Z",
  });
  const baseline = makeRun({ id: "run-baseline", label: "baseline" });
  await page.route("**/api/v1/runs", (route) => json(route, [outage, baseline])); // newest first, like the API

  await page.goto("/");

  await expect(page.getByRole("heading", { name: "Quality overview" })).toBeVisible();
  // The outage is newer, but says nothing about quality: the KPI must come from the baseline.
  const latestPassRate = page.getByText("Latest pass rate", { exact: true }).locator("xpath=..");
  await expect(latestPassRate).toContainText("86.7%");
  await expect(page.getByRole("row", { name: /quota outage/ })).toContainText("incident");
  await expect(page.getByRole("row", { name: /baseline/ })).not.toContainText("incident");
});

test("clicking a run opens its results", async ({ page }) => {
  const baseline = makeRun({ id: "run-baseline", label: "baseline" });
  await page.route("**/api/v1/runs", (route) => json(route, [baseline]));
  await page.route("**/api/v1/runs/run-baseline", (route) => json(route, baseline));
  await page.route("**/api/v1/runs/run-baseline/results", (route) => json(route, [makeResult()]));

  await page.goto("/");
  await page.getByRole("row", { name: /baseline/ }).click();

  await expect(page).toHaveURL(/\/runs\/run-baseline$/);
  await expect(page.getByRole("heading", { name: "baseline" })).toBeVisible();
  await expect(page.getByRole("row", { name: /TC-001/ })).toBeVisible();
});