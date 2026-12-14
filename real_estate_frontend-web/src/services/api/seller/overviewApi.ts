import type { ApiEnvelope, Property } from "../../../types";
import type { SellerCustomer } from "./customerApi";
import { request } from "../core/http";

export interface SellerOverviewData {
  totalProperties: number;
  publishedProperties: number;
  pendingProperties: number;
  rejectedProperties: number;
  deletedProperties: number;
  totalCustomers: number;
  waitingCustomers: number;
  recentProperties: Property[];
  recentCustomers: Pick<SellerCustomer, "customerId" | "customerUsername" | "customerFullname" |
    "propertyId" | "propertyTitle" | "latestChannelName" | "status" | "lastActivityAt">[];
}

export const overviewApi = {
  async get(signal: AbortSignal): Promise<SellerOverviewData> {
    const response = await request<ApiEnvelope<SellerOverviewData>>("/secure/seller/overview", {
      signal: AbortSignal.any([signal, AbortSignal.timeout(20_000)]),
    });
    if (!response.data || !Array.isArray(response.data.recentProperties) || !Array.isArray(response.data.recentCustomers))
      throw new Error("Không tải được tổng quan.");
    return response.data;
  },
};
