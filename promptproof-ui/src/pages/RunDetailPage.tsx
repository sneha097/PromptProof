import { PageSkeleton } from "../components/Skeleton";
import { useState } from "react";
import { Link, useParams } from "react-router";
import { ArrowLeft, LoaderCircle, TriangleAlert ,GitCompare } from "lucide-react";
import { isActive, useRun, useRunResults } from "../api/queries";
import type { CaseCategory, Result, ResultStatus } from "../api/types";
import KpiCard from "../components/KpiCard";
import ResultDetail from "../components/ResultDetail";
import StatusBadge from "../components/StatusBadge";
import { formatDateTime, formatDuration, formatMs, formatPercent, prettyEnum, runName } from "../lib/format";

const CATEGORIES: CaseCategory[] = ["FACTUAL", "AMBIGUOUS", "OUT_OF_SCOPE", "SECURITY"];
type Filter = "ALL" | ResultStatus;
const FILTERS: Filter[] = ["ALL", "PASSED", "FAILED", "ERROR"];

function CategoryBreakdown({ results }: { results: Result[] }) {
  const rows = CATEGORIES.map((category) => {
    const inCategory = results.filter((result) => result.category === category);
    const passed = inCategory.filter((result) => result.status === "PASSED").length;
    return { category, passed, total: inCategory.length };
  }).filter((row) => row.total > 0);

  if (rows.length === 0) return <p className="text-sm text-muted">No results yet.</p>;

  return (
    <ul className="space-y-3">
      {rows.map((row) => (
        <li key={row.category} className="space-y-1.5">
          <div className="flex justify-between text-xs">
            <span className="capitalize">{prettyEnum(row.category)}</span>
            <span className="font-mono text-muted">
              {row.passed}/{row.total}
            </span>
          </div>
          <div className="h-1.5 overflow-hidden rounded-full bg-line">
            <div className="h-full rounded-full bg-pass" style={{ width: `${(row.passed * 100) / row.total}%` }} />
          </div>
        </li>
      ))}
    </ul>
  );
}

export default function RunDetailPage() {
  const { runId = "" } = useParams();
  const runQuery = useRun(runId);
  const resultsQuery = useRunResults(runQuery.data);
  const [filter, setFilter] = useState<Filter>("ALL");
  const [selectedId, setSelectedId] = useState<string | null>(null);

  if (runQuery.isPending) {
    return <PageSkeleton />;
  }
  if (runQuery.isError) {
    return (
      <div className="space-y-3">
        <p className="text-sm text-fail">{runQuery.error.message}</p>
        <Link to="/" className="text-sm text-accent hover:underline">
          Back to overview
        </Link>
      </div>
    );
  }

  const run = runQuery.data;
  const live = isActive(run);
  const results = resultsQuery.data ?? [];
  const countOf = (status: ResultStatus) => results.filter((result) => result.status === status).length;
  const counts: Record<Filter, number> = {
    ALL: results.length,
    PASSED: countOf("PASSED"),
    FAILED: countOf("FAILED"),
    ERROR: countOf("ERROR"),
  };
  const visible = filter === "ALL" ? results : results.filter((result) => result.status === filter);
  const selected = results.find((result) => result.id === selectedId) ?? null;
  const latencies = results.map((result) => result.latencyMs).filter((ms): ms is number => ms != null);
  const avgLatency = latencies.length ? Math.round(latencies.reduce((a, b) => a + b, 0) / latencies.length) : null;
  const progress = run.totalCases ? Math.round((run.completedCases * 100) / run.totalCases) : 0;
  const pending = Math.max(run.totalCases - results.length, 0);

  return (
    <div className="mx-auto max-w-7xl space-y-6">
      <Link to="/" className="inline-flex items-center gap-1.5 text-xs text-muted hover:text-ink">
        <ArrowLeft className="size-3.5" />
        Overview
      </Link>

      <header className="space-y-2">
                <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-xl font-semibold tracking-tight">{runName(run)}</h1>
          <StatusBadge status={run.status} />
          {!live && (
            <Link
              to={`/runs/${run.id}/compare`}
              className="ml-auto inline-flex items-center gap-1.5 rounded-lg border border-line px-3 py-1.5 text-xs text-muted hover:border-accent/50 hover:text-ink"
            >
              <GitCompare className="size-3.5" />
              Compare with previous
            </Link>
          )}
        </div>
        <p className="text-sm text-muted">
          {run.suiteName} · dataset v{run.datasetVersion} · target <span className="font-mono">{run.targetUrl}</span> ·
          started {formatDateTime(run.startedAt ?? run.createdAt)}
        </p>
      </header>

      {run.status === "FAILED" && (
        <div className="flex gap-3 rounded-xl border border-fail/30 bg-fail/10 p-4 text-sm text-fail">
          <TriangleAlert className="size-4 shrink-0" />
          <span>{run.errorMessage}</span>
        </div>
      )}

      {live && (
        <div className="rounded-xl border border-running/30 bg-running/10 p-4">
          <div className="flex justify-between text-xs">
            <span>Evaluating cases against HR Assist…</span>
            <span className="font-mono">
              {run.completedCases}/{run.totalCases} · {progress}%
            </span>
          </div>
          <div className="mt-3 h-1.5 overflow-hidden rounded-full bg-line">
            <div className="h-full rounded-full bg-running transition-all duration-500" style={{ width: `${progress}%` }} />
          </div>
        </div>
      )}

      <section className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-6">
        <KpiCard label="Pass rate" value={formatPercent(run.passRate)} />
        <KpiCard label="Passed" value={<span className="text-pass">{run.passedCases}</span>} />
        <KpiCard label="Failed" value={<span className="text-fail">{run.failedCases}</span>} hint="answer was wrong" />
        <KpiCard label="Errors" value={<span className="text-error">{run.errorCases}</span>} hint="no answer obtained" />
        <KpiCard label="Duration" value={formatDuration(run.durationMs)} />
        <KpiCard label="Avg latency" value={formatMs(avgLatency)} hint="end-to-end per case" />
      </section>

      <div className={`grid gap-6 ${selected ? "xl:grid-cols-[minmax(0,1fr)_420px]" : ""}`}>
        <div className="space-y-6">
          <section className="rounded-xl border border-line bg-panel p-5">
            <h2 className="mb-4 text-sm font-medium">By category</h2>
            <CategoryBreakdown results={results} />
          </section>

          <section className="overflow-hidden rounded-xl border border-line bg-panel">
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-5 py-4">
              <h2 className="text-sm font-medium">Results</h2>
              <div className="flex gap-1">
                {FILTERS.map((option) => (
                  <button
                    key={option}
                    onClick={() => setFilter(option)}
                    className={`rounded-md px-2.5 py-1 text-xs capitalize transition-colors ${
                      filter === option ? "bg-accent/20 text-ink" : "text-muted hover:bg-panel-2 hover:text-ink"
                    }`}
                  >
                    {option.toLowerCase()} <span className="font-mono text-muted">{counts[option]}</span>
                  </button>
                ))}
              </div>
            </div>

            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead className="text-left text-[11px] tracking-wider text-muted uppercase">
                  <tr>
                    <th className="px-5 py-3 font-medium">Case</th>
                    <th className="px-5 py-3 font-medium">Question</th>
                    <th className="px-5 py-3 font-medium">Status</th>
                    <th className="px-5 py-3 font-medium">Score</th>
                    <th className="px-5 py-3 font-medium">Outcome</th>
                    <th className="px-5 py-3 font-medium">Latency</th>
                  </tr>
                </thead>
                <tbody>
                  {visible.map((result) => (
                    <tr
                      key={result.id}
                      onClick={() => setSelectedId(result.id === selectedId ? null : result.id)}
                      className={`cursor-pointer border-t border-line transition-colors ${
                        result.id === selectedId ? "bg-accent/10" : "hover:bg-panel-2/70"
                      }`}
                    >
                      <td className="px-5 py-3">
                        <div className="font-mono text-xs font-semibold">{result.caseKey}</div>
                        <div className="text-[11px] text-muted capitalize">{prettyEnum(result.category)}</div>
                      </td>
                      <td className="max-w-md truncate px-5 py-3 text-muted" title={result.question}>
                        {result.question}
                      </td>
                      <td className="px-5 py-3">
                        <StatusBadge status={result.status} />
                      </td>
                      <td className="px-5 py-3 font-mono text-xs">{result.score?.toFixed(2) ?? "—"}</td>
                      <td className="px-5 py-3 font-mono text-[11px] text-muted">{result.actualOutcome ?? "—"}</td>
                      <td className="px-5 py-3 font-mono text-xs">{formatMs(result.latencyMs)}</td>
                    </tr>
                  ))}
                  {live && pending > 0 && filter === "ALL" && (
                    <tr className="border-t border-line">
                      <td colSpan={6} className="px-5 py-4 text-xs text-muted">
                        <span className="inline-flex items-center gap-2">
                          <LoaderCircle className="size-3.5 animate-spin" />
                          Waiting for {pending} more case{pending === 1 ? "" : "s"}…
                        </span>
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </section>
        </div>

        {selected && <ResultDetail result={selected} onClose={() => setSelectedId(null)} />}
      </div>
    </div>
  );
}