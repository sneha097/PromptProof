// Mirrors the backend DTOs exactly. A renamed field becomes a compile error, not a blank screen.

export type RunStatus = "QUEUED" | "RUNNING" | "COMPLETED" | "FAILED";
export type ResultStatus = "PASSED" | "FAILED" | "ERROR";
export type ExpectedOutcome = "ANSWERED" | "NO_RELEVANT_CONTEXT" | "BLOCKED";
export type CaseCategory = "FACTUAL" | "OUT_OF_SCOPE" | "SECURITY" | "AMBIGUOUS";

export interface Suite {
  id: string;
  name: string;
  description: string | null;
  datasetVersion: number;
  caseCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface StartRunRequest {
  suiteId: string;
  label?: string;
}

export interface Run {
  id: string;
  suiteId: string;
  suiteName: string;
  datasetVersion: number;
  label: string | null;
  targetUrl: string;
  status: RunStatus;
  totalCases: number;
  completedCases: number;
  passedCases: number;
  failedCases: number;
  errorCases: number;
  passRate: number | null;
  errorMessage: string | null;
  createdAt: string;
  startedAt: string | null;
  finishedAt: string | null;
  durationMs: number | null;
}

export interface Check {
  evaluator: string;
  passed: boolean;
  score: number;
  reason: string;
}

export interface Result {
  id: string;
  testCaseId: string | null;
  caseKey: string;
  category: CaseCategory;
  question: string;
  expectedOutcome: ExpectedOutcome;
  expectedFacts: string[];
  status: ResultStatus;
  score: number | null;
  actualOutcome: string | null;
  answer: string | null;
  model: string | null;
  retrievedChunks: number | null;
  latencyMs: number | null;
  assistantLatencyMs: number | null;
  errorMessage: string | null;
  checks: Check[];
  createdAt: string;
}

/** RFC 9457 error body, as produced by GlobalExceptionHandler. */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  errors?: Record<string, string>;
}