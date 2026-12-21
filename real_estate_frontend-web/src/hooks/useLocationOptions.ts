import { useEffect, useState } from "react";
import { locationApi, type LocationOption } from "../services/api/catalog/locationApi";

type Result = { key: string; items: LocationOption[]; error: string };

function useLocationList(key: string, district: boolean) {
  const [result, setResult] = useState<Result>();
  const [attempt, setAttempt] = useState(0);
  const requestKey = `${key}:${attempt}`;
  useEffect(() => {
    if (!key) return;
    let active = true;
    const controller = new AbortController();
    const timeout = window.setTimeout(() => controller.abort(), 15000);
    const pending = district ? locationApi.districts(controller.signal) : locationApi.wards(key, controller.signal);
    pending.then((items) => {
      if (active) setResult({ key: requestKey, items, error: "" });
    }).catch(() => {
      if (active) setResult({ key: requestKey, items: [], error: "Chưa tải được danh mục. Vui lòng thử lại." });
    }).finally(() => window.clearTimeout(timeout));
    return () => {
      active = false;
      window.clearTimeout(timeout);
      controller.abort();
    };
  }, [key, district, requestKey]);
  const current = result?.key === requestKey ? result : undefined;
  return {
    items: key ? current?.items ?? [] : [],
    loading: Boolean(key) && !current,
    error: key ? current?.error ?? "" : "",
    retry: () => setAttempt((value) => value + 1),
  };
}

export function useLocationOptions(districtId: string) {
  const districts = useLocationList("districts", true);
  const wards = useLocationList(districtId, false);
  return { districts, wards };
}
