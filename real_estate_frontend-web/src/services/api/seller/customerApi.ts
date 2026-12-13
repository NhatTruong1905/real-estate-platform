import type { ApiEnvelope } from "../../../types";
import { ApiError, request } from "../core/http";

export interface SellerCustomer {
  customerId: number;
  customerUsername: string;
  customerFullname: string;
  customerPhone?: string;
  customerEmail?: string;
  customerAvatar?: string;
  propertyId: number;
  propertyTitle: string;
  latestChannelCode?: string;
  latestChannelName?: string;
  latestMessage?: string;
  status: number;
  totalActivities: number;
  lastActivityAt?: string | number;
}

export interface CustomerPage {
  content: SellerCustomer[];
  currentPage: number;
  totalItems: number;
  totalPages: number;
}

export interface CustomerActivity {
  id: number;
  propertyId: number;
  senderId: number;
  senderFullname?: string;
  interactionTypeCode?: string;
  interactionTypeName?: string;
  message?: string;
  status: number;
  createdDate?: string | number;
  modifiedDate?: string | number;
}

export const customerApi = {
  async list(params: URLSearchParams, signal?: AbortSignal): Promise<CustomerPage> {
    const response = await request<ApiEnvelope<CustomerPage>>(`/secure/seller/customers?${params}`, { signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(20_000)]) : AbortSignal.timeout(20_000) });
    if (!response.data || !Array.isArray(response.data.content)) throw new Error("Không tải được danh sách khách hàng.");
    return response.data;
  },
  async activities(customerId: number, propertyId: number, signal?: AbortSignal) {
    const response = await request<ApiEnvelope<CustomerActivity[]>>(
      `/secure/seller/customers/${customerId}/activities?propertyId=${propertyId}`, { signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(20_000)]) : AbortSignal.timeout(20_000) },
    );
    if (!Array.isArray(response.data)) throw new Error("Không tải được lịch sử tương tác.");
    return response.data;
  },
  complete(customerId: number, propertyId: number) {
    return request<ApiEnvelope<never>>("/secure/seller/customers/completed", {
      signal: AbortSignal.timeout(20_000), method: "POST", body: JSON.stringify([{ propertyId, senderId: customerId }]),
    }).catch((error: unknown) => {
      if (error instanceof ApiError && error.status === 0) throw new Error("Chưa nhận được xác nhận cập nhật. Hãy tải lại lịch sử trước khi thử lại.");
      throw error;
    });
  },
};
