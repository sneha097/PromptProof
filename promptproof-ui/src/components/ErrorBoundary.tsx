import { Component, type ErrorInfo, type ReactNode } from "react";

interface State {
  error: Error | null;
}

/**
 * Catches errors thrown while a page renders (including a page chunk that fails to download after a deploy)
 * and shows a recovery panel instead of a blank screen. Error boundaries are still class components in React.
 */
export default class ErrorBoundary extends Component<{ children: ReactNode }, State> {
  state: State = { error: null };

  static getDerivedStateFromError(error: Error): State {
    return { error };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error("Page crashed", error, info.componentStack);
  }

  render() {
    if (!this.state.error) {
      return this.props.children;
    }
    return (
      <div role="alert" className="mx-auto max-w-xl space-y-4 rounded-xl border border-fail/30 bg-fail/10 p-6">
        <h1 className="text-lg font-semibold text-fail">Something went wrong on this page</h1>
        <p className="font-mono text-xs text-muted">{this.state.error.message}</p>
        <div className="flex gap-3 text-sm">
          <button
            onClick={() => this.setState({ error: null })}
            className="rounded-lg bg-accent px-3 py-1.5 font-medium text-white hover:bg-accent/90"
          >
            Try again
          </button>
          <button onClick={() => window.location.assign("/")} className="rounded-lg px-3 py-1.5 text-muted hover:text-ink">
            Back to overview
          </button>
        </div>
      </div>
    );
  }
}