import type { ResultStatus, RunStatus } from "../api/types";

const STYLES: Record<RunStatus | ResultStatus, string> = {
  PASSED: "bg-pass/15 text-pass ring-pass/30",
  COMPLETED: "bg-pass/15 text-pass ring-pass/30",
  FAILED: "bg-fail/15 text-fail ring-fail/30",
  ERROR: "bg-error/15 text-error ring-error/30",
  RUNNING: "bg-running/15 text-running ring-running/30",
  QUEUED: "bg-muted/15 text-muted ring-muted/30",
};

export default function StatusBadge({ status }: { status: RunStatus | ResultStatus }) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full px-2 py-0.5 text-[11px] font-medium ring-1 ring-inset ${STYLES[status]}`}
    >
      {status === "RUNNING" && <span className="size-1.5 animate-pulse rounded-full bg-current" />}
      {status.toLowerCase()}
    </span>
  );
}