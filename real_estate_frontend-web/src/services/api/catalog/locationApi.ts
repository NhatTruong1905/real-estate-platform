import type { ApiEnvelope } from "../../../types";
import { request } from "../core/http";

export interface LocationOption {
  id: number;
  name: string;
}

async function load(path: string, signal: AbortSignal): Promise<LocationOption[]> {
  const response = await request<ApiEnvelope<LocationOption[]>>(path, { signal });
  if (!Array.isArray(response.data)) throw new Error("Không tải được danh mục địa chỉ.");
  return response.data;
}

export const locationApi = {
  districts: (signal: AbortSignal) => load("/secure/locations/districts", signal),
  wards: (districtId: string, signal: AbortSignal) =>
    load(`/secure/locations/districts/${encodeURIComponent(districtId)}/wards`, signal),
};
