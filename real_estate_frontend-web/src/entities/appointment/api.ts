import type { ApiEnvelope } from "../../types";
import { ApiError, request } from "../../services/api/core/http";

export interface Appointment {
  id: number; propertyId: number; sellerId: number; customerId: number; messageId: number;
  scheduledAt: string; timeZone: string; origin: "SELLER" | "CUSTOMER";
  status: "PENDING" | "ACCEPTED" | "DECLINED" | "COMPLETED" | "EXPIRED"; note?: string;
}
export interface AppointmentInput { date: string; time: string; note: string; customerId?: number }

async function data<T>(path: string, init: RequestInit = {}): Promise<T> {
  try {
    const response = await request<ApiEnvelope<T>>(`/secure${path}`, { signal: AbortSignal.timeout(20_000), ...init });
    if (response.data == null) throw new Error("Chưa tải được lịch hẹn.");
    return response.data;
  } catch (error) {
    if (error instanceof ApiError) {
      if (error.status === 0 && init.method === "POST")
        throw new Error("Chưa nhận được xác nhận. Hãy kiểm tra lịch hẹn trong tin nhắn trước khi thử lại.");
      if (error.status === 409) throw new ApiError(409, error.fields.message || "Lịch hẹn đã thay đổi. Vui lòng tải lại.", error.fields);
    }
    throw error;
  }
}
export const appointmentApi = {
  create: (propertyId: number, input: AppointmentInput) => data<Appointment>(`/properties/${propertyId}/appointments`, { method: "POST", body: JSON.stringify(input) }),
  list: (propertyId: number, customerId: number | undefined, signal?: AbortSignal) => data<Appointment[]>(`/properties/${propertyId}/appointments${customerId ? `?customerId=${customerId}` : ""}`, { signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(20_000)]) : AbortSignal.timeout(20_000) }),
  respond: (id: number, decision: "ACCEPTED" | "DECLINED") => data<Appointment>(`/appointments/${id}/response`, { method: "POST", body: JSON.stringify({ decision }) }),
};
export const appointmentTime = (date: string) => new Intl.DateTimeFormat("vi-VN", {
  timeZone: "Asia/Ho_Chi_Minh", dateStyle: "full", timeStyle: "short",
}).format(new Date(date));
