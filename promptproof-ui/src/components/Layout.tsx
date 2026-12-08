import { useEffect, useState, type ReactNode } from "react";
import { NavLink, Outlet, useLocation } from "react-router";
import { FlaskConical, Inbox, LayoutDashboard, Menu, MessageSquare, Scale, X } from "lucide-react";
import { useFeedback, useHealth } from "../api/queries";
import ErrorBoundary from "./ErrorBoundary";

import { healthUrls } from "../api/client";

/** Browser-tab title for each route. */
const TITLES: Array<[RegExp, string]> = [
  [/^\/$/, "Overview"],
  [/^\/runs\/[^/]+\/compare$/, "Compare runs"],
  [/^\/runs\//, "Run"],
  [/^\/suites/, "Test suites"],
  [/^\/review/, "Review queue"],
  [/^\/judge/, "LLM judge"],
  [/^\/assistant/, "HR Assist"],
];

function Logo() {
  return (
    <div className="flex items-center gap-2.5">
      <img src="/favicon.svg" alt="" className="size-8" />
      <div>
        <div className="text-sm font-semibold tracking-tight">PromptProof</div>
        <div className="text-[11px] text-muted">AI quality engineering</div>
      </div>
    </div>
  );
}

function HealthDot({ label, url }: { label: string; url: string }) {
  const { data, isPending } = useHealth(url);
  const tone = isPending ? "bg-muted" : data ? "bg-pass" : "bg-fail";
  const text = isPending ? "checking" : data ? "online" : "offline";
  return (
    <div className="flex items-center gap-2 text-xs">
      <span className={`size-2 rounded-full ${tone}`} aria-hidden="true" />
      <span className="flex-1 text-ink/80">{label}</span>
      <span className="text-muted">{text}</span>
    </div>
  );
}

function NavItem({
  to,
  icon,
  children,
  badge,
  onNavigate,
}: {
  to: string;
  icon: ReactNode;
  children: ReactNode;
  badge?: number;
  onNavigate?: () => void;
}) {
  return (
    <NavLink
      to={to}
      onClick={onNavigate}
      className={({ isActive }) =>
        `flex items-center gap-3 rounded-lg px-3 py-2 text-sm transition-colors ${
          isActive ? "bg-accent/15 text-ink" : "text-muted hover:bg-panel-2 hover:text-ink"
        }`
      }
    >
      {icon}
      <span className="flex-1">{children}</span>
      {badge !== undefined && badge > 0 && (
        <span className="rounded-full bg-fail/20 px-1.5 py-0.5 font-mono text-[10px] text-fail" aria-label={`${badge} to review`}>
          {badge}
        </span>
      )}
    </NavLink>
  );
}

/** The same navigation, used by the desktop sidebar and the mobile drawer. */
function SidebarContent({ onNavigate }: { onNavigate?: () => void }) {
  const feedback = useFeedback();
  const toReview = feedback.data?.filter((item) => item.status === "NEW" && item.rating === "DOWN").length ?? 0;

  return (
    <>
      <div className="mb-2 px-3 text-[10px] tracking-wider text-muted uppercase">Quality</div>
      <nav className="flex flex-col gap-1" aria-label="Quality">
        <NavItem to="/" icon={<LayoutDashboard className="size-4" />} onNavigate={onNavigate}>
          Overview
        </NavItem>
        <NavItem to="/suites" icon={<FlaskConical className="size-4" />} onNavigate={onNavigate}>
          Test suites
        </NavItem>
        <NavItem to="/review" icon={<Inbox className="size-4" />} badge={toReview} onNavigate={onNavigate}>
          Review queue
        </NavItem>
        <NavItem to="/judge" icon={<Scale className="size-4" />} onNavigate={onNavigate}>
          Judge
        </NavItem>
      </nav>

      <div className="mt-6 mb-2 px-3 text-[10px] tracking-wider text-muted uppercase">System under test</div>
      <nav className="flex flex-col gap-1" aria-label="System under test">
        <NavItem to="/assistant" icon={<MessageSquare className="size-4" />} onNavigate={onNavigate}>
          HR Assist
        </NavItem>
      </nav>

      <div className="mt-auto space-y-2 border-t border-line px-2 pt-4">
        <div className="text-[10px] tracking-wider text-muted uppercase">Services</div>
             <HealthDot label="PromptProof API" url={healthUrls.promptProof} />
        <HealthDot label="HR Assist" url={healthUrls.hrAssist} />
      </div>
    </>
  );
}

export default function Layout() {
  const location = useLocation();
  const [menuOpen, setMenuOpen] = useState(false);
  const title = TITLES.find(([pattern]) => pattern.test(location.pathname))?.[1] ?? "PromptProof";

  // Syncing with something outside React (the browser tab) is exactly what effects are for.
  useEffect(() => {
    document.title = `${title} · PromptProof`;
  }, [title]);

  return (
    <div className="flex min-h-screen flex-col md:flex-row">
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:fixed focus:top-3 focus:left-3 focus:z-50 focus:rounded-lg focus:bg-accent focus:px-3 focus:py-2 focus:text-sm focus:text-white"
      >
        Skip to content
      </a>

      {/* Desktop: a permanent sidebar. */}
      <aside className="hidden w-60 shrink-0 flex-col border-r border-line bg-panel/60 px-4 py-5 md:flex">
        <div className="mb-8 px-2">
          <Logo />
        </div>
        <SidebarContent />
      </aside>

      {/* Mobile: a top bar and a slide-out drawer. */}
      <header className="flex items-center justify-between border-b border-line bg-panel/80 px-4 py-3 md:hidden">
        <Logo />
        <button
          onClick={() => setMenuOpen(true)}
          className="rounded-lg p-2 text-muted hover:bg-panel-2 hover:text-ink"
          aria-label="Open menu"
          aria-expanded={menuOpen}
        >
          <Menu className="size-5" />
        </button>
      </header>
      {menuOpen && (
        <div className="fixed inset-0 z-40 md:hidden" role="dialog" aria-modal="true" aria-label="Menu">
          <div className="absolute inset-0 bg-black/60" onClick={() => setMenuOpen(false)} />
          <aside className="absolute inset-y-0 left-0 flex w-64 flex-col border-r border-line bg-panel px-4 py-5">
            <div className="mb-8 flex items-center justify-between px-2">
              <Logo />
              <button
                onClick={() => setMenuOpen(false)}
                className="rounded-lg p-1.5 text-muted hover:bg-panel-2 hover:text-ink"
                aria-label="Close menu"
              >
                <X className="size-4" />
              </button>
            </div>
            <SidebarContent onNavigate={() => setMenuOpen(false)} />
          </aside>
        </div>
      )}

      <main id="main" className="min-w-0 flex-1 px-4 py-6 sm:px-6 lg:px-10">
        {/* Keyed by path: navigating away from a crashed page resets the boundary. */}
        <ErrorBoundary key={location.pathname}>
          <Outlet />
        </ErrorBoundary>
      </main>
    </div>
  );
}