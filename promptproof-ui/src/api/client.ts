import type { ProblemDetail, Result, Run, StartRunRequest, Suite } from "./types";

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

async function readProblem(response: Response): Promise<ProblemDetail | null> {
  try {
    return (await response.json()) as ProblemDetail;
  } catch {
    return null;
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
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
        ? `PromptProof backend is unavailable (HTTP ${response.status}). Is it running on port 8080?`
        : `Request failed with HTTP ${response.status}`;
    throw new ApiError(response.status, problem?.detail ?? fallback, problem);
  }
  return (await response.json()) as T;
}

export const api = {
  listSuites: () => request<Suite[]>("/api/v1/suites"),
  listRuns: () => request<Run[]>("/api/v1/runs"),
  getRun: (runId: string) => request<Run>(`/api/v1/runs/${runId}`),
  getResults: (runId: string) => request<Result[]>(`/api/v1/runs/${runId}/results`),
  startRun: (body: StartRunRequest) =>
    request<Run>("/api/v1/runs", { method: "POST", body: JSON.stringify(body) }),
};