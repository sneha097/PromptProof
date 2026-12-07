import { useEffect, useRef, useState } from "react";
import { MessageSquareText, SendHorizontal, Square } from "lucide-react";
import { streamChat } from "../api/client";
import type { ChatResponse, ChatSource, ChatTurn } from "../api/types";
import AnswerInspector from "../components/AnswerInspector";
import ChatMessage from "../components/ChatMessage";

const SUGGESTIONS = [
  "How many annual leave days do I get?",
  "Can employees on probation work from home?",
  "What is the notice period for a manager?",
  "What is the capital of France?",
];

export default function AssistantPage() {
  const [turns, setTurns] = useState<ChatTurn[]>([]);
  const [draft, setDraft] = useState("");
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement>(null);
  const abortRef = useRef<AbortController | null>(null);

  // Keeping the newest text in view is a DOM side effect, which is what effects are for.
  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [turns]);

  const busy = turns.some((turn) => turn.state === "pending" || turn.state === "streaming");
  const answered = turns.filter((turn) => turn.state === "done");
  const inspected = answered.find((turn) => turn.id === selectedId) ?? answered.at(-1);

  function update(id: string, patch: Partial<ChatTurn>) {
    setTurns((previous) => previous.map((turn) => (turn.id === id ? { ...turn, ...patch } : turn)));
  }

  function appendText(id: string, text: string) {
    setTurns((previous) =>
      previous.map((turn) => (turn.id === id ? { ...turn, streamedText: (turn.streamedText ?? "") + text } : turn)),
    );
  }

  async function ask(question: string) {
    const text = question.trim();
    if (!text || busy) return;

    const id = crypto.randomUUID();
    const controller = new AbortController();
    abortRef.current = controller;
    setDraft("");
    setSelectedId(null);
    setTurns((previous) => [...previous, { id, question: text, state: "pending" }]);

    let sources: ChatSource[] = [];
    try {
      const { done, roundTripMs } = await streamChat(
        text,
        {
          onMeta: (meta) => {
            sources = meta.sources;
            update(id, { state: "streaming", sources: meta.sources, streamedText: "" });
          },
          onToken: (token) => appendText(id, token),
        },
        controller.signal,
      );

      // The "done" event is authoritative: e.g. a guardrail may have replaced the streamed text.
      const response: ChatResponse = {
        answer: done.answer,
        sources: done.outcome === "ANSWERED" ? sources : [],
        metadata: {
          model: done.model,
          latencyMs: done.timings.totalMs,
          retrievedChunks: sources.length,
          promptTokens: done.promptTokens,
          completionTokens: done.completionTokens,
          outcome: done.outcome,
        },
      };
      update(id, { state: "done", response, roundTripMs, timings: done.timings, promptVersion: done.promptVersion });
    } catch (error) {
      update(id, { state: "error", error: error instanceof Error ? error.message : "Something went wrong" });
    } finally {
      if (abortRef.current === controller) abortRef.current = null;
    }
  }

  return (
    <div className="mx-auto flex h-[calc(100vh-3rem)] max-w-7xl flex-col gap-4">
      <header>
        <h1 className="text-xl font-semibold tracking-tight">HR Assist</h1>
        <p className="mt-1 text-sm text-muted">
          Ask about Demo Co. policies. Answers stream in, grounded in retrieved policy chunks. Click an answer to inspect it.
        </p>
      </header>

      <div className="grid min-h-0 flex-1 gap-6 lg:grid-cols-[minmax(0,1fr)_380px]">
        <section className="flex min-h-0 flex-col rounded-xl border border-line bg-panel">
          <div className="min-h-0 flex-1 space-y-6 overflow-y-auto p-5">
            {turns.length === 0 ? (
              <div className="grid h-full place-items-center">
                <div className="max-w-md space-y-4 text-center">
                  <div className="mx-auto grid size-10 place-items-center rounded-xl bg-accent/15 text-accent">
                    <MessageSquareText className="size-5" />
                  </div>
                  <p className="text-sm text-muted">Try one of these, or ask your own question:</p>
                  <div className="flex flex-wrap justify-center gap-2">
                    {SUGGESTIONS.map((suggestion) => (
                      <button
                        key={suggestion}
                        onClick={() => void ask(suggestion)}
                        className="rounded-full border border-line px-3 py-1.5 text-xs text-muted hover:border-accent/50 hover:text-ink"
                      >
                        {suggestion}
                      </button>
                    ))}
                  </div>
                </div>
              </div>
            ) : (
              turns.map((turn) => (
                <ChatMessage
                  key={turn.id}
                  turn={turn}
                  selected={inspected?.id === turn.id}
                  onSelect={() => setSelectedId(turn.id)}
                />
              ))
            )}
            <div ref={bottomRef} />
          </div>

          <form
            onSubmit={(event) => {
              event.preventDefault();
              void ask(draft);
            }}
            className="border-t border-line p-3"
          >
            <div className="flex items-end gap-2 rounded-xl border border-line bg-panel-2 p-2 focus-within:border-accent">
              <textarea
                value={draft}
                onChange={(event) => setDraft(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Enter" && !event.shiftKey) {
                    event.preventDefault();
                    void ask(draft);
                  }
                }}
                rows={1}
                maxLength={1000}
                placeholder="Ask about leave, notice periods, remote work…"
                className="max-h-40 flex-1 resize-none bg-transparent px-2 py-1.5 text-sm outline-none placeholder:text-muted/60"
              />
              {busy ? (
                <button
                  type="button"
                  onClick={() => abortRef.current?.abort()}
                  className="grid size-9 place-items-center rounded-lg bg-fail/80 text-white hover:bg-fail"
                  title="Stop"
                >
                  <Square className="size-3.5 fill-current" />
                </button>
              ) : (
                <button
                  type="submit"
                  disabled={!draft.trim()}
                  className="grid size-9 place-items-center rounded-lg bg-accent text-white hover:bg-accent/90 disabled:opacity-40"
                  title="Send"
                >
                  <SendHorizontal className="size-4" />
                </button>
              )}
            </div>
            <p className="mt-2 px-1 text-[11px] text-muted">
              Enter to send · Shift+Enter for a new line · each question is answered independently
            </p>
          </form>
        </section>

        {inspected?.response ? (
          <AnswerInspector
            response={inspected.response}
            roundTripMs={inspected.roundTripMs ?? inspected.response.metadata.latencyMs}
            timings={inspected.timings}
            promptVersion={inspected.promptVersion}
          />
        ) : (
          <aside className="hidden place-items-center rounded-xl border border-dashed border-line p-6 text-center text-sm text-muted lg:grid">
            Ask a question to see the outcome, timing waterfall, tokens and retrieved chunks here.
          </aside>
        )}
      </div>
    </div>
  );
}