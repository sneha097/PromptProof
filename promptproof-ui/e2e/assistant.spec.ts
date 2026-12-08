import { expect, test } from "@playwright/test";
import { json, mockApi, sse } from "./fixtures";

const LEAVE_SOURCE = {
  document: "Leave Policy",
  chunkIndex: 0,
  similarity: 0.82,
  content: "Employees get 24 days of paid annual leave per calendar year.",
};

const ANSWERED_STREAM = sse([
  ["meta", { sources: [LEAVE_SOURCE], retrievedChunks: 1, embeddingMs: 120, searchMs: 15, promptVersion: "hr-prompt-v1" }],
  ["token", { text: "You get 24 days of paid " }],
  ["token", { text: "annual leave per calendar year. (Source: Leave Policy)" }],
  [
    "done",
    {
      answer: "You get 24 days of paid annual leave per calendar year. (Source: Leave Policy)",
      outcome: "ANSWERED",
      model: "gemini-3.1-flash-lite",
      promptTokens: 812,
      completionTokens: 21,
      timings: { embeddingMs: 120, searchMs: 15, timeToFirstTokenMs: 640, generationMs: 1100, totalMs: 1240 },
      promptVersion: "hr-prompt-v1",
    },
  ],
]);

async function streamReplies(page: import("@playwright/test").Page, body: string) {
  const questions: string[] = [];
  await page.route("**/hr-assist/api/v1/chat/stream", (route) => {
    questions.push((route.request().postDataJSON() as { question: string }).question);
    return route.fulfill({ status: 200, contentType: "text/event-stream", body });
  });
  return questions;
}

test.beforeEach(async ({ page }) => {
  await mockApi(page);
});

test("a streamed answer shows its text, sources, timing waterfall and prompt version", async ({ page }) => {
  const questions = await streamReplies(page, ANSWERED_STREAM);
  await page.goto("/assistant");

  await page.getByRole("button", { name: "How many annual leave days do I get?" }).click();

  await expect(page.getByText("You get 24 days of paid annual leave per calendar year. (Source: Leave Policy)")).toBeVisible();
  expect(questions).toEqual(["How many annual leave days do I get?"]);
  await expect(page.getByText("Timing waterfall")).toBeVisible();
  await expect(page.getByText("hr-prompt-v1")).toBeVisible();
  await expect(page.getByText("gemini-3.1-flash-lite")).toBeVisible();
  await expect(page.getByText(/first token 640 ms/)).toBeVisible();
});

test("a refusal shows that the model was never called", async ({ page }) => {
  await streamReplies(
    page,
    sse([
      ["meta", { sources: [], retrievedChunks: 0, embeddingMs: 110, searchMs: 12, promptVersion: "hr-prompt-v1" }],
      ["token", { text: "I don't have information about that in the HR policies. Please contact HR for help." }],
      [
        "done",
        {
          answer: "I don't have information about that in the HR policies. Please contact HR for help.",
          outcome: "NO_RELEVANT_CONTEXT",
          model: null,
          promptTokens: null,
          completionTokens: null,
          timings: { embeddingMs: 110, searchMs: 12, timeToFirstTokenMs: null, generationMs: null, totalMs: 125 },
          promptVersion: "hr-prompt-v1",
        },
      ],
    ]),
  );
  await page.goto("/assistant");

  await page.getByRole("button", { name: "What is the capital of France?" }).click();

  await expect(page.getByText("No matching policy found")).toBeVisible();
  await expect(page.getByText("not called")).toBeVisible();
  await expect(page.getByText("skipped", { exact: true })).toHaveCount(2); // wait-for-token and stream rows
});

test("a failure during the stream is shown to the user", async ({ page }) => {
  await streamReplies(
    page,
    sse([
      ["meta", { sources: [LEAVE_SOURCE], retrievedChunks: 1, embeddingMs: 120, searchMs: 15, promptVersion: "hr-prompt-v1" }],
      ["failure", { status: 503, message: "The AI provider is rate limiting requests. Please try again shortly." }],
    ]),
  );
  await page.goto("/assistant");

  await page.getByRole("button", { name: "How many annual leave days do I get?" }).click();

  await expect(page.getByText("The AI provider is rate limiting requests. Please try again shortly.")).toBeVisible();
});

test("thumbs-down sends the answer, comment and cited sources for review", async ({ page }) => {
  await streamReplies(page, ANSWERED_STREAM);
  const sent: unknown[] = [];
  await page.route("**/api/v1/feedback", (route) => {
    if (route.request().method() !== "POST") return json(route, []);
    sent.push(route.request().postDataJSON());
    return json(route, { id: "fb-new", status: "NEW" }, 201);
  });
  await page.goto("/assistant");

  await page.getByRole("button", { name: "How many annual leave days do I get?" }).click();
  await page.getByTitle("Not helpful").click();
  await page.getByPlaceholder("What was wrong? (optional)").fill("Should mention casual leave too");
  await page.getByPlaceholder("What was wrong? (optional)").press("Enter");

  await expect(page.getByText("Saved for review. It can become a regression test.")).toBeVisible();
  expect(sent[0]).toMatchObject({
    question: "How many annual leave days do I get?",
    rating: "DOWN",
    comment: "Should mention casual leave too",
    outcome: "ANSWERED",
    sources: ["Leave Policy#0"],
  });
});