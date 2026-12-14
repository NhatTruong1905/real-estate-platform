import { useEffect, useState } from "react";
import { appointmentApi } from "./api";
import type { Appointment } from "./api";

export function useAppointments(propertyId: number, customerId: number, revision = 0) {
  const [retry, setRetry] = useState(0);
  const key = `${propertyId}:${customerId}:${revision}:${retry}`;
  const [result, setResult] = useState<{ key: string; data?: Appointment[]; error?: string }>();
  useEffect(() => {
    let alive = true;
    const controller = new AbortController();
    appointmentApi.list(propertyId, customerId, controller.signal).then(
      data => { if (alive) setResult({ key, data }); },
      failure => { if (alive) setResult({ key, error: failure instanceof Error ? failure.message : "Không tải được lịch hẹn." }); },
    );
    return () => { alive = false; controller.abort(); };
  }, [propertyId, customerId, key]);
  return { loading: result?.key !== key, data: result?.key === key ? result.data : undefined,
    error: result?.key === key ? result.error : undefined, refresh: () => setRetry(value => value + 1) };
}
