import { useEffect } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "./client";
import type { ConvertFeedbackRequest, Run, StartRunRequest } from "./types";
export const queryKeys = {
  suites: ["suites"] as const,
  runs: ["runs"] as const,
  run: (runId: string) => ["runs", runId] as const,
  results: (runId: string) => ["runs", runId, "results"] as const,
  health: (url: string) => ["health", url] as const,
};

export function isActive(run: Run | undefined): boolean {
  return run?.status === "QUEUED" || run?.status === "RUNNING";
}

export function useSuites() {
  return useQuery({ queryKey: queryKeys.suites, queryFn: () => api.listSuites() });
}

/** The runs list polls only while some run is still active. */
export function useRuns() {
  return useQuery({
    queryKey: queryKeys.runs,
    queryFn: () => api.listRuns(),
    refetchInterval: (query) => (query.state.data?.some((run) => isActive(run)) ? 3000 : false),
  });
}

export function useRun(runId: string) {
  return useQuery({
    queryKey: queryKeys.run(runId),
    queryFn: () => api.getRun(runId),
    refetchInterval: (query) => (isActive(query.state.data) ? 2000 : false),
  });
}

/** Results poll while the run is active, and refresh once more when it finishes so the last case is never missed. */
export function useRunResults(run: Run | undefined) {
  const queryClient = useQueryClient();
  const runId = run?.id;
  const live = isActive(run);
  const finished = run !== undefined && !live;

  useEffect(() => {
    if (runId && finished) {
      void queryClient.invalidateQueries({ queryKey: queryKeys.results(runId) });
    }
  }, [runId, finished, queryClient]);

  return useQuery({
    queryKey: queryKeys.results(runId ?? "none"),
    queryFn: () => api.getResults(runId as string),
    enabled: runId !== undefined,
    refetchInterval: live ? 2000 : false,
  });
}

export function useStartRun() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: StartRunRequest) => api.startRun(body),
    onSuccess: (run) => {
      queryClient.setQueryData(queryKeys.run(run.id), run);
      void queryClient.invalidateQueries({ queryKey: queryKeys.runs });
    },
  });
}

/** Service status for the sidebar. A down service resolves to false instead of throwing. */
export function useHealth(url: string) {
  return useQuery({
    queryKey: queryKeys.health(url),
    queryFn: async () => {
      try {
        const response = await fetch(url);
        return response.ok;
      } catch {
        return false;
      }
    },
    refetchInterval: 15_000,
    retry: false,
  });
}


/** A comparison only changes if runs change, so it is cached by (run, baseline) and never polled. */
export function useComparison(runId: string, baselineId: string | undefined) {
  return useQuery({
    queryKey: ["runs", runId, "comparison", baselineId ?? "previous"] as const,
    queryFn: () => api.compareRuns(runId, baselineId),
    retry: false,
  });
}

export function useJudgeStatus() {
  return useQuery({ queryKey: ["judge", "status"] as const, queryFn: () => api.judgeStatus() });
}

export function useCalibrations() {
  return useQuery({ queryKey: ["judge", "calibrations"] as const, queryFn: () => api.listCalibrations() });
}

export function useCases(suiteId: string | undefined) {
  return useQuery({
    queryKey: ["suites", suiteId ?? "none", "cases"] as const,
    queryFn: () => api.listCases(suiteId as string),
    enabled: suiteId !== undefined,
  });
}

export function useFeedback() {
  return useQuery({ queryKey: ["feedback"] as const, queryFn: () => api.listFeedback() });
}

/** Review actions refresh the queue AND the suites (a conversion adds a case and bumps the dataset version). */
export function useReviewFeedback() {
  const queryClient = useQueryClient();
  const onSuccess = () => {
    void queryClient.invalidateQueries({ queryKey: ["feedback"] });
    void queryClient.invalidateQueries({ queryKey: ["suites"] });
  };
  const dismiss = useMutation({ mutationFn: (id: string) => api.dismissFeedback(id), onSuccess });
  const convert = useMutation({
    mutationFn: ({ id, body }: { id: string; body: ConvertFeedbackRequest }) => api.convertFeedback(id, body),
    onSuccess,
  });
  return { dismiss, convert };
}