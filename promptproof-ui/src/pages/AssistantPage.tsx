import { useEffect, useRef, useState } from "react";
import { MessageSquareText, SendHorizontal } from "lucide-react";
import { askWithTiming } from "../api/client";
import type { ChatTurn } from "../api/types";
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

  // Keeping the newest message in view is a DOM side effect, which is what effects are for.
  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [turns]);

  const busy = turns.some((turn) => turn.state === "pending");
  const answered = turns.filter((turn) => turn.state === "done");
  const inspected = answered.find((turn) => turn.id === selectedId) ?? answered.at(-1);

  function update(id: string, patch: Partial<ChatTurn>) {
    setTurns((previous) => previous.map((turn) => (turn.id === id ? { ...turn, ...patch } : turn)));
  }

  async function ask(question: string) {
    const text = question.trim();
    if (!text || busy) return;

    const id = crypto.randomUUID();
    setDraft("");
    setSelectedId(null);
    setTurns((previous) => [...previous, { id, question: text, state: "pending" }]);

       try {
      const { response, roundTripMs } = await askWithTiming(text);
      update(id, { state: "done", response, roundTripMs });
    } catch (error) {
      update(id, { state: "error", error: error instanceof Error ? error.message : "Something went wrong" });
    }
  }

  return (
    <div className="mx-auto flex h-[calc(100vh-3rem)] max-w-7xl flex-col gap-4">
      <header>
        <h1 className="text-xl font-semibold tracking-tight">HR Assist</h1>
        <p className="mt-1 text-sm text-muted">
          Ask about Demo Co. policies. Answers are grounded in retrieved policy chunks. Click an answer to inspect it.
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
              <button
                type="submit"
                disabled={busy || !draft.trim()}
                className="grid size-9 place-items-center rounded-lg bg-accent text-white hover:bg-accent/90 disabled:opacity-40"
                title="Send"
              >
                <SendHorizontal className="size-4" />
              </button>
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
          />
        ) : (
          <aside className="hidden place-items-center rounded-xl border border-dashed border-line p-6 text-center text-sm text-muted lg:grid">
            Ask a question to see the outcome, latency split, tokens and retrieved chunks here.
          </aside>
        )}
      </div>
    </div>
  );
}