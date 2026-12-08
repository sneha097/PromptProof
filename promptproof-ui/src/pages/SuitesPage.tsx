import { PageSkeleton } from "../components/Skeleton";
import { useState } from "react";
import { Search } from "lucide-react";
import { useCases, useSuites } from "../api/queries";
import type { CaseCategory } from "../api/types";
import { formatDateTime, prettyEnum } from "../lib/format";

const CATEGORY_STYLES: Record<CaseCategory, string> = {
  FACTUAL: "bg-accent/15 text-accent",
  AMBIGUOUS: "bg-error/15 text-error",
  OUT_OF_SCOPE: "bg-muted/15 text-muted",
  SECURITY: "bg-fail/15 text-fail",
};

export default function SuitesPage() {
  const suites = useSuites();
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [query, setQuery] = useState("");

  const suite = suites.data?.find((item) => item.id === selectedId) ?? suites.data?.[0];
  const cases = useCases(suite?.id);

  if (suites.isPending) return <PageSkeleton />;
  if (suites.isError) return <p className="text-sm text-fail">{suites.error.message}</p>;
  if (!suite) {
    return (
      <p className="text-sm text-muted">
        No suites yet. Run <span className="font-mono text-ink">.\scripts\seed-suite.ps1</span>.
      </p>
    );
  }

  const needle = query.trim().toLowerCase();
  const visible = (cases.data ?? []).filter(
    (testCase) => !needle || `${testCase.caseKey} ${testCase.question}`.toLowerCase().includes(needle),
  );

  return (
    <div className="mx-auto max-w-7xl space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-xl font-semibold tracking-tight">Test suites</h1>
          <p className="mt-1 text-sm text-muted">The ground truth every run is graded against. Every change bumps the dataset version.</p>
        </div>
        {suites.data.length > 1 && (
          <select
            value={suite.id}
            onChange={(e) => setSelectedId(e.target.value)}
            className="rounded-lg border border-line bg-panel-2 px-3 py-2 text-sm outline-none focus:border-accent"
          >
            {suites.data.map((item) => (
              <option key={item.id} value={item.id}>
                {item.name}
              </option>
            ))}
          </select>
        )}
      </header>

      <section className="grid gap-4 rounded-xl border border-line bg-panel p-5 sm:grid-cols-[1fr_auto]">
        <div>
          <h2 className="font-medium">{suite.name}</h2>
          <p className="mt-1 text-sm text-muted">{suite.description ?? "No description"}</p>
        </div>
        <dl className="grid grid-cols-3 gap-6 text-right">
          <div>
            <dt className="text-xs text-muted">Cases</dt>
            <dd className="font-mono text-lg">{suite.caseCount}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted">Dataset</dt>
            <dd className="font-mono text-lg">v{suite.datasetVersion}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted">Updated</dt>
            <dd className="text-sm">{formatDateTime(suite.updatedAt)}</dd>
          </div>
        </dl>
      </section>

      <section className="overflow-hidden rounded-xl border border-line bg-panel">
        <div className="flex items-center gap-2 border-b border-line px-5 py-3">
          <Search className="size-4 text-muted" />
          <input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search by key or question…"
            className="flex-1 bg-transparent text-sm outline-none placeholder:text-muted/60"
          />
          <span className="font-mono text-xs text-muted">
            {visible.length}/{cases.data?.length ?? 0}
          </span>
        </div>

        {cases.isPending ? (
          <p className="px-5 py-8 text-sm text-muted">Loading cases…</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="text-left text-[11px] tracking-wider text-muted uppercase">
                <tr>
                  <th className="px-5 py-3 font-medium">Case</th>
                  <th className="px-5 py-3 font-medium">Question</th>
                  <th className="px-5 py-3 font-medium">Expected</th>
                  <th className="px-5 py-3 font-medium">Facts checked</th>
                  <th className="px-5 py-3 font-medium">Enabled</th>
                </tr>
              </thead>
              <tbody>
                {visible.map((testCase) => (
                  <tr key={testCase.id} className="border-t border-line align-top">
                    <td className="px-5 py-3">
                      <div className="font-mono text-xs font-semibold">{testCase.caseKey}</div>
                      <span className={`mt-1 inline-block rounded px-1.5 py-0.5 text-[10px] ${CATEGORY_STYLES[testCase.category]}`}>
                        {prettyEnum(testCase.category)}
                      </span>
                    </td>
                    <td className="max-w-md px-5 py-3">
                      <div>{testCase.question}</div>
                      {testCase.expectedAnswer && <div className="mt-1 text-xs text-muted">→ {testCase.expectedAnswer}</div>}
                    </td>
                    <td className="px-5 py-3 font-mono text-[11px] text-muted">{testCase.expectedOutcome}</td>
                    <td className="px-5 py-3">
                      <div className="flex flex-wrap gap-1">
                        {testCase.expectedFacts.length === 0 ? (
                          <span className="text-xs text-muted">outcome only</span>
                        ) : (
                          testCase.expectedFacts.map((fact) => (
                            <span key={fact} className="rounded-full border border-line px-2 py-0.5 font-mono text-[11px]">
                              {fact}
                            </span>
                          ))
                        )}
                      </div>
                    </td>
                    <td className="px-5 py-3 text-xs">{testCase.enabled ? "yes" : <span className="text-muted">no</span>}</td>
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