import type {
  ChatResponse,
  Comparison,
  Feedback,
  FeedbackRequest,
  ProblemDetail,
  Result,
  Run,
  StartRunRequest,
  Suite,
  Calibration,
  JudgeStatus,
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
    response = await fetch(path, {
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
  // PromptProof
  listSuites: () => request<Suite[]>(PROMPTPROOF, "/api/v1/suites"),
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
  sendFeedback: (body: FeedbackRequest) =>
    request<Feedback>(PROMPTPROOF, "/api/v1/feedback", { method: "POST", body: JSON.stringify(body) }),
  listFeedback: () => request<Feedback[]>(PROMPTPROOF, "/api/v1/feedback"),
  judgeStatus: () => request<JudgeStatus>(PROMPTPROOF, "/api/v1/judge/status"),
  listCalibrations: () => request<Calibration[]>(PROMPTPROOF, "/api/v1/judge/calibrations"),
  // HR Assist, through the Vite proxy
  ask: (question: string) =>
    request<ChatResponse>(HR_ASSIST, "/hr-assist/api/v1/chat", {
      method: "POST",
      body: JSON.stringify({ question }),
    }),
};


/** Asks HR Assist and measures the full browser-side round trip (network + proxy + server). */
export async function askWithTiming(question: string): Promise<{ response: ChatResponse; roundTripMs: number }> {
  const started = performance.now();
  const response = await api.ask(question);
  return { response, roundTripMs: Math.round(performance.now() - started) };
}