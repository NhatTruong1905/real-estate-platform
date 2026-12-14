import { useEffect, useId, useRef, useState } from "react";
import { CalendarPlus } from "lucide-react";
import { LoadingButton } from "../../components/ui/LoadingButton";
import { appointmentApi, appointmentTime } from "./api";
import type { Appointment } from "./api";
import { session } from "../../services/api/core/session";

const vietnamToday = () => new Date(Date.now() + 7 * 3600_000).toISOString().slice(0, 10);

export function AppointmentForm({ propertyId, customerId, onBooked }: {
  propertyId: number; customerId?: number; onBooked?: (appointment: Appointment) => void;
}) {
  const [open, setOpen] = useState(false);
  const [date, setDate] = useState("");
  const [time, setTime] = useState("");
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [today, setToday] = useState(vietnamToday);
  const id = useId();
  const locked = useRef(false);
  const mounted = useRef(false);
  useEffect(() => { mounted.current = true; return () => { mounted.current = false; }; }, []);
  return <div className="appointment-booking">
    <button type="button" className="button button-secondary full" aria-expanded={open} aria-controls={`${id}-form`} disabled={busy}
      onClick={() => { setToday(vietnamToday()); setOpen(value => !value); setError(""); setSuccess(""); }}>
      <CalendarPlus size={18} aria-hidden="true" />{open ? "Đóng phần đặt lịch" : customerId ? "Đặt lịch hẹn cho khách" : "Đặt lịch hẹn xem"}
    </button>
    {open && <form id={`${id}-form`} className="appointment-form" onSubmit={async event => {
      event.preventDefault();
      if (locked.current) return;
      const selected = new Date(`${date}T${time}:00+07:00`).getTime();
      if (!Number.isFinite(selected) || selected <= Date.now()) { setError("Vui lòng chọn ngày và giờ hẹn trong tương lai."); return; }
      locked.current = true; setBusy(true); setError(""); setSuccess("");
      const generation = session.generation;
      try {
        const result = await appointmentApi.create(propertyId, { date, time, note: note.trim(), customerId });
        if (mounted.current && generation === session.generation) {
          setSuccess(`${customerId ? "Đã gửi lịch hẹn, chờ khách xác nhận" : "Đã đặt lịch hẹn"}: ${appointmentTime(result.scheduledAt)}.`);
          setOpen(false); setDate(""); setTime(""); setNote(""); onBooked?.(result);
        }
      } catch (failure) {
        if (mounted.current && generation === session.generation) setError(failure instanceof Error ? failure.message : "Không đặt được lịch hẹn.");
      } finally { locked.current = false; if (mounted.current && generation === session.generation) setBusy(false); }
    }}>
      <fieldset disabled={busy}>
        <legend>{customerId ? "Đề xuất ngày giờ cho khách" : "Chọn ngày giờ xem bất động sản"}</legend>
        <div className="appointment-date-fields">
          <label htmlFor={`${id}-date`}>Ngày hẹn<input id={`${id}-date`} type="date" required min={today} value={date} onChange={event => setDate(event.target.value)} /></label>
          <label htmlFor={`${id}-time`}>Giờ hẹn<input id={`${id}-time`} type="time" required value={time} onChange={event => setTime(event.target.value)} /></label>
        </div>
        <small>Giờ Việt Nam (UTC+7)</small>
        <label htmlFor={`${id}-note`}>Ghi chú (không bắt buộc)<textarea id={`${id}-note`} rows={2} maxLength={1000} value={note} onChange={event => setNote(event.target.value)} /></label>
      </fieldset>
      {error && <p className="form-error" role="alert">{error}</p>}
      <div className="appointment-form-actions"><LoadingButton type="submit" className="button button-primary" loading={busy} loadingLabel="Đang đặt lịch…">Đặt lịch</LoadingButton>
        <button type="button" className="button button-secondary" disabled={busy} onClick={() => { setOpen(false); setError(""); }}>Hủy</button></div>
    </form>}
    {success && <p className="appointment-success" role="status">{success}</p>}
  </div>;
}
