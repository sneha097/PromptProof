// Mirrors the backend DTOs exactly. A renamed field becomes a compile error, not a blank screen.

// ---------- Shared enums ----------

export type RunStatus = "QUEUED" | "RUNNING" | "COMPLETED" | "FAILED";
export type ResultStatus = "PASSED" | "FAILED" | "ERROR";
export type ExpectedOutcome = "ANSWERED" | "NO_RELEVANT_CONTEXT" | "BLOCKED";
export type CaseCategory = "FACTUAL" | "OUT_OF_SCOPE" | "SECURITY" | "AMBIGUOUS";

// ---------- Suites and test cases ----------

export interface Suite {
  id: string;
  name: string;
  description: string | null;
  datasetVersion: number;
  caseCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface TestCase {
  id: string;
  suiteId: string;
  caseKey: string;
  question: string;
  expectedAnswer: string | null;
  expectedFacts: string[];
  expectedOutcome: ExpectedOutcome;
  category: CaseCategory;
  enabled: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface CaseRequest {
  caseKey: string;
  question: string;
  expectedAnswer?: string;
  expectedFacts: string[];
  expectedOutcome: ExpectedOutcome;
  category: CaseCategory;
  enabled?: boolean;
}

// ---------- Runs and results ----------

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
  incident: boolean;
}

export interface Check {
  evaluator: string;
  passed: boolean;
  score: number;
  reason: string;
  advisory: boolean;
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

// ---------- Run comparison ----------

export type ChangeType =
  | "REGRESSION"
  | "FIX"
  | "STILL_FAILING"
  | "STILL_PASSING"
  | "INCONCLUSIVE"
  | "ADDED"
  | "REMOVED";

export type Verdict = "REGRESSED" | "IMPROVED" | "UNCHANGED";

export interface CaseDiff {
  caseKey: string;
  category: CaseCategory;
  question: string;
  baselineStatus: ResultStatus | null;
  currentStatus: ResultStatus | null;
  baselineScore: number | null;
  currentScore: number | null;
  change: ChangeType;
  currentReason: string | null;
}

export interface Comparison {
  baseline: Run;
  current: Run;
  datasetChanged: boolean;
  passRateDelta: number | null;
  verdict: Verdict;
  counts: Record<ChangeType, number>;
  cases: CaseDiff[];
}

// ---------- Errors ----------

/** RFC 9457 error body, as produced by GlobalExceptionHandler. */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  errors?: Record<string, string>;
}

// ---------- HR Assist chat (the system under test) ----------

export type AnswerOutcome = "ANSWERED" | "NO_RELEVANT_CONTEXT" | "BLOCKED";

export interface ChatSource {
  document: string;
  chunkIndex: number;
  similarity: number;
  content: string;
}

export interface ChatMetadata {
  model: string | null;
  latencyMs: number;
  retrievedChunks: number;
  promptTokens: number | null;
  completionTokens: number | null;
  outcome: AnswerOutcome;
}

export interface ChatResponse {
  answer: string;
  sources: ChatSource[];
  metadata: ChatMetadata;
}

// ---------- HR Assist streaming (SSE) ----------

export interface StreamTimings {
  embeddingMs: number;
  searchMs: number;
  timeToFirstTokenMs: number | null;
  generationMs: number | null;
  totalMs: number;
}

export interface StreamMeta {
  sources: ChatSource[];
  retrievedChunks: number;
  embeddingMs: number;
  searchMs: number;
  promptVersion: string;
}

export interface StreamDone {
  answer: string;
  outcome: AnswerOutcome;
  model: string | null;
  promptTokens: number | null;
  completionTokens: number | null;
  timings: StreamTimings;
  promptVersion: string;
}

/** One question/answer exchange on the Assistant page. */
export interface ChatTurn {
  id: string;
  question: string;
  state: "pending" | "streaming" | "done" | "error";
  streamedText?: string;
  sources?: ChatSource[];
  response?: ChatResponse;
  roundTripMs?: number;
  timings?: StreamTimings;
  promptVersion?: string;
  error?: string;
}

// ---------- Feedback and review queue ----------

export type Rating = "UP" | "DOWN";

export interface FeedbackRequest {
  question: string;
  answer: string | null;
  outcome: string | null;
  rating: Rating;
  comment?: string;
  model?: string | null;
  sources: string[];
}

export interface Feedback {
  id: string;
  question: string;
  answer: string | null;
  outcome: string | null;
  rating: Rating;
  comment: string | null;
  model: string | null;
  sources: string[];
  status: "NEW" | "CONVERTED" | "DISMISSED";
  createdAt: string;
  convertedCaseId: string | null;
  reviewedAt: string | null;
}

export interface ConvertFeedbackRequest {
  suiteId: string;
  testCase: CaseRequest;
}

// ---------- LLM judge ----------

export type JudgeLabel = "CORRECT" | "PARTIALLY_CORRECT" | "INCORRECT";

export interface CalibrationSummary {
  id: string;
  passFailAgreement: number | null;
  exactAgreement: number | null;
  gradedItems: number;
  totalItems: number;
  trusted: boolean;
  createdAt: string;
}

export interface JudgeStatus {
  configured: boolean;
  model: string;
  promptVersion: string;
  decisiveRequested: boolean;
  decisive: boolean;
  minAgreement: number;
  latestCalibration: CalibrationSummary | null;
}

export interface CalibrationItem {
  key: string;
  question: string;
  referenceAnswer: string;
  assistantAnswer: string;
  humanLabel: JudgeLabel;
  judgeLabel: JudgeLabel | null;
  judgeScore: number | null;
  reasoning: string | null;
  error: string | null;
  exactMatch: boolean;
  passFailMatch: boolean;
}

export interface Calibration {
  id: string;
  judgeModel: string;
  promptVersion: string;
  totalItems: number;
  gradedItems: number;
  exactAgreement: number | null;
  passFailAgreement: number | null;
  falsePasses: number;
  falseFails: number;
  minAgreement: number;
  trusted: boolean;
  confusion: Record<string, Record<string, number>>;
  items: CalibrationItem[];
  createdAt: string;
}