import { request } from "../core/http";

export interface OtpDelivery {
  status: string;
  identifier: string;
  maskedEmail: string;
  hasEmail: boolean;
  message: string;
}

export const passwordResetApi = {
  async send(identifier: string) {
    const response = await request<OtpDelivery>("/auth/forgot-password", {
      signal: AbortSignal.timeout(20_000), method: "POST", body: JSON.stringify({ identifier }),
    });
    if (response.status !== "OTP_SENT") throw new Error("Chưa gửi được mã xác thực. Vui lòng thử lại.");
    return response;
  },
  async verify(identifier: string, otp: string) {
    const response = await request<{ resetToken?: string }>("/auth/verify-otp", {
      signal: AbortSignal.timeout(20_000), method: "POST", body: JSON.stringify({ identifier, otp }),
    });
    if (!response.resetToken) throw new Error("Không thể xác thực yêu cầu. Vui lòng gửi lại mã.");
    return response.resetToken;
  },
  reset(identifier: string, resetToken: string, newPassword: string) {
    return request<{ message: string }>("/auth/reset-password", {
      signal: AbortSignal.timeout(20_000), method: "POST", body: JSON.stringify({ identifier, resetToken, newPassword }),
    });
  },
};
