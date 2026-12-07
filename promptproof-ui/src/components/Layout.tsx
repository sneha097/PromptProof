import type { ReactNode } from "react";
import { NavLink, Outlet } from "react-router";
import { Activity, FlaskConical, Inbox, LayoutDashboard, MessageSquare, Scale } from "lucide-react";
import { useFeedback, useHealth } from "../api/queries";

function HealthDot({ label, url }: { label: string; url: string }) {
  const { data, isPending } = useHealth(url);
  const tone = isPending ? "bg-muted" : data ? "bg-pass" : "bg-fail";
  const text = isPending ? "checking" : data ? "online" : "offline";
  return (
    <div className="flex items-center gap-2 text-xs">
      <span className={`size-2 rounded-full ${tone}`} />
      <span className="flex-1 text-ink/80">{label}</span>
      <span className="text-muted">{text}</span>
    </div>
  );
}

function NavItem({ to, icon, children, badge }: { to: string; icon: ReactNode; children: ReactNode; badge?: number }) {
  return (
    <NavLink
      to={to}
      className={({ isActive }) =>
        `flex items-center gap-3 rounded-lg px-3 py-2 text-sm transition-colors ${
          isActive ? "bg-accent/15 text-ink" : "text-muted hover:bg-panel-2 hover:text-ink"
        }`
      }
    >
      {icon}
      <span className="flex-1">{children}</span>
      {badge !== undefined && badge > 0 && (
        <span className="rounded-full bg-fail/20 px-1.5 py-0.5 font-mono text-[10px] text-fail">{badge}</span>
      )}
    </NavLink>
  );
}

export default function Layout() {
  const feedback = useFeedback();
  const toReview = feedback.data?.filter((item) => item.status === "NEW" && item.rating === "DOWN").length ?? 0;

  return (
    <div className="flex min-h-screen">
      <aside className="hidden w-60 shrink-0 flex-col border-r border-line bg-panel/60 px-4 py-5 md:flex">
        <div className="mb-8 flex items-center gap-2.5 px-2">
          <div className="grid size-8 place-items-center rounded-lg bg-accent/20 text-accent">
            <Activity className="size-4" />
          </div>
          <div>
            <div className="text-sm font-semibold tracking-tight">PromptProof</div>
            <div className="text-[11px] text-muted">AI quality engineering</div>
          </div>
        </div>

        <div className="mb-2 px-3 text-[10px] tracking-wider text-muted uppercase">Quality</div>
        <nav className="flex flex-col gap-1">
          <NavItem to="/" icon={<LayoutDashboard className="size-4" />}>
            Overview
          </NavItem>
          <NavItem to="/suites" icon={<FlaskConical className="size-4" />}>
            Test suites
          </NavItem>
          <NavItem to="/review" icon={<Inbox className="size-4" />} badge={toReview}>
            Review queue
          </NavItem>
          <NavItem to="/judge" icon={<Scale className="size-4" />}>
            Judge
          </NavItem>
        </nav>

        <div className="mt-6 mb-2 px-3 text-[10px] tracking-wider text-muted uppercase">System under test</div>
        <nav className="flex flex-col gap-1">
          <NavItem to="/assistant" icon={<MessageSquare className="size-4" />}>
            HR Assist
          </NavItem>
        </nav>

        <div className="mt-auto space-y-2 border-t border-line px-2 pt-4">
          <div className="text-[10px] tracking-wider text-muted uppercase">Services</div>
          <HealthDot label="PromptProof API" url="/actuator/health" />
          <HealthDot label="HR Assist" url="/hr-assist/actuator/health" />
        </div>
      </aside>

      <main className="min-w-0 flex-1 px-6 py-6 lg:px-10">
        <Outlet />
      </main>
    </div>
  );
}