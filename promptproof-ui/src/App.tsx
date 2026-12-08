import { lazy, Suspense } from "react";
import { Link, Route, Routes } from "react-router";
import Layout from "./components/Layout";
import { PageSkeleton } from "./components/Skeleton";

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

export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<Suspense fallback={<PageSkeleton />}><OverviewPage /></Suspense>} />
        <Route path="runs/:runId" element={<Suspense fallback={<PageSkeleton />}><RunDetailPage /></Suspense>} />
        <Route path="runs/:runId/compare" element={<Suspense fallback={<PageSkeleton />}><ComparePage /></Suspense>} />
        <Route path="suites" element={<Suspense fallback={<PageSkeleton />}><SuitesPage /></Suspense>} />
        <Route path="review" element={<Suspense fallback={<PageSkeleton />}><ReviewQueuePage /></Suspense>} />
        <Route path="judge" element={<Suspense fallback={<PageSkeleton />}><JudgePage /></Suspense>} />
        <Route path="assistant" element={<Suspense fallback={<PageSkeleton />}><AssistantPage /></Suspense>} />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  );
}