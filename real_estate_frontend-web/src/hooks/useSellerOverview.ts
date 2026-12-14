import { useEffect, useState } from "react";
import { overviewApi } from "../services/api/seller/overviewApi";
import type { SellerOverviewData } from "../services/api/seller/overviewApi";

export function useSellerOverview() {
  const [revision, setRevision] = useState(0);
  const [result, setResult] = useState<{ revision: number; data?: SellerOverviewData; error?: string }>();
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    overviewApi.get(controller.signal).then((data) => {
      if (active) setResult({ revision, data });
    }).catch((error: unknown) => {
      if (active) setResult({ revision, error: error instanceof Error ? error.message : "Không tải được tổng quan." });
    });
    return () => { active = false; controller.abort(); };
  }, [revision]);
  return { data: result?.revision === revision ? result.data : undefined,
    error: result?.revision === revision ? result.error : undefined,
    loading: result?.revision !== revision, refresh: () => setRevision((value) => value + 1) };
}
