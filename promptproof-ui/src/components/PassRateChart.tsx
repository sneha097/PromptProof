import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import type { Run } from "../api/types";
import { runName } from "../lib/format";

const ACCENT = "#5b8cff";
const GRID = "#222b3a";
const MUTED = "#8b95a7";

interface Point {
  idx: string;
  passRate: number;
  label: string;
  datasetVersion: number;
}

interface ChartTooltipProps {
  active?: boolean;
  payload?: ReadonlyArray<{ payload?: Point }>;
}

/** Recharts injects `active` and `payload` when it renders this element. */
function ChartTooltip({ active, payload }: ChartTooltipProps) {
  const point = payload?.[0]?.payload;
  if (!active || !point) return null;
  return (
    <div className="rounded-lg border border-line bg-panel-2 px-3 py-2 text-xs shadow-xl">
      <div className="font-medium text-ink">{point.label}</div>
      <div className="mt-1 text-muted">
        Pass rate <span className="font-mono text-ink">{point.passRate.toFixed(1)}%</span>
        <span className="mx-1.5">·</span>
        dataset v{point.datasetVersion}
      </div>
    </div>
  );
}

export default function PassRateChart({ runs }: { runs: Run[] }) {
  // API returns newest first; the chart reads left (oldest) to right (newest).
  const data: Point[] = runs
    .filter((run) => run.status === "COMPLETED" && run.passRate != null && !run.incident)    .slice()
    .reverse()
    .map((run, index) => ({
      idx: `#${index + 1}`,
      passRate: run.passRate ?? 0,
      label: runName(run),
      datasetVersion: run.datasetVersion,
    }));

  if (data.length < 2) {
    return (
      <div className="grid h-56 place-items-center text-sm text-muted">
        The trend appears after two completed runs.
      </div>
    );
  }

  return (
    <div className="h-56">
      <ResponsiveContainer width="100%" height="100%">
        <AreaChart data={data} margin={{ top: 8, right: 8, left: -16, bottom: 0 }}>
          <defs>
            <linearGradient id="passFill" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor={ACCENT} stopOpacity={0.35} />
              <stop offset="100%" stopColor={ACCENT} stopOpacity={0} />
            </linearGradient>
          </defs>
          <CartesianGrid stroke={GRID} vertical={false} />
          <XAxis dataKey="idx" stroke={MUTED} fontSize={11} tickLine={false} axisLine={false} />
          <YAxis
            domain={[0, 100]}
            ticks={[0, 25, 50, 75, 100]}
            stroke={MUTED}
            fontSize={11}
            tickLine={false}
            axisLine={false}
            tickFormatter={(value: number) => `${value}%`}
          />
          <Tooltip content={<ChartTooltip />} cursor={{ stroke: GRID }} />
          <Area
            type="monotone"
            dataKey="passRate"
            stroke={ACCENT}
            strokeWidth={2}
            fill="url(#passFill)"
            dot={{ r: 3, fill: ACCENT }}
            activeDot={{ r: 5 }}
          />
        </AreaChart>
      </ResponsiveContainer>
    </div>
  );
}