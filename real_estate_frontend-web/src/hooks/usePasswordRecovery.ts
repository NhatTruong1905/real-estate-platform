import { useEffect, useRef, useState } from "react";
import { passwordResetApi } from "../services/api/auth/passwordResetApi";
import { ApiError } from "../services/api/core/http";

type RecoveryState =
  | { step: "identify" }
  | { step: "verify"; identifier: string; maskedEmail: string; expiresAt: number; resendAt: number }
  | { step: "reset"; identifier: string; resetToken: string }
  | { step: "success" };

export function usePasswordRecovery() {
  const [state, setState] = useState<RecoveryState>({ step: "identify" });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [now, setNow] = useState(Date.now);
  const locked = useRef(false);
  const mounted = useRef(false);
  useEffect(() => { mounted.current = true; return () => { mounted.current = false; }; }, []);
  useEffect(() => {
    if (state.step !== "verify") return;
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [state.step]);

  async function perform(action: () => Promise<void>) {
    if (locked.current) return;
    locked.current = true; setBusy(true); setError("");
    try { await action(); }
    catch (failure) {
      if (mounted.current) {
        setError(failure instanceof Error ? failure.message : "Không thể khôi phục tài khoản. Vui lòng thử lại.");
        if (state.step === "reset" && failure instanceof ApiError && failure.status === 400 && !failure.fields.newPassword) {
          setState({ step: "identify" });
          setError("Yêu cầu đặt lại mật khẩu đã hết hạn. Vui lòng gửi mã xác thực mới.");
        }
      }
    } finally { locked.current = false; if (mounted.current) setBusy(false); }
  }

  function send(value: string) {
    const identifier = value.trim();
    if (!identifier) { setError("Vui lòng nhập tên đăng nhập, email hoặc số điện thoại."); return; }
    if (state.step === "verify" && Date.now() < state.resendAt) return;
    return perform(async () => {
      const delivery = await passwordResetApi.send(identifier);
      if (mounted.current) {
        const sentAt = Date.now(); setNow(sentAt);
        setState({ step: "verify", identifier: delivery.identifier || identifier, maskedEmail: delivery.maskedEmail,
          expiresAt: sentAt + 120_000, resendAt: sentAt + 30_000 });
      }
    });
  }

  function verify(otp: string) {
    if (state.step !== "verify") return;
    if (!/^\d{6}$/.test(otp)) { setError("Vui lòng nhập đủ 6 chữ số trong email."); return; }
    return perform(async () => {
      const resetToken = await passwordResetApi.verify(state.identifier, otp);
      if (mounted.current) setState({ step: "reset", identifier: state.identifier, resetToken });
    });
  }

  function reset(password: string, confirmation: string) {
    if (state.step !== "reset") return;
    if (password.length < 6) { setError("Mật khẩu mới phải có ít nhất 6 ký tự."); return; }
    if (password !== confirmation) { setError("Mật khẩu nhập lại chưa khớp."); return; }
    return perform(async () => {
      await passwordResetApi.reset(state.identifier, state.resetToken, password);
      if (mounted.current) setState({ step: "success" });
    });
  }

  return { state, busy, error, send, verify, reset,
    restart() { if (!locked.current) { setState({ step: "identify" }); setError(""); } },
    expiresIn: state.step === "verify" ? Math.max(0, Math.ceil((state.expiresAt - now) / 1000)) : 0,
    resendIn: state.step === "verify" ? Math.max(0, Math.ceil((state.resendAt - now) / 1000)) : 0,
  };
}
