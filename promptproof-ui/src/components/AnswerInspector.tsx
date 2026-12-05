import type { ReactNode } from "react";
import type { AnswerOutcome, ChatResponse } from "../api/types";
import { formatMs } from "../lib/format";

/** Mirrors hrassist.rag.min-similarity: chunks below this line are not used as context. */
const MIN_SIMILARITY = 0.58;

const OUTCOMES: Record<AnswerOutcome, { label: string; className: string; note: string }> = {
  ANSWERED: {
    label: "Answered",
    className: "bg-pass/15 text-pass ring-pass/30",
    note: "Grounded in retrieved policy chunks.",
  },
  NO_RELEVANT_CONTEXT: {
    label: "No relevant policy",
    className: "bg-muted/15 text-muted ring-muted/30",
    note: "No chunk passed the relevance threshold, so the model was not called.",
  },
  BLOCKED: {
    label: "Blocked",
    className: "bg-error/15 text-error ring-error/30",
    note: "A safety check stopped this answer.",
  },
};

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="space-y-2">
      <h3 className="text-[11px] font-medium tracking-wider text-muted uppercase">{title}</h3>
      {children}
    </section>
  );
}

export default function AnswerInspector({ response, roundTripMs }: { response: ChatResponse; roundTripMs: number }) {
  const { metadata, sources } = response;
  const outcome = OUTCOMES[metadata.outcome] ?? OUTCOMES.ANSWERED;
  const serverMs = Math.min(metadata.latencyMs, roundTripMs);
  const overheadMs = Math.max(roundTripMs - serverMs, 0);
  const serverShare = roundTripMs > 0 ? (serverMs * 100) / roundTripMs : 100;

  return (
    <aside className="min-h-0 space-y-6 overflow-y-auto rounded-xl border border-line bg-panel p-5 text-sm">
      <div>
        <h2 className="text-sm font-medium">Inspector</h2>
        <p className="mt-0.5 text-xs text-muted">What happened behind the selected answer</p>
      </div>

      <Section title="Outcome">
        <span className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset ${outcome.className}`}>
          {outcome.label}
        </span>
        <p className="text-xs text-muted">{outcome.note}</p>
      </Section>

      <Section title="Latency">
        <div className="flex h-2.5 overflow-hidden rounded-full bg-line">
          <div className="h-full bg-accent" style={{ width: `${serverShare}%` }} />
          <div className="h-full bg-muted/50" style={{ width: `${100 - serverShare}%` }} />
        </div>
        <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-xs">
          <dt className="flex items-center gap-2 text-muted">
            <span className="size-2 rounded-full bg-accent" />
            HR Assist (server)
          </dt>
          <dd className="text-right font-mono">{formatMs(serverMs)}</dd>
          <dt className="flex items-center gap-2 text-muted">
            <span className="size-2 rounded-full bg-muted/50" />
            Network + proxy + browser
          </dt>
          <dd className="text-right font-mono">{formatMs(overheadMs)}</dd>
          <dt className="pt-1 text-muted">Round trip (measured here)</dt>
          <dd className="pt-1 text-right font-mono font-semibold">{formatMs(roundTripMs)}</dd>
        </dl>
      </Section>

      <Section title="Model and tokens">
        <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-xs">
          <dt className="text-muted">Model</dt>
          <dd className="text-right font-mono">{metadata.model ?? "not called"}</dd>
          <dt className="text-muted">Prompt tokens</dt>
          <dd className="text-right font-mono">{metadata.promptTokens ?? "—"}</dd>
          <dt className="text-muted">Completion tokens</dt>
          <dd className="text-right font-mono">{metadata.completionTokens ?? "—"}</dd>
        </dl>
      </Section>

      <Section title={`Retrieved chunks (${sources.length})`}>
        {sources.length === 0 ? (
          <p className="text-xs text-muted">No chunk passed the relevance threshold.</p>
        ) : (
          <ul className="space-y-3">
            {sources.map((source) => {
              const relevant = source.similarity >= MIN_SIMILARITY;
              return (
                <li key={`${source.document}#${source.chunkIndex}`} className="space-y-1.5 rounded-lg border border-line bg-panel-2 p-3">
                  <div className="flex items-center justify-between gap-2 text-xs">
                    <span className="truncate font-medium" title={source.document}>
                      {source.document} <span className="text-muted">#{source.chunkIndex}</span>
                    </span>
                    <span className={`font-mono ${relevant ? "text-pass" : "text-muted"}`}>{source.similarity.toFixed(3)}</span>
                  </div>
                  <div className="relative h-1.5 rounded-full bg-line">
                    <div
                      className={`h-full rounded-full ${relevant ? "bg-pass" : "bg-muted"}`}
                      style={{ width: `${Math.min(source.similarity, 1) * 100}%` }}
                    />
                    <div
                      className="absolute -top-1 h-3.5 w-px bg-ink/70"
                      style={{ left: `${MIN_SIMILARITY * 100}%` }}
                      title={`Relevance threshold ${MIN_SIMILARITY}`}
                    />
                  </div>
                  <p className="line-clamp-3 text-xs text-muted" title={source.content}>
                    {source.content}
                  </p>
                </li>
              );
            })}
          </ul>
        )}
        <p className="text-[11px] text-muted">The white tick marks the {MIN_SIMILARITY} relevance threshold.</p>
      </Section>
    </aside>
  );
}