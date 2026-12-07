import { useState } from "react";
import { X } from "lucide-react";
import { ApiError } from "../api/client";
import { useCases, useReviewFeedback, useSuites } from "../api/queries";
import type { CaseCategory, ExpectedOutcome, Feedback, TestCase } from "../api/types";
import { prettyEnum } from "../lib/format";

const OUTCOMES: ExpectedOutcome[] = ["ANSWERED", "NO_RELEVANT_CONTEXT", "BLOCKED"];
const CATEGORIES: CaseCategory[] = ["FACTUAL", "AMBIGUOUS", "OUT_OF_SCOPE", "SECURITY"];

/** Next free FB-### key, so cases that came from feedback are recognisable at a glance. */
function nextFeedbackKey(cases: TestCase[] | undefined): string {
  const numbers = (cases ?? [])
    .map((testCase) => /^FB-(\d{3})$/.exec(testCase.caseKey)?.[1])
    .filter((value): value is string => value !== undefined)
    .map(Number);
  const next = (numbers.length > 0 ? Math.max(...numbers) : 0) + 1;
  return `FB-${String(next).padStart(3, "0")}`;
}

const inputClass =
  "w-full rounded-lg border border-line bg-panel-2 px-3 py-2 text-sm outline-none placeholder:text-muted/60 focus:border-accent";

export default function ConvertFeedbackDialog({ feedback, onClose }: { feedback: Feedback; onClose: () => void }) {
  const suites = useSuites();
  const { convert } = useReviewFeedback();
  const [suiteId, setSuiteId] = useState("");
  const selectedSuiteId = suiteId || suites.data?.[0]?.id || "";
  const cases = useCases(selectedSuiteId || undefined);

  const [caseKey, setCaseKey] = useState("");
  const [question, setQuestion] = useState(feedback.question);
  const [expectedAnswer, setExpectedAnswer] = useState("");
  const [facts, setFacts] = useState("");
  const [outcome, setOutcome] = useState<ExpectedOutcome>("ANSWERED");
  const [category, setCategory] = useState<CaseCategory>("FACTUAL");

  const effectiveKey = caseKey || nextFeedbackKey(cases.data);
  const fieldErrors = convert.error instanceof ApiError ? convert.error.problem?.errors : undefined;

  return (
    <div className="fixed inset-0 z-50 grid place-items-center bg-black/60 p-4 backdrop-blur-sm" onClick={onClose}>
      <form
        onClick={(event) => event.stopPropagation()}
        onSubmit={(event) => {
          event.preventDefault();
          convert.mutate(
            {
              id: feedback.id,
              body: {
                suiteId: selectedSuiteId,
                testCase: {
                  caseKey: effectiveKey.trim(),
                  question: question.trim(),
                  expectedAnswer: expectedAnswer.trim() || undefined,
                  expectedFacts: facts.split(",").map((fact) => fact.trim()).filter(Boolean),
                  expectedOutcome: outcome,
                  category,
                  enabled: true,
                },
              },
            },
            { onSuccess: onClose },
          );
        }}
        className="max-h-[90vh] w-full max-w-2xl space-y-5 overflow-y-auto rounded-2xl border border-line bg-panel p-6 shadow-2xl"
      >
        <div className="flex items-start justify-between">
          <div>
            <h2 className="text-base font-semibold">Convert to a regression test</h2>
            <p className="mt-1 text-sm text-muted">Every future run will check this question against your expectation.</p>
          </div>
          <button type="button" onClick={onClose} className="rounded-md p-1 text-muted hover:bg-panel-2 hover:text-ink">
            <X className="size-4" />
          </button>
        </div>

        <div className="rounded-lg border border-fail/30 bg-fail/5 p-3 text-xs">
          <div className="text-muted">HR Assist answered:</div>
          <p className="mt-1 whitespace-pre-wrap">{feedback.answer ?? "—"}</p>
          {feedback.comment && <p className="mt-2 text-fail">Reviewer comment: {feedback.comment}</p>}
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <label className="space-y-1.5">
            <span className="text-xs text-muted">Suite</span>
            <select value={selectedSuiteId} onChange={(e) => setSuiteId(e.target.value)} className={inputClass}>
              {suites.data?.map((suite) => (
                <option key={suite.id} value={suite.id}>
                  {suite.name}
                </option>
              ))}
            </select>
          </label>
          <label className="space-y-1.5">
            <span className="text-xs text-muted">Case key</span>
            <input value={effectiveKey} onChange={(e) => setCaseKey(e.target.value)} className={`${inputClass} font-mono`} />
          </label>
        </div>

        <label className="block space-y-1.5">
          <span className="text-xs text-muted">Question</span>
          <input value={question} onChange={(e) => setQuestion(e.target.value)} className={inputClass} />
        </label>

        <label className="block space-y-1.5">
          <span className="text-xs text-muted">Correct answer (reference for the LLM judge)</span>
          <textarea
            value={expectedAnswer}
            onChange={(e) => setExpectedAnswer(e.target.value)}
            rows={3}
            placeholder="What the policy actually says, in one or two sentences"
            className={inputClass}
          />
        </label>

        <label className="block space-y-1.5">
          <span className="text-xs text-muted">Expected facts (comma-separated, checked literally)</span>
          <input
            value={facts}
            onChange={(e) => setFacts(e.target.value)}
            placeholder="e.g. 2 consecutive working days"
            className={inputClass}
          />
        </label>

        <div className="grid gap-4 sm:grid-cols-2">
          <label className="space-y-1.5">
            <span className="text-xs text-muted">Expected outcome</span>
            <select value={outcome} onChange={(e) => setOutcome(e.target.value as ExpectedOutcome)} className={inputClass}>
              {OUTCOMES.map((value) => (
                <option key={value} value={value}>
                  {prettyEnum(value)}
                </option>
              ))}
            </select>
          </label>
          <label className="space-y-1.5">
            <span className="text-xs text-muted">Category</span>
            <select value={category} onChange={(e) => setCategory(e.target.value as CaseCategory)} className={inputClass}>
              {CATEGORIES.map((value) => (
                <option key={value} value={value}>
                  {prettyEnum(value)}
                </option>
              ))}
            </select>
          </label>
        </div>

        {convert.isError && (
          <div className="rounded-lg border border-fail/30 bg-fail/10 p-3 text-sm text-fail">
            <p>{convert.error.message}</p>
            {fieldErrors && (
              <ul className="mt-1 list-disc pl-5 text-xs">
                {Object.entries(fieldErrors).map(([field, message]) => (
                  <li key={field}>
                    {field}: {message}
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}

        <div className="flex justify-end gap-2">
          <button type="button" onClick={onClose} className="rounded-lg px-3 py-2 text-sm text-muted hover:text-ink">
            Cancel
          </button>
          <button
            type="submit"
            disabled={!selectedSuiteId || convert.isPending}
            className="rounded-lg bg-accent px-4 py-2 text-sm font-medium text-white hover:bg-accent/90 disabled:opacity-50"
          >
            {convert.isPending ? "Creating…" : "Create test case"}
          </button>
        </div>
      </form>
    </div>
  );
}