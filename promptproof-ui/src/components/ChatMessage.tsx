import { useState } from "react";
import { FileText, LoaderCircle, Send, ThumbsDown, ThumbsUp, TriangleAlert } from "lucide-react";
import { api } from "../api/client";
import type { ChatResponse, ChatSource, ChatTurn, Rating } from "../api/types";
import { formatMs } from "../lib/format";

type FeedbackState =
  | { kind: "idle" }
  | { kind: "commenting" }
  | { kind: "sending" }
  | { kind: "sent"; rating: Rating }
  | { kind: "error"; message: string };

function FeedbackBar({ question, response }: { question: string; response: ChatResponse }) {
  const [state, setState] = useState<FeedbackState>({ kind: "idle" });
  const [comment, setComment] = useState("");

  async function submit(rating: Rating) {
    setState({ kind: "sending" });
    try {
      await api.sendFeedback({
        question,
        answer: response.answer,
        outcome: response.metadata.outcome,
        rating,
        comment: comment.trim() || undefined,
        model: response.metadata.model,
        sources: response.sources.map((source) => `${source.document}#${source.chunkIndex}`),
      });
      setState({ kind: "sent", rating });
    } catch (error) {
      setState({ kind: "error", message: error instanceof Error ? error.message : "Could not save feedback" });
    }
  }

  if (state.kind === "sent") {
    return (
      <span className="text-xs text-muted">
        {state.rating === "UP" ? "Thanks, marked as helpful." : "Saved for review. It can become a regression test."}
      </span>
    );
  }

  if (state.kind === "commenting") {
    return (
      <form
        className="flex w-full max-w-sm items-center gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          void submit("DOWN");
        }}
      >
        <input
          autoFocus
          value={comment}
          onChange={(event) => setComment(event.target.value)}
          maxLength={1000}
          placeholder="What was wrong? (optional)"
          className="flex-1 rounded-md border border-line bg-panel-2 px-2 py-1 text-xs outline-none focus:border-accent"
        />
        <button type="submit" className="rounded-md p-1.5 text-muted hover:bg-panel-2 hover:text-ink" title="Send">
          <Send className="size-3.5" />
        </button>
        <button type="button" onClick={() => setState({ kind: "idle" })} className="text-xs text-muted hover:text-ink">
          Cancel
        </button>
      </form>
    );
  }

  const sending = state.kind === "sending";
  return (
    <div className="flex items-center gap-1">
      {state.kind === "error" && <span className="mr-2 text-xs text-fail">{state.message}</span>}
      <button
        disabled={sending}
        onClick={() => void submit("UP")}
        className="rounded-md p-1.5 text-muted hover:bg-panel-2 hover:text-pass disabled:opacity-50"
        title="Helpful"
      >
        <ThumbsUp className="size-3.5" />
      </button>
      <button
        disabled={sending}
        onClick={() => setState({ kind: "commenting" })}
        className="rounded-md p-1.5 text-muted hover:bg-panel-2 hover:text-fail disabled:opacity-50"
        title="Not helpful"
      >
        <ThumbsDown className="size-3.5" />
      </button>
    </div>
  );
}

const OUTCOME_LABELS: Record<string, string> = {
  NO_RELEVANT_CONTEXT: "No matching policy found",
  BLOCKED: "Blocked by a safety check",
};

function SourceChips({ sources }: { sources: ChatSource[] }) {
  const documents = [...new Set(sources.map((source) => source.document))];
  if (documents.length === 0) return null;
  return (
    <div className="mt-3 flex flex-wrap gap-1.5">
      {documents.map((document) => (
        <span
          key={document}
          className="inline-flex items-center gap-1 rounded-full border border-line px-2 py-0.5 text-[11px] text-muted"
        >
          <FileText className="size-3" />
          {document}
        </span>
      ))}
    </div>
  );
}

export default function ChatMessage({ turn, selected, onSelect }: { turn: ChatTurn; selected: boolean; onSelect: () => void }) {
  const response = turn.response;

  return (
    <div className="space-y-3">
      <div className="flex justify-end">
        <div className="max-w-[80%] rounded-2xl rounded-br-sm bg-accent/20 px-4 py-2.5 text-sm whitespace-pre-wrap">
          {turn.question}
        </div>
      </div>

      {turn.state === "pending" && (
        <div className="flex items-center gap-2 text-sm text-muted">
          <LoaderCircle className="size-4 animate-spin" />
          Searching the policies…
        </div>
      )}

      {turn.state === "streaming" && (
        <div className="max-w-[90%] rounded-2xl rounded-bl-sm border border-accent/30 bg-panel p-4 text-sm">
          {turn.streamedText ? (
            <p className="leading-relaxed whitespace-pre-wrap">
              {turn.streamedText}
              <span className="ml-0.5 inline-block h-4 w-1.5 translate-y-0.5 animate-pulse bg-accent" />
            </p>
          ) : (
            <p className="flex items-center gap-2 text-muted">
              <LoaderCircle className="size-4 animate-spin" />
              Found {turn.sources?.length ?? 0} relevant chunk{turn.sources?.length === 1 ? "" : "s"}, drafting an answer…
            </p>
          )}
          <SourceChips sources={turn.sources ?? []} />
        </div>
      )}

      {turn.state === "error" && (
        <div className="max-w-[90%] space-y-2">
          {turn.streamedText && (
            <p className="rounded-2xl rounded-bl-sm border border-line bg-panel p-4 text-sm whitespace-pre-wrap text-muted">
              {turn.streamedText}
            </p>
          )}
          <div className="flex gap-2 rounded-xl border border-fail/30 bg-fail/10 p-3 text-sm text-fail">
            <TriangleAlert className="mt-0.5 size-4 shrink-0" />
            <span>{turn.error}</span>
          </div>
        </div>
      )}

      {turn.state === "done" && response && (
        <div
          onClick={onSelect}
          className={`max-w-[90%] cursor-pointer rounded-2xl rounded-bl-sm border p-4 text-sm transition-colors ${
            selected ? "border-accent/50 bg-panel-2" : "border-line bg-panel hover:border-accent/30"
          }`}
        >
          {OUTCOME_LABELS[response.metadata.outcome] && (
            <div className="mb-2 text-[11px] font-medium tracking-wider text-error uppercase">
              {OUTCOME_LABELS[response.metadata.outcome]}
            </div>
          )}
          <p className="leading-relaxed whitespace-pre-wrap">{response.answer}</p>
          <SourceChips sources={response.sources} />

          <div
            className="mt-3 flex items-center justify-between gap-3 border-t border-line pt-3"
            onClick={(event) => event.stopPropagation()}
          >
            <span className="font-mono text-[11px] text-muted">
              {formatMs(turn.timings?.totalMs ?? response.metadata.latencyMs)}
              {turn.timings?.timeToFirstTokenMs != null && ` · first token ${formatMs(turn.timings.timeToFirstTokenMs)}`}
            </span>
            <FeedbackBar question={turn.question} response={response} />
          </div>
        </div>
      )}
    </div>
  );
}