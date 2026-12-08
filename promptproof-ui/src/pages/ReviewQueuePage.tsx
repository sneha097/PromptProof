import { PageSkeleton } from "../components/Skeleton";
import { useState } from "react";
import { Link } from "react-router";
import { CircleCheck, FileText, Inbox, ThumbsDown, ThumbsUp } from "lucide-react";
import { useFeedback, useReviewFeedback } from "../api/queries";
import type { Feedback } from "../api/types";
import ConvertFeedbackDialog from "../components/ConvertFeedbackDialog";
import { formatRelative } from "../lib/format";

type Tab = "NEW" | "CONVERTED" | "DISMISSED";
const TABS: { value: Tab; label: string }[] = [
  { value: "NEW", label: "To review" },
  { value: "CONVERTED", label: "Converted" },
  { value: "DISMISSED", label: "Dismissed" },
];

export default function ReviewQueuePage() {
  const feedback = useFeedback();
  const { dismiss } = useReviewFeedback();
  const [tab, setTab] = useState<Tab>("NEW");
  const [converting, setConverting] = useState<Feedback | null>(null);

  if (feedback.isPending) return <PageSkeleton />;
  if (feedback.isError) return <p className="text-sm text-fail">{feedback.error.message}</p>;

  // The queue holds thumbs-down items; thumbs-up needs no action but is still visible in the other tabs.
  const inTab = (item: Feedback, value: Tab) => item.status === value && (value !== "NEW" || item.rating === "DOWN");
  const items = feedback.data.filter((item) => inTab(item, tab));

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <header>
        <h1 className="text-xl font-semibold tracking-tight">Review queue</h1>
        <p className="mt-1 text-sm text-muted">
          Thumbs-down answers from the HR Assist page. Convert real failures into regression tests so they can never come back
          unnoticed.
        </p>
      </header>

      <div className="flex gap-1 border-b border-line">
        {TABS.map(({ value, label }) => {
          const count = feedback.data.filter((item) => inTab(item, value)).length;
          return (
            <button
              key={value}
              onClick={() => setTab(value)}
              className={`-mb-px border-b-2 px-3 py-2 text-sm transition-colors ${
                tab === value ? "border-accent text-ink" : "border-transparent text-muted hover:text-ink"
              }`}
            >
              {label} <span className="font-mono text-xs text-muted">{count}</span>
            </button>
          );
        })}
      </div>

      {items.length === 0 ? (
        <div className="grid place-items-center gap-3 rounded-xl border border-dashed border-line p-12 text-center text-sm text-muted">
          <Inbox className="size-6" />
          {tab === "NEW" ? "Nothing to review. Give a thumbs-down on the HR Assist page to add an item." : "No items here yet."}
        </div>
      ) : (
        <ul className="space-y-4">
          {items.map((item) => (
            <li key={item.id} className="space-y-3 rounded-xl border border-line bg-panel p-5">
              <div className="flex items-start justify-between gap-4">
                <div className="flex items-start gap-2">
                  {item.rating === "DOWN" ? (
                    <ThumbsDown className="mt-0.5 size-4 shrink-0 text-fail" />
                  ) : (
                    <ThumbsUp className="mt-0.5 size-4 shrink-0 text-pass" />
                  )}
                  <p className="font-medium">{item.question}</p>
                </div>
                <span className="shrink-0 text-xs text-muted">{formatRelative(item.createdAt)}</span>
              </div>

              <p className="rounded-lg bg-panel-2 p-3 text-sm whitespace-pre-wrap text-ink/90">{item.answer ?? "—"}</p>

              {item.comment && <p className="text-sm text-fail">“{item.comment}”</p>}

              <div className="flex flex-wrap items-center gap-2 text-[11px] text-muted">
                {item.outcome && <span className="rounded bg-panel-2 px-2 py-0.5 font-mono">{item.outcome}</span>}
                {item.model && <span className="rounded bg-panel-2 px-2 py-0.5 font-mono">{item.model}</span>}
                {item.sources.map((source) => (
                  <span key={source} className="inline-flex items-center gap-1 rounded-full border border-line px-2 py-0.5">
                    <FileText className="size-3" />
                    {source}
                  </span>
                ))}
              </div>

              {item.status === "NEW" && (
                <div className="flex justify-end gap-2 border-t border-line pt-3">
                  <button
                    onClick={() => dismiss.mutate(item.id)}
                    disabled={dismiss.isPending && dismiss.variables === item.id}
                    className="rounded-lg px-3 py-1.5 text-sm text-muted hover:bg-panel-2 hover:text-ink disabled:opacity-50"
                  >
                    Dismiss
                  </button>
                  <button
                    onClick={() => setConverting(item)}
                    className="rounded-lg bg-accent px-3 py-1.5 text-sm font-medium text-white hover:bg-accent/90"
                  >
                    Convert to test case
                  </button>
                </div>
              )}

              {item.status === "CONVERTED" && (
                <div className="flex items-center gap-2 border-t border-line pt-3 text-sm text-pass">
                  <CircleCheck className="size-4" />
                  Became a regression test ·{" "}
                  <Link to="/suites" className="underline hover:text-ink">
                    view in Test suites
                  </Link>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}

      {converting && <ConvertFeedbackDialog key={converting.id} feedback={converting} onClose={() => setConverting(null)} />}
    </div>
  );
}