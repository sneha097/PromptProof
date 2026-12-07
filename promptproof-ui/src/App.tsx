import { lazy, Suspense } from "react";
import { Link, Route, Routes } from "react-router";
import Layout from "./components/Layout";

// Each page becomes its own chunk, downloaded only when that route is visited.
const OverviewPage = lazy(() => import("./pages/OverviewPage"));
const RunDetailPage = lazy(() => import("./pages/RunDetailPage"));
const ComparePage = lazy(() => import("./pages/ComparePage"));
const SuitesPage = lazy(() => import("./pages/SuitesPage"));
const ReviewQueuePage = lazy(() => import("./pages/ReviewQueuePage"));
const JudgePage = lazy(() => import("./pages/JudgePage"));
const AssistantPage = lazy(() => import("./pages/AssistantPage"));

function NotFound() {
  return (
    <div className="space-y-2">
      <h1 className="text-lg font-semibold">Page not found</h1>
      <Link to="/" className="text-sm text-accent hover:underline">
        Back to overview
      </Link>
    </div>
  );
}

function PageLoading() {
  return <p className="text-sm text-muted">Loading…</p>;
}

export default function App() {
  return (
    <Suspense fallback={<PageLoading />}>
      <Routes>
        <Route element={<Layout />}>
          <Route index element={<OverviewPage />} />
          <Route path="runs/:runId" element={<RunDetailPage />} />
          <Route path="runs/:runId/compare" element={<ComparePage />} />
          <Route path="suites" element={<SuitesPage />} />
          <Route path="review" element={<ReviewQueuePage />} />
          <Route path="judge" element={<JudgePage />} />
          <Route path="assistant" element={<AssistantPage />} />
          <Route path="*" element={<NotFound />} />
        </Route>
      </Routes>
    </Suspense>
  );
}