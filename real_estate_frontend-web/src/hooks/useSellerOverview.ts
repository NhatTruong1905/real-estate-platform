import { useEffect, useState } from "react";
import { sellerApi } from "../services/api/seller/sellerApi";
import { customerApi } from "../services/api/seller/customerApi";
import type { CustomerPage } from "../services/api/seller/customerApi";
import type { Property } from "../types";

interface OverviewData { properties: Property[]; customers: CustomerPage; waiting: number }

export function useSellerOverview() {
  const [revision, setRevision] = useState(0);
  const [result, setResult] = useState<{ revision: number; data?: OverviewData; error?: string }>();
  useEffect(() => {
    let active = true;
    Promise.all([
      sellerApi.listMyProperties(AbortSignal.timeout(20_000)),
      customerApi.list(new URLSearchParams({ page: "1", limit: "5" })),
      customerApi.list(new URLSearchParams({ page: "1", limit: "1", status: "1" })),
    ]).then(([properties, customers, pending]) => {
      if (active) setResult({ revision, data: { properties, customers, waiting: pending.totalItems } });
    }).catch((error: unknown) => {
      if (active) setResult({ revision, error: error instanceof Error ? error.message : "Không tải được tổng quan." });
    });
    return () => { active = false; };
  }, [revision]);
  return { data: result?.revision === revision ? result.data : undefined,
    error: result?.revision === revision ? result.error : undefined,
    loading: result?.revision !== revision, refresh: () => setRevision((value) => value + 1) };
}
