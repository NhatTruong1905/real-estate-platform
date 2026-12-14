import { useEffect, useRef, useState } from "react";
import { customerApi } from "../services/api/seller/customerApi";
import type { CustomerActivity, CustomerPage, SellerCustomer } from "../services/api/seller/customerApi";

export function useSellerCustomers(query: string, chatRevision = 0) {
  const [revision, setRevision] = useState(0);
  const key = `${query}:${revision}:${chatRevision}`;
  const [result, setResult] = useState<{ key: string; data?: CustomerPage; error?: string }>();
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    customerApi.list(new URLSearchParams(query), controller.signal).then(
      (data) => { if (active) setResult({ key, data }); },
      (error: unknown) => { if (active) setResult({ key, error: error instanceof Error ? error.message : "Không tải được khách hàng." }); },
    );
    return () => { active = false; controller.abort(); };
  }, [key, query]);
  return { loading: result?.key !== key, data: result?.key === key ? result.data : undefined,
    error: result?.key === key ? result.error : undefined, refresh: () => setRevision((value) => value + 1) };
}

export function useCustomerActivities(customer: SellerCustomer, onCompleted: () => void, chatRevision = 0) {
  const [revision, setRevision] = useState(0);
  const key = `${revision}:${chatRevision}`;
  const [result, setResult] = useState<{ key: string; data?: CustomerActivity[]; error?: string }>();
  const [saving, setSaving] = useState(false);
  const [actionError, setActionError] = useState("");
  const [completed, setCompleted] = useState(false);
  const locked = useRef(false);
  const mounted = useRef(false);
  useEffect(() => { mounted.current = true; return () => { mounted.current = false; }; }, []);
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    customerApi.activities(customer.customerId, customer.propertyId, controller.signal).then(
      (data) => { if (active) setResult({ key, data }); },
      (error: unknown) => { if (active) setResult({ key, error: error instanceof Error ? error.message : "Không tải được lịch sử." }); },
    );
    return () => { active = false; controller.abort(); };
  }, [customer.customerId, customer.propertyId, key]);
  const data = result?.key === key ? result.data : undefined;
  const canComplete = Boolean(data?.some((activity) => activity.status === 1 &&
    ["MESSAGE", "VIEWING"].includes(activity.interactionTypeCode?.toUpperCase() || "")));
  async function complete() {
    if (locked.current || !canComplete) return;
    locked.current = true; setSaving(true); setActionError("");
    try {
      await customerApi.complete(customer.customerId, customer.propertyId);
      if (mounted.current) { setCompleted(true); setRevision((value) => value + 1); onCompleted(); }
    } catch (error) {
      if (mounted.current) setActionError(error instanceof Error ? error.message : "Chưa thể cập nhật. Vui lòng thử lại.");
    } finally { locked.current = false; if (mounted.current) setSaving(false); }
  }
  return { data, loading: result?.key !== key, error: result?.key === key ? result.error : undefined,
    actionError, saving, completed: completed && !canComplete, canComplete, complete, retry: () => setRevision((value) => value + 1) };
}
