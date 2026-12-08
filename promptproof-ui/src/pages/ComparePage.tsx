import { PageSkeleton } from "../components/Skeleton";
import { useState } from "react";
import { Link, useParams, useSearchParams } from "react-router";
import { ArrowLeft, ArrowRight, TriangleAlert } from "lucide-react";
import { useComparison, useRuns } from "../api/queries";
import type { ChangeType, Verdict } from "../api/types";
import KpiCard from "../components/KpiCard";
import StatusBadge from "../components/StatusBadge";
import { formatPercent, formatRelative, prettyEnum, runName } from "../lib/format";

const CHANGE_STYLES: Record<ChangeType, string> = {
  REGRESSION: "bg-fail/15 text-fail ring-fail/30",
  FIX: "bg-pass/15 text-pass ring-pass/30",
  STILL_FAILING: "bg-fail/10 text-fail/80 ring-fail/20",
  STILL_PASSING: "bg-muted/10 text-muted ring-muted/20",
  INCONCLUSIVE: "bg-error/15 text-error ring-error/30",
  ADDED: "bg-accent/15 text-accent ring-accent/30",
  REMOVED: "bg-muted/15 text-muted ring-muted/30",
};

const VERDICTS: Record<Verdict, { title: string; text: string; className: string }> = {
  REGRESSED: {
    title: "Regression detected",
    text: "At least one case that passed in the baseline fails now.",
    className: "border-fail/40 bg-fail/10 text-fail",
  },
  IMPROVED: {
    title: "Improved",
    text: "No regressions, and at least one previously failing case now passes.",
    className: "border-pass/40 bg-pass/10 text-pass",
  },
  UNCHANGED: {
    title: "No quality change",
    text: "No case moved between passing and failing.",
    className: "border-line bg-panel text-ink",
  },
};

function ChangeBadge({ change }: { change: ChangeType }) {
  return (
    <span className={`inline-flex rounded-full px-2 py-0.5 text-[11px] font-medium ring-1 ring-inset ${CHANGE_STYLES[change]}`}>
      {prettyEnum(change)}
    </span>
  );
}

export default function ComparePage() {
  const { runId = "" } = useParams();
  const [searchParams, setSearchParams] = useSearchParams();
  const baselineId = searchParams.get("baseline") ?? undefined;
  const comparison = useComparison(runId, baselineId);
  const runs = useRuns();
  const [showAll, setShowAll] = useState(false);

  const back = (
    <Link to={`/runs/${runId}`} className="inline-flex items-center gap-1.5 text-xs text-muted hover:text-ink">
      <ArrowLeft className="size-3.5" />
      Back to run
    </Link>
  );

  if (comparison.isPending) {
    return <PageSkeleton />;
  }
  if (comparison.isError) {
    return (
      <div className="mx-auto max-w-7xl space-y-4">
        {back}
        <div className="rounded-xl border border-error/30 bg-error/10 p-4 text-sm text-error">{comparison.error.message}</div>
      </div>
    );
  }

  const { baseline, current, verdict, counts, cases, datasetChanged, passRateDelta } = comparison.data;
  const verdictStyle = VERDICTS[verdict];
  const candidates = (runs.data ?? []).filter(
    (run) => run.suiteId === current.suiteId && run.id !== current.id && (run.status === "COMPLETED" || run.status === "FAILED"),
  );
  const visible = showAll ? cases : cases.filter((diff) => diff.change !== "STILL_PASSING");

  return (
    <div className="mx-auto max-w-7xl space-y-6">
      {back}

      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-xl font-semibold tracking-tight">Run comparison</h1>
          <p className="mt-1 flex flex-wrap items-center gap-2 text-sm text-muted">
            <span>{runName(baseline)}</span>
            <ArrowRight className="size-3.5" />
            <span className="text-ink">{runName(current)}</span>
            <span>· {current.suiteName}</span>
          </p>
        </div>
        <label className="space-y-1 text-xs">
          <span className="block text-muted">Baseline</span>
          <select
            value={baseline.id}
            onChange={(event) => setSearchParams({ baseline: event.target.value })}
            className="rounded-lg border border-line bg-panel-2 px-3 py-2 text-sm outline-none focus:border-accent"
          >
            {candidates.map((run) => (
              <option key={run.id} value={run.id}>
                {`${runName(run)} · ${formatPercent(run.passRate)} · ${formatRelative(run.createdAt)}`}
              </option>
            ))}
          </select>
        </label>
      </header>

      <div className={`rounded-xl border p-4 ${verdictStyle.className}`}>
        <div className="text-sm font-semibold">{verdictStyle.title}</div>
        <div className="mt-0.5 text-sm opacity-90">{verdictStyle.text}</div>
      </div>

      {datasetChanged && (
        <div className="flex gap-3 rounded-xl border border-error/30 bg-error/10 p-4 text-sm text-error">
          <TriangleAlert className="mt-0.5 size-4 shrink-0" />
          <span>
            The test data changed between these runs (dataset v{baseline.datasetVersion} → v{current.datasetVersion}). Some
            differences may come from edited test cases, not from HR Assist.
          </span>
        </div>
      )}

      <section className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-6">
        <KpiCard label="Baseline pass rate" value={formatPercent(baseline.passRate)} hint={`dataset v${baseline.datasetVersion}`} />
        <KpiCard label="Current pass rate" value={formatPercent(current.passRate)} hint={`dataset v${current.datasetVersion}`} />
        <KpiCard
          label="Change"
          value={
            passRateDelta == null ? (
              "—"
            ) : (
              <span className={passRateDelta >= 0 ? "text-pass" : "text-fail"}>
                {passRateDelta >= 0 ? "+" : ""}
                {passRateDelta.toFixed(1)}
              </span>
            )
          }
          hint="percentage points"
        />
        <KpiCard label="Regressions" value={<span className="text-fail">{counts.REGRESSION}</span>} hint="passed → failing" />
        <KpiCard label="Fixes" value={<span className="text-pass">{counts.FIX}</span>} hint="failed → passing" />
        <KpiCard label="Inconclusive" value={<span className="text-error">{counts.INCONCLUSIVE}</span>} hint="an error on either side" />
      </section>

      <section className="overflow-hidden rounded-xl border border-line bg-panel">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-5 py-4">
          <h2 className="text-sm font-medium">Cases</h2>
          <label className="flex items-center gap-2 text-xs text-muted">
            <input type="checkbox" checked={showAll} onChange={(event) => setShowAll(event.target.checked)} />
            Show unchanged passing cases ({counts.STILL_PASSING})
          </label>
        </div>

        {visible.length === 0 ? (
          <p className="px-5 py-10 text-center text-sm text-muted">Every case passed in both runs.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="text-left text-[11px] tracking-wider text-muted uppercase">
                <tr>
                  <th className="px-5 py-3 font-medium">Change</th>
                  <th className="px-5 py-3 font-medium">Case</th>
                  <th className="px-5 py-3 font-medium">Before → after</th>
                  <th className="px-5 py-3 font-medium">Score</th>
                  <th className="px-5 py-3 font-medium">Why it is not passing now</th>
                </tr>
              </thead>
              <tbody>
                {visible.map((diff) => (
                  <tr key={diff.caseKey} className="border-t border-line align-top">
                    <td className="px-5 py-3">
                      <ChangeBadge change={diff.change} />
                    </td>
                    <td className="max-w-xs px-5 py-3">
                      <div className="font-mono text-xs font-semibold">{diff.caseKey}</div>
                      <div className="truncate text-xs text-muted" title={diff.question}>
                        {diff.question}
                      </div>
                    </td>
                    <td className="px-5 py-3">
                      <span className="inline-flex items-center gap-1.5">
                        {diff.baselineStatus ? <StatusBadge status={diff.baselineStatus} /> : <span className="text-xs text-muted">absent</span>}
                        <ArrowRight className="size-3 text-muted" />
                        {diff.currentStatus ? <StatusBadge status={diff.currentStatus} /> : <span className="text-xs text-muted">absent</span>}
                      </span>
                    </td>
                    <td className="px-5 py-3 font-mono text-xs">
                      {diff.baselineScore?.toFixed(2) ?? "—"} → {diff.currentScore?.toFixed(2) ?? "—"}
                    </td>
                    <td className="max-w-md px-5 py-3 text-xs text-muted">{diff.currentReason ?? "—"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}