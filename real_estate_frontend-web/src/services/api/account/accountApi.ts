import type { ApiEnvelope, UserProfile } from "../../../types";
import { ApiError, request } from "../core/http";
import { session } from "../core/session";

export type ProfileChanges = Partial<Record<"fullname" | "email" | "phone", string>>;

async function persistProfile(data: FormData, profile: UserProfile): Promise<UserProfile> {
  const token = session.token;
  const generation = session.generation;
  const checkSession = () => {
    if (!token || session.token !== token || session.generation !== generation)
      throw new Error("Phiên đăng nhập đã thay đổi. Vui lòng tải lại hồ sơ.");
  };
  checkSession();
  try {
    await request<ApiEnvelope<unknown>>("/secure/update/profile", {
      method: "POST", body: data, signal: AbortSignal.timeout(20_000),
    });
  } catch (error) {
    if (error instanceof ApiError && error.status === 0)
      throw new Error("Chưa xác nhận được cập nhật. Vui lòng tải lại hồ sơ trước khi thử lại.");
    throw error;
  }
  checkSession();
  window.dispatchEvent(new Event("profile-change"));
  let response: ApiEnvelope<UserProfile>;
  try {
    response = await request<ApiEnvelope<UserProfile>>("/secure/profile", { signal: AbortSignal.timeout(20_000) });
  } catch {
    checkSession();
    throw new Error("Thông tin đã được lưu nhưng chưa tải lại được hồ sơ. Vui lòng tải lại trang.");
  }
  checkSession();
  if (!response.data || response.data.id !== profile.id)
    throw new Error("Chưa xác nhận được thông tin mới. Vui lòng tải lại hồ sơ trước khi thử lại.");
  return response.data;
}

export const accountApi = {
  async updateProfile(changes: ProfileChanges, profile: UserProfile): Promise<UserProfile> {
    const data = new FormData();
    for (const field of ["fullname", "email", "phone"] as const) {
      if (changes[field] !== undefined) data.append(field, changes[field]);
    }
    const updated = await persistProfile(data, profile);
    if (Object.entries(changes).some(([key, value]) => (updated[key as keyof ProfileChanges] || "") !== value))
      throw new Error("Thông tin đã thay đổi. Vui lòng tải lại hồ sơ để kiểm tra trước khi lưu tiếp.");
    return updated;
  },
  async updateAvatar(file: File, profile: UserProfile): Promise<UserProfile> {
    const data = new FormData();
    data.append("file", file);
    const updated = await persistProfile(data, profile);
    if (!updated.avatar || updated.avatar === profile.avatar)
      throw new Error("Chưa xác nhận được ảnh đại diện mới. Vui lòng tải lại hồ sơ trước khi thử lại.");
    return updated;
  },
  async getProfile(signal?: AbortSignal): Promise<UserProfile> {
    const response = await request<ApiEnvelope<UserProfile>>("/secure/profile", { signal });
    if (!response.data) throw new Error("Không tải được hồ sơ.");
    return response.data;
  },
};
