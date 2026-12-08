import { Skeleton } from "../components/Skeleton";
import { lazy, Suspense, useState } from "react";
import { Link, useNavigate } from "react-router";
import { Play } from "lucide-react";
import { isActive, useRuns } from "../api/queries";
import KpiCard from "../components/KpiCard";
import StartRunDialog from "../components/StartRunDialog";
import StatusBadge from "../components/StatusBadge";
import { formatDuration, formatPercent, formatRelative, runName } from "../lib/format";

// Recharts is the heaviest dependency; it loads in parallel instead of blocking the first paint.
const PassRateChart = lazy(() => import("../components/PassRateChart"));

export default function OverviewPage() {
  const runsQuery = useRuns();
  const navigate = useNavigate();
  const [dialogOpen, setDialogOpen] = useState(false);

  const runs = runsQuery.data ?? [];
  // Incidents (outages, quota errors) say nothing about quality, so they never set the "latest" numbers.
  const completed = runs.filter((run) => run.status === "COMPLETED" && !run.incident);
    const latest = completed[0];
  const previous = completed[1];
  const delta =
    latest?.passRate != null && previous?.passRate != null ? latest.passRate - previous.passRate : null;
  const activeRun = runs.find((run) => isActive(run));

  return (
    <div className="mx-auto max-w-7xl space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-xl font-semibold tracking-tight">Quality overview</h1>
          <p className="mt-1 text-sm text-muted">HR Assist, evaluated by PromptProof</p>
        </div>
        <button
          onClick={() => setDialogOpen(true)}
          className="inline-flex items-center gap-2 rounded-lg bg-accent px-4 py-2 text-sm font-medium text-white hover:bg-accent/90"
        >
          <Play className="size-4" />
          Start run
        </button>
      </header>

      {runsQuery.isError && (
        <div className="rounded-xl border border-fail/30 bg-fail/10 p-4 text-sm text-fail">{runsQuery.error.message}</div>
      )}

      {activeRun && (
        <Link
          to={`/runs/${activeRun.id}`}
          className="block rounded-xl border border-running/30 bg-running/10 p-4 hover:bg-running/15"
        >
          <div className="flex items-center justify-between text-sm">
            <span className="flex items-center gap-2">
              <StatusBadge status={activeRun.status} />
              <span className="font-medium">{runName(activeRun)}</span>
            </span>
            <span className="font-mono text-xs text-muted">
              {activeRun.completedCases}/{activeRun.totalCases} cases
            </span>
          </div>
          <div className="mt-3 h-1.5 overflow-hidden rounded-full bg-line">
            <div
              className="h-full rounded-full bg-running transition-all duration-500"
              style={{ width: `${activeRun.totalCases ? (activeRun.completedCases * 100) / activeRun.totalCases : 0}%` }}
            />
          </div>
        </Link>
      )}

      <section className="grid grid-cols-2 gap-4 lg:grid-cols-4">
        <KpiCard
          label="Latest pass rate"
          value={formatPercent(latest?.passRate)}
          hint={
            delta == null ? (
              "No previous run to compare"
            ) : (
              <span className={delta >= 0 ? "text-pass" : "text-fail"}>
                {delta >= 0 ? "+" : ""}
                {delta.toFixed(1)} pts vs previous
              </span>
            )
          }
        />
        <KpiCard
          label="Latest run"
          value={latest ? `${latest.passedCases}/${latest.completedCases}` : "—"}
          hint={latest ? `${latest.failedCases} failed · ${latest.errorCases} errors` : "No completed runs"}
        />
        <KpiCard
          label="Last run duration"
          value={formatDuration(latest?.durationMs)}
          hint={latest ? `dataset v${latest.datasetVersion}` : undefined}
        />
        <KpiCard
          label="Runs recorded"
          value={runs.length}
          hint={activeRun ? "1 in progress" : `${completed.length} completed`}
        />
      </section>

            <section className="rounded-xl border border-line bg-panel p-5">
        <h2 className="mb-4 text-sm font-medium">Pass rate trend</h2>
        <Suspense fallback={<div className="h-56 animate-pulse rounded-lg bg-panel-2" />}>
          <PassRateChart runs={runs} />
        </Suspense>
      </section>

      <section className="overflow-hidden rounded-xl border border-line bg-panel">
        <div className="border-b border-line px-5 py-4">
          <h2 className="text-sm font-medium">Runs</h2>
        </div>

        {runsQuery.isPending ? (
          <div className="space-y-2 p-5"><Skeleton className="h-10" /><Skeleton className="h-10" /><Skeleton className="h-10" /></div>
        ) : runs.length === 0 ? (
          <div className="px-5 py-12 text-center text-sm text-muted">
            No runs yet. Start one to grade HR Assist.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="text-left text-[11px] tracking-wider text-muted uppercase">
                <tr>
                  <th className="px-5 py-3 font-medium">Run</th>
                  <th className="px-5 py-3 font-medium">Status</th>
                  <th className="px-5 py-3 font-medium">Pass rate</th>
                  <th className="px-5 py-3 font-medium">Results</th>
                  <th className="px-5 py-3 font-medium">Dataset</th>
                  <th className="px-5 py-3 font-medium">Duration</th>
                  <th className="px-5 py-3 font-medium">Started</th>
                </tr>
              </thead>
              <tbody>
                {runs.map((run) => (
                  <tr
                    key={run.id}
                    onClick={() => void navigate(`/runs/${run.id}`)}
                    className="cursor-pointer border-t border-line transition-colors hover:bg-panel-2/70"
                  >
                    <td className="px-5 py-3">
                      <div className="font-medium">{runName(run)}</div>
                      <div className="text-xs text-muted">{run.suiteName}</div>
                    </td>
                                        <td className="px-5 py-3">
                      <span className="inline-flex items-center gap-1.5">
                        <StatusBadge status={run.status} />
                        {run.incident && (
                          <span
                            className="rounded-full bg-error/15 px-2 py-0.5 text-[11px] text-error ring-1 ring-error/30 ring-inset"
                            title="Most cases could not be executed. Excluded from quality trends."
                          >
                            incident
                          </span>
                        )}
                      </span>
                    </td>
                    <td className="px-5 py-3">
                      {run.passRate == null ? (
                        <span className="text-muted">—</span>
                      ) : (
                        <div className="flex items-center gap-2">
                          <div className="h-1.5 w-20 overflow-hidden rounded-full bg-line">
                            <div className="h-full rounded-full bg-pass" style={{ width: `${run.passRate}%` }} />
                          </div>
                          <span className="font-mono text-xs">{formatPercent(run.passRate)}</span>
                        </div>
                      )}
                    </td>
                    <td className="px-5 py-3 font-mono text-xs">
                      <span className="text-pass">{run.passedCases}</span>
                      <span className="text-muted"> / </span>
                      <span className="text-fail">{run.failedCases}</span>
                      <span className="text-muted"> / </span>
                      <span className="text-error">{run.errorCases}</span>
                    </td>
                    <td className="px-5 py-3 font-mono text-xs text-muted">v{run.datasetVersion}</td>
                    <td className="px-5 py-3 font-mono text-xs">{formatDuration(run.durationMs)}</td>
                    <td className="px-5 py-3 text-xs text-muted">{formatRelative(run.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {dialogOpen && <StartRunDialog onClose={() => setDialogOpen(false)} />}
    </div>
  );
}