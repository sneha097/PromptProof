import { useState } from "react";
import { useNavigate } from "react-router";
import { Play, X } from "lucide-react";
import { useStartRun, useSuites } from "../api/queries";

export default function StartRunDialog({ onClose }: { onClose: () => void }) {
  const suites = useSuites();
  const startRun = useStartRun();
  const navigate = useNavigate();
  const [suiteId, setSuiteId] = useState("");
  const [label, setLabel] = useState("");

  // Derived, not synced with an effect: default to the first suite until the user picks one.
  const selectedSuiteId = suiteId || suites.data?.[0]?.id || "";

  return (
    <div className="fixed inset-0 z-50 grid place-items-center bg-black/60 p-4 backdrop-blur-sm" onClick={onClose}>
      <form
        onClick={(event) => event.stopPropagation()}
        onSubmit={(event) => {
          event.preventDefault();
          if (!selectedSuiteId) return;
          startRun.mutate(
            { suiteId: selectedSuiteId, label: label.trim() || undefined },
            { onSuccess: (run) => void navigate(`/runs/${run.id}`) },
          );
        }}
        className="w-full max-w-md space-y-5 rounded-2xl border border-line bg-panel p-6 shadow-2xl"
      >
        <div className="flex items-start justify-between">
          <div>
            <h2 className="text-base font-semibold">Start a run</h2>
            <p className="mt-1 text-sm text-muted">
              Sends every enabled case to HR Assist and scores each answer.
            </p>
          </div>
          <button type="button" onClick={onClose} className="rounded-md p-1 text-muted hover:bg-panel-2 hover:text-ink">
            <X className="size-4" />
          </button>
        </div>

        <label className="block space-y-1.5">
          <span className="text-xs text-muted">Test suite</span>
          <select
            value={selectedSuiteId}
            onChange={(event) => setSuiteId(event.target.value)}
            className="w-full rounded-lg border border-line bg-panel-2 px-3 py-2 text-sm outline-none focus:border-accent"
          >
            {suites.data?.map((suite) => (
              <option key={suite.id} value={suite.id}>
                {`${suite.name} · ${suite.caseCount} cases · dataset v${suite.datasetVersion}`}
              </option>
            ))}
          </select>
        </label>

        <label className="block space-y-1.5">
          <span className="text-xs text-muted">Label (optional)</span>
          <input
            value={label}
            onChange={(event) => setLabel(event.target.value)}
            maxLength={120}
            placeholder="e.g. baseline, prompt-v2, threshold-0.62"
            className="w-full rounded-lg border border-line bg-panel-2 px-3 py-2 text-sm outline-none placeholder:text-muted/60 focus:border-accent"
          />
        </label>

        {suites.isError && <p className="text-sm text-fail">{suites.error.message}</p>}
        {startRun.isError && <p className="text-sm text-fail">{startRun.error.message}</p>}

        <div className="flex justify-end gap-2">
          <button type="button" onClick={onClose} className="rounded-lg px-3 py-2 text-sm text-muted hover:text-ink">
            Cancel
          </button>
          <button
            type="submit"
            disabled={!selectedSuiteId || startRun.isPending}
            className="inline-flex items-center gap-2 rounded-lg bg-accent px-4 py-2 text-sm font-medium text-white hover:bg-accent/90 disabled:opacity-50"
          >
            <Play className="size-4" />
            {startRun.isPending ? "Starting…" : "Start run"}
          </button>
        </div>
      </form>
    </div>
  );
}