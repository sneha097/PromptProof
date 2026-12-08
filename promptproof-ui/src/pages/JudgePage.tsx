import { PageSkeleton } from "../components/Skeleton";
import { useState } from "react";
import { ShieldAlert, ShieldCheck } from "lucide-react";
import { useCalibrations, useJudgeStatus } from "../api/queries";
import type { CalibrationItem, JudgeLabel, JudgeStatus } from "../api/types";
import KpiCard from "../components/KpiCard";
import { formatDateTime, formatPercent, prettyEnum } from "../lib/format";

const LABELS: JudgeLabel[] = ["CORRECT", "PARTIALLY_CORRECT", "INCORRECT"];

const LABEL_STYLES: Record<JudgeLabel, string> = {
  CORRECT: "bg-pass/15 text-pass",
  PARTIALLY_CORRECT: "bg-error/15 text-error",
  INCORRECT: "bg-fail/15 text-fail",
};

function LabelPill({ label }: { label: JudgeLabel | null }) {
  if (!label) return <span className="rounded bg-muted/15 px-2 py-0.5 text-[11px] text-muted">error</span>;
  return <span className={`rounded px-2 py-0.5 text-[11px] font-medium ${LABEL_STYLES[label]}`}>{prettyEnum(label)}</span>;
}

/** Why the judge is (or is not) deciding right now, in plain words. */
function modeExplanation(status: JudgeStatus): string {
  const latest = status.latestCalibration;
  const bar = formatPercent(status.minAgreement * 100);
  if (!status.configured) return "No Gemini API key is configured, so the judge is off.";
  if (status.decisive) {
    return `Calibrated at ${formatPercent((latest?.passFailAgreement ?? 0) * 100)} pass/fail agreement (bar: ${bar}) for this exact model and prompt version. It decides results and supersedes literal fact matching.`;
  }
  if (!status.decisiveRequested) return "Decisive mode is switched off in configuration. Verdicts are shown for information only.";
  if (!latest) return `No calibration exists for ${status.model} / ${status.promptVersion} yet. Run scripts\\calibrate-judge.ps1.`;
  return `The latest calibration did not reach the ${bar} bar (or too few items were graded), so verdicts stay advisory.`;
}

function percent(value: number | null): string {
  return value == null ? "—" : formatPercent(value * 100);
}

export default function JudgePage() {
  const status = useJudgeStatus();
  const calibrations = useCalibrations();
  const [onlyDisagreements, setOnlyDisagreements] = useState(true);

  if (status.isPending || calibrations.isPending) return <PageSkeleton />;
  if (status.isError) return <p className="text-sm text-fail">{status.error.message}</p>;
  if (calibrations.isError) return <p className="text-sm text-fail">{calibrations.error.message}</p>;

  const judge = status.data;
  const latest =
    calibrations.data.find((c) => c.judgeModel === judge.model && c.promptVersion === judge.promptVersion) ??
    calibrations.data[0];
  const items: CalibrationItem[] = latest
    ? onlyDisagreements
      ? latest.items.filter((item) => !item.passFailMatch)
      : latest.items
    : [];

  return (
    <div className="mx-auto max-w-7xl space-y-6">
      <header>
        <h1 className="text-xl font-semibold tracking-tight">LLM judge</h1>
        <p className="mt-1 text-sm text-muted">
          {judge.model} · prompt {judge.promptVersion} · trusted only after agreeing with human labels
        </p>
      </header>

      <div
        className={`flex gap-3 rounded-xl border p-4 text-sm ${
          judge.decisive ? "border-pass/40 bg-pass/10 text-pass" : "border-line bg-panel text-ink"
        }`}
      >
        {judge.decisive ? <ShieldCheck className="mt-0.5 size-5 shrink-0" /> : <ShieldAlert className="mt-0.5 size-5 shrink-0 text-error" />}
        <div>
          <div className="font-semibold">{judge.decisive ? "Decisive" : "Advisory"}</div>
          <div className="mt-0.5 opacity-90">{modeExplanation(judge)}</div>
        </div>
      </div>

      {!latest ? (
        <div className="rounded-xl border border-dashed border-line p-10 text-center text-sm text-muted">
          No calibrations yet. Run <span className="font-mono text-ink">.\scripts\calibrate-judge.ps1</span> with the backend
          running.
        </div>
      ) : (
        <>
          <section className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-5">
            <KpiCard
              label="Pass/fail agreement"
              value={<span className={latest.trusted ? "text-pass" : "text-error"}>{percent(latest.passFailAgreement)}</span>}
              hint={`bar: ${percent(latest.minAgreement)}`}
            />
            <KpiCard label="Exact label agreement" value={percent(latest.exactAgreement)} hint="same label as the human" />
            <KpiCard label="False passes" value={<span className="text-fail">{latest.falsePasses}</span>} hint="judge too lenient: hides bugs" />
            <KpiCard label="False fails" value={latest.falseFails} hint="judge too strict" />
            <KpiCard label="Graded" value={`${latest.gradedItems}/${latest.totalItems}`} hint={formatDateTime(latest.createdAt)} />
          </section>

          <section className="rounded-xl border border-line bg-panel p-5">
            <h2 className="text-sm font-medium">Confusion matrix</h2>
            <p className="mt-0.5 text-xs text-muted">Rows: human label. Columns: judge verdict. The diagonal is agreement.</p>
            <div className="mt-4 overflow-x-auto">
              <table className="text-sm">
                <thead>
                  <tr>
                    <th className="px-3 py-2 text-left text-[11px] font-medium tracking-wider text-muted uppercase">Human ↓ / Judge →</th>
                    {LABELS.map((label) => (
                      <th key={label} className="px-3 py-2 text-center">
                        <LabelPill label={label} />
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {LABELS.map((human) => (
                    <tr key={human}>
                      <td className="px-3 py-2">
                        <LabelPill label={human} />
                      </td>
                      {LABELS.map((judgeLabel) => {
                        const count = latest.confusion[human]?.[judgeLabel] ?? 0;
                        const diagonal = human === judgeLabel;
                        const falsePass = judgeLabel === "CORRECT" && human !== "CORRECT" && count > 0;
                        return (
                          <td key={judgeLabel} className="px-3 py-2 text-center">
                            <div
                              className={`mx-auto grid size-12 place-items-center rounded-lg font-mono ${
                                diagonal
                                  ? "bg-pass/15 text-pass"
                                  : falsePass
                                    ? "bg-fail/20 font-semibold text-fail"
                                    : count > 0
                                      ? "bg-error/10 text-error"
                                      : "bg-panel-2 text-muted"
                              }`}
                            >
                              {count}
                            </div>
                          </td>
                        );
                      })}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>

          <section className="overflow-hidden rounded-xl border border-line bg-panel">
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-5 py-4">
              <h2 className="text-sm font-medium">Items</h2>
              <label className="flex items-center gap-2 text-xs text-muted">
                <input type="checkbox" checked={onlyDisagreements} onChange={(e) => setOnlyDisagreements(e.target.checked)} />
                Only disagreements and errors
              </label>
            </div>
            {items.length === 0 ? (
              <p className="px-5 py-10 text-center text-sm text-muted">The judge agreed with every human label on pass/fail.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead className="text-left text-[11px] tracking-wider text-muted uppercase">
                    <tr>
                      <th className="px-5 py-3 font-medium">Item</th>
                      <th className="px-5 py-3 font-medium">Answer graded</th>
                      <th className="px-5 py-3 font-medium">Human</th>
                      <th className="px-5 py-3 font-medium">Judge</th>
                      <th className="px-5 py-3 font-medium">Judge reasoning</th>
                    </tr>
                  </thead>
                  <tbody>
                    {items.map((item) => (
                      <tr key={item.key} className="border-t border-line align-top">
                        <td className="px-5 py-3">
                          <div className="font-mono text-xs font-semibold">{item.key}</div>
                          <div className="max-w-[16rem] text-xs text-muted">{item.question}</div>
                        </td>
                        <td className="max-w-sm px-5 py-3 text-xs">{item.assistantAnswer}</td>
                        <td className="px-5 py-3">
                          <LabelPill label={item.humanLabel} />
                        </td>
                        <td className="px-5 py-3">
                          <LabelPill label={item.judgeLabel} />
                        </td>
                        <td className="max-w-md px-5 py-3 text-xs text-muted">{item.reasoning ?? item.error ?? "—"}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}