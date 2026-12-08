import type {
  Calibration,
  ChatResponse,
  Comparison,
  ConvertFeedbackRequest,
  Feedback,
  FeedbackRequest,
  JudgeStatus,
  ProblemDetail,
  Result,
  Run,
  StartRunRequest,
  StreamDone,
  StreamMeta,
  Suite,
  TestCase,
} from "./types";

/** Every failed call becomes an ApiError carrying the backend's ProblemDetail message. */
export class ApiError extends Error {
  readonly status: number;
  readonly problem: ProblemDetail | null;

  constructor(status: number, message: string, problem: ProblemDetail | null = null) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.problem = problem;
  }
}

const PROMPTPROOF = "PromptProof backend (port 8080)";
const HR_ASSIST = "HR Assist (port 8081)";

/**
 * Where the services live. In development these are empty / "/hr-assist" and the Vite proxy forwards.
 * In production they are set at BUILD time (VITE_ variables end up in public JavaScript: never secrets).
 */
const PROMPTPROOF_BASE: string = import.meta.env.VITE_PROMPTPROOF_URL ?? "";
const HR_ASSIST_BASE: string = import.meta.env.VITE_HR_ASSIST_URL ?? "/hr-assist";

export const healthUrls = {
  promptProof: `${PROMPTPROOF_BASE}/actuator/health`,
  hrAssist: `${HR_ASSIST_BASE}/actuator/health`,
};

async function readProblem(response: Response): Promise<ProblemDetail | null> {
  try {
    return (await response.json()) as ProblemDetail;
  } catch {
    return null;
  }
}

/** `service` names who to blame when the proxy cannot reach the target. */
async function request<T>(service: string, path: string, init: RequestInit = {}): Promise<T> {
  let response: Response;
  try {
        // PromptProof paths start with /api/; HR Assist paths are already absolute (HR_ASSIST_BASE).
    response = await fetch(path.startsWith("/api/") ? PROMPTPROOF_BASE + path : path, {
      ...init,
      headers: init.body
        ? { Accept: "application/json", "Content-Type": "application/json" }
        : { Accept: "application/json" },
    });
  } catch {
    throw new ApiError(0, "Cannot reach the dashboard server.");
  }

  if (!response.ok) {
    const problem = await readProblem(response);
    const fallback =
      response.status >= 500 && !problem
        ? `${service} is unavailable (HTTP ${response.status}). Is it running?`
        : `Request failed with HTTP ${response.status}`;
    throw new ApiError(response.status, problem?.detail ?? fallback, problem);
  }
  return (await response.json()) as T;
}

export const api = {
  // ---- Suites and test cases ----
  listSuites: () => request<Suite[]>(PROMPTPROOF, "/api/v1/suites"),
  listCases: (suiteId: string) => request<TestCase[]>(PROMPTPROOF, `/api/v1/suites/${suiteId}/cases`),

  // ---- Runs ----
  listRuns: () => request<Run[]>(PROMPTPROOF, "/api/v1/runs"),
  getRun: (runId: string) => request<Run>(PROMPTPROOF, `/api/v1/runs/${runId}`),
  getResults: (runId: string) => request<Result[]>(PROMPTPROOF, `/api/v1/runs/${runId}/results`),
  compareRuns: (runId: string, baselineId?: string) =>
    request<Comparison>(
      PROMPTPROOF,
      `/api/v1/runs/${runId}/comparison${baselineId ? `?baseline=${encodeURIComponent(baselineId)}` : ""}`,
    ),
  startRun: (body: StartRunRequest) =>
    request<Run>(PROMPTPROOF, "/api/v1/runs", { method: "POST", body: JSON.stringify(body) }),

  // ---- Feedback and review queue ----
  sendFeedback: (body: FeedbackRequest) =>
    request<Feedback>(PROMPTPROOF, "/api/v1/feedback", { method: "POST", body: JSON.stringify(body) }),
  listFeedback: () => request<Feedback[]>(PROMPTPROOF, "/api/v1/feedback"),
  dismissFeedback: (id: string) =>
    request<Feedback>(PROMPTPROOF, `/api/v1/feedback/${id}/dismiss`, { method: "POST" }),
  convertFeedback: (id: string, body: ConvertFeedbackRequest) =>
    request<Feedback>(PROMPTPROOF, `/api/v1/feedback/${id}/convert`, { method: "POST", body: JSON.stringify(body) }),

  // ---- LLM judge ----
  judgeStatus: () => request<JudgeStatus>(PROMPTPROOF, "/api/v1/judge/status"),
  listCalibrations: () => request<Calibration[]>(PROMPTPROOF, "/api/v1/judge/calibrations"),

  // ---- HR Assist (the system under test), through the Vite proxy ----
  ask: (question: string) =>
    request<ChatResponse>(HR_ASSIST, `${HR_ASSIST_BASE}/api/v1/chat`, {      method: "POST",
      body: JSON.stringify({ question }),
    }),
};

/** Asks HR Assist (non-streaming) and measures the full browser-side round trip. */
export async function askWithTiming(question: string): Promise<{ response: ChatResponse; roundTripMs: number }> {
  const started = performance.now();
  const response = await api.ask(question);
  return { response, roundTripMs: Math.round(performance.now() - started) };
}

// ---------- Streaming (Server-Sent Events over fetch) ----------

export interface StreamHandlers {
  onMeta: (meta: StreamMeta) => void;
  onToken: (text: string) => void;
}

/** Splits one SSE block ("event: x\ndata: {...}") into its name and data. */
function parseEvent(block: string): { name: string; data: string } | null {
  let name = "message";
  const data: string[] = [];
  for (const line of block.split("\n")) {
    if (line.startsWith("event:")) name = line.slice(6).trim();
    else if (line.startsWith("data:")) data.push(line.slice(5).replace(/^ /, ""));
  }
  return data.length > 0 ? { name, data: data.join("\n") } : null;
}

/**
 * Asks HR Assist through its streaming endpoint. Calls onMeta once and onToken for each piece of text,
 * and resolves with the final "done" event. Abort with the signal to stop.
 * Uses fetch (not EventSource) because EventSource cannot send a POST body.
 */
export async function streamChat(
  question: string,
  handlers: StreamHandlers,
  signal?: AbortSignal,
): Promise<{ done: StreamDone; roundTripMs: number }> {
  const started = performance.now();
  const stopped = () => new ApiError(0, "Stopped.");

  let response: Response;
  try {
        response = await fetch(`${HR_ASSIST_BASE}/api/v1/chat/stream`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Accept: "text/event-stream, application/problem+json" },
      body: JSON.stringify({ question }),
      signal,
    });
  } catch {
    throw signal?.aborted ? stopped() : new ApiError(0, "Cannot reach the dashboard server.");
  }

  // Errors before the stream starts (validation, too busy, HR Assist down) are normal HTTP errors.
  if (!response.ok || !response.body) {
    const problem = await readProblem(response);
    const fallback = `${HR_ASSIST} is unavailable (HTTP ${response.status}). Is it running?`;
    throw new ApiError(response.status, problem?.detail ?? fallback, problem);
  }

  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
  let buffer = "";
  let done: StreamDone | null = null;

  try {
    for (;;) {
      const chunk = await reader.read();
      if (chunk.done) break;
      buffer += chunk.value.replace(/\r\n/g, "\n");

      // Events are separated by a blank line; a network chunk may hold several events, or half of one.
      let boundary = buffer.indexOf("\n\n");
      while (boundary >= 0) {
        const event = parseEvent(buffer.slice(0, boundary));
        buffer = buffer.slice(boundary + 2);
        boundary = buffer.indexOf("\n\n");
        if (!event) continue;

        if (event.name === "meta") handlers.onMeta(JSON.parse(event.data) as StreamMeta);
        else if (event.name === "token") handlers.onToken((JSON.parse(event.data) as { text: string }).text);
        else if (event.name === "done") done = JSON.parse(event.data) as StreamDone;
        else if (event.name === "failure") {
          // Errors after the stream started arrive as an event: the HTTP status was already 200.
          const failure = JSON.parse(event.data) as { status: number; message: string };
          throw new ApiError(failure.status, failure.message);
        }
      }
    }
  } catch (error) {
    if (signal?.aborted) throw stopped();
    throw error;
  }

  if (!done) throw new ApiError(0, "The answer stream ended unexpectedly.");
  return { done, roundTripMs: Math.round(performance.now() - started) };
}