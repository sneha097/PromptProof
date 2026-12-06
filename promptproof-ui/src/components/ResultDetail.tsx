import { Fragment, type ReactNode } from "react";
import { CircleCheck, CircleX, X } from "lucide-react";
import type { Result } from "../api/types";
import StatusBadge from "./StatusBadge";
import { formatMs, prettyEnum } from "../lib/format";

const EVALUATOR_NAMES: Record<string, string> = {
  outcome_match: "Outcome match",
  factual_accuracy: "Factual accuracy",
  llm_judge: "LLM judge",
};
function escapeRegExp(text: string): string {
  return text.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Visual aid only: marks literal, case-insensitive occurrences. The verdict always comes from the backend. */
function highlightFacts(text: string, facts: string[]): ReactNode {
  const terms = facts.map((fact) => fact.trim()).filter(Boolean).map(escapeRegExp);
  if (terms.length === 0) return text;
  return text.split(new RegExp(`(${terms.join("|")})`, "gi")).map((part, index) =>
    index % 2 === 1 ? (
      <mark key={index} className="rounded bg-pass/20 px-0.5 text-pass">
        {part}
      </mark>
    ) : (
      <Fragment key={index}>{part}</Fragment>
    ),
  );
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="space-y-2">
      <h3 className="text-[11px] font-medium tracking-wider text-muted uppercase">{title}</h3>
      {children}
    </section>
  );
}

export default function ResultDetail({ result, onClose }: { result: Result; onClose: () => void }) {
  const overhead =
    result.latencyMs != null && result.assistantLatencyMs != null ? result.latencyMs - result.assistantLatencyMs : null;

  return (
    <aside className="rounded-xl border border-line bg-panel xl:sticky xl:top-6 xl:max-h-[calc(100vh-3rem)] xl:overflow-y-auto">
      <header className="flex items-center gap-3 border-b border-line px-5 py-4">
        <span className="font-mono text-sm font-semibold">{result.caseKey}</span>
        <StatusBadge status={result.status} />
        {result.score != null && <span className="font-mono text-xs text-muted">score {result.score.toFixed(2)}</span>}
        <button onClick={onClose} className="ml-auto rounded-md p-1 text-muted hover:bg-panel-2 hover:text-ink">
          <X className="size-4" />
        </button>
      </header>

      <div className="space-y-6 p-5 text-sm">
        <Section title="Question">
          <p className="leading-relaxed">{result.question}</p>
        </Section>

        {result.status === "ERROR" ? (
          <Section title="Error">
            <p className="rounded-lg border border-error/30 bg-error/10 p-3 font-mono text-xs text-error">
              {result.errorMessage}
            </p>
          </Section>
        ) : (
          <Section title="Answer">
            <p className="rounded-lg border border-line bg-panel-2 p-3 leading-relaxed whitespace-pre-wrap">
              {result.answer ? highlightFacts(result.answer, result.expectedFacts) : <span className="text-muted">No answer text</span>}
            </p>
          </Section>
        )}

        <Section title="Expected">
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span className="text-muted">Outcome</span>
            <span className="rounded bg-panel-2 px-2 py-0.5 font-mono">{result.expectedOutcome}</span>
            {result.actualOutcome && result.actualOutcome !== result.expectedOutcome && (
              <>
                <span className="text-muted">got</span>
                <span className="rounded bg-fail/15 px-2 py-0.5 font-mono text-fail">{result.actualOutcome}</span>
              </>
            )}
          </div>
          {result.expectedFacts.length > 0 ? (
            <div className="flex flex-wrap gap-1.5">
              {result.expectedFacts.map((fact) => (
                <span key={fact} className="rounded-full border border-line px-2.5 py-0.5 font-mono text-xs">
                  {fact}
                </span>
              ))}
            </div>
          ) : (
            <p className="text-xs text-muted">No facts to check. This case tests the outcome only.</p>
          )}
        </Section>

        {result.checks.length > 0 && (
          <Section title="Evaluator checks">
            <ul className="space-y-2">
              {result.checks.map((check) => (
                <li key={check.evaluator} className="flex gap-3 rounded-lg border border-line bg-panel-2 p-3">
                  {check.passed ? (
                    <CircleCheck className="mt-0.5 size-4 shrink-0 text-pass" />
                  ) : (
                    <CircleX className="mt-0.5 size-4 shrink-0 text-fail" />
                  )}
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center justify-between gap-2">
                      <span className="flex items-center gap-2 font-medium">
                        {EVALUATOR_NAMES[check.evaluator] ?? prettyEnum(check.evaluator)}
                        {check.advisory && (
                          <span
                            className="rounded bg-accent/15 px-1.5 py-0.5 text-[10px] font-normal tracking-wide text-accent uppercase"
                            title="Shown for information; does not decide pass or fail until the judge is calibrated"
                          >
                            advisory
                          </span>
                        )}
                      </span>                      <span className="font-mono text-xs text-muted">{check.score.toFixed(2)}</span>
                    </div>
                    <p className="mt-1 text-xs text-muted">{check.reason}</p>
                  </div>
                </li>
              ))}
            </ul>
          </Section>
        )}

        <Section title="Telemetry">
          <dl className="grid grid-cols-2 gap-x-4 gap-y-2 text-xs">
            <dt className="text-muted">Model</dt>
            <dd className="font-mono">{result.model ?? "—"}</dd>
            <dt className="text-muted">Retrieved chunks</dt>
            <dd className="font-mono">{result.retrievedChunks ?? "—"}</dd>
            <dt className="text-muted">End-to-end latency</dt>
            <dd className="font-mono">{formatMs(result.latencyMs)}</dd>
            <dt className="text-muted">HR Assist reported</dt>
            <dd className="font-mono">{formatMs(result.assistantLatencyMs)}</dd>
            <dt className="text-muted">Network + overhead</dt>
            <dd className="font-mono">{formatMs(overhead)}</dd>
          </dl>
        </Section>
      </div>
    </aside>
  );
}