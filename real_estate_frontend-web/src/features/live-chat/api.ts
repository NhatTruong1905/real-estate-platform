import { ApiError, request } from "../../services/api/core/http";
import type { ApiEnvelope } from "../../types";
import type { Appointment } from "../../entities/appointment/api";

export interface ChatMessage { id: number; propertyId: number; senderId: number; receiverId: number; senderName?: string; message: string; timestamp?: string; createdDate?: string | number; appointment?: Appointment }
export interface Conversation { propertyId: number; propertyTitle: string; partnerId: number; partnerFullname: string; lastMessage: string; lastMessageAt?: string | number; lastMessageId: number; lastSenderId: number }
export interface ChatContext { propertyId: number; propertyTitle: string; partnerId: number; partnerName: string; sellerId: number }
export const conversationKey = (propertyId: number, partnerId: number) => `${propertyId}:${partnerId}`;
export const chatHref = (seller: boolean, propertyId: number, partnerId: number) => `${seller ? "/seller/messages" : "/messages"}?propertyId=${propertyId}&partnerId=${partnerId}`;

async function data<T>(path: string, init: RequestInit = {}): Promise<T> {
  try {
    const result = await request<ApiEnvelope<T>>(`/secure/chat${path}`, { signal: AbortSignal.timeout(20_000), ...init });
    if (result.data == null) throw new Error("Không tải được cuộc trò chuyện.");
    return result.data;
  } catch (error) {
    if (error instanceof ApiError) {
      if (error.status === 0) throw new Error(init.method === "POST" ? "Chưa nhận được xác nhận gửi. Hãy tải lại lịch sử trước khi gửi lại để tránh trùng tin." : "Không thể kết nối. Vui lòng thử tải lại.");
      if (error.status === 404) throw new Error("Không tìm thấy tin đăng hoặc cuộc trò chuyện.");
    }
    throw error;
  }
}
export const liveChatApi = {
  conversations: () => data<Conversation[]>("/conversations"),
  context: (propertyId: number, partnerId: number) => data<ChatContext>(`/properties/${propertyId}/context?partnerId=${partnerId}`),
  messages: (propertyId: number, partnerId: number) => data<ChatMessage[]>(`/properties/${propertyId}/messages?partnerId=${partnerId}`),
  send: (propertyId: number, partnerId: number, message: string) => data<ChatMessage>(`/properties/${propertyId}/messages`, { method: "POST", body: JSON.stringify({ partnerId, message }) }),
};
