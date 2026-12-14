import { useEffect, useRef, useState } from "react";
import { CalendarDays } from "lucide-react";
import { appointmentApi, appointmentTime } from "./api";
import type { Appointment } from "./api";
import { ApiError } from "../../services/api/core/http";
import { session } from "../../services/api/core/session";

export function AppointmentCard({ appointment, viewerId, onChanged }: {
  appointment: Appointment; viewerId?: number; onChanged?: () => void;
}) {
  const [updated, setUpdated] = useState<{ source: string; data: Appointment }>();
  const current = updated?.source === appointment.status ? updated.data : appointment;
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [now, setNow] = useState(() => Date.now());
  const locked = useRef(false);
  const mounted = useRef(false);
  useEffect(() => { mounted.current = true; return () => { mounted.current = false; }; }, []);
  useEffect(() => {
    if (current.status !== "PENDING") return;
    const timer = window.setInterval(() => setNow(Date.now()), 30_000);
    return () => clearInterval(timer);
  }, [current.status]);
  const pending = current.status === "PENDING" && new Date(current.scheduledAt).getTime() > now;
  const status = { PENDING: pending ? "Chờ khách xác nhận" : "Đã hết hạn", ACCEPTED: current.origin === "CUSTOMER" ? "Khách đã đặt lịch" : "Khách đã chấp nhận",
    DECLINED: "Khách đã từ chối", COMPLETED: "Đã hoàn tất", EXPIRED: "Đã hết hạn" }[current.status];
  async function respond(decision: "ACCEPTED" | "DECLINED") {
    if (locked.current) return;
    locked.current = true; setBusy(true); setError("");
    const generation = session.generation;
    try {
      const data = await appointmentApi.respond(current.id, decision);
      if (mounted.current && generation === session.generation) {
        setUpdated({ source: appointment.status, data }); onChanged?.();
      }
    } catch (failure) {
      if (mounted.current && generation === session.generation) {
        setError(failure instanceof Error ? failure.message : "Chưa cập nhật được lịch hẹn.");
        if (failure instanceof ApiError && failure.status === 409) onChanged?.();
      }
    } finally { locked.current = false; if (mounted.current && generation === session.generation) setBusy(false); }
  }
  return <div className="appointment-card" aria-label="Lịch hẹn xem bất động sản">
    <div className="appointment-card-heading"><CalendarDays size={18} aria-hidden="true" /><strong>Lịch hẹn xem bất động sản</strong></div>
    <time dateTime={current.scheduledAt}>{appointmentTime(current.scheduledAt)}</time>
    <small>Giờ Việt Nam (UTC+7)</small>
    {current.note && <p className="appointment-note">{current.note}</p>}
    <span className={`appointment-status is-${current.status.toLowerCase()}`} role="status">{status}</span>
    {pending && current.origin === "SELLER" && viewerId === current.customerId && <div className="appointment-response-actions">
      <button type="button" className="button button-primary" disabled={busy} onClick={() => void respond("ACCEPTED")}>{busy ? "Đang cập nhật…" : "Chấp nhận"}</button>
      <button type="button" className="button button-secondary" disabled={busy} onClick={() => void respond("DECLINED")}>Từ chối</button>
    </div>}
    {error && <p className="form-error" role="alert">{error}</p>}
  </div>;
}
