import { useEffect, useRef, useState } from "react";
import { conversationKey, liveChatApi } from "./api";
import type { ChatContext, ChatMessage } from "./api";
import { useChat } from "./context";

export function useConversation(propertyId: number, partnerId: number, active = true) {
  const { activate, read, received, revision } = useChat();
  const key = conversationKey(propertyId, partnerId);
  const [result, setResult] = useState<{ key: string; context?: ChatContext; messages?: ChatMessage[]; error?: string }>();
  const [version, setVersion] = useState(0);
  const [sending, setSending] = useState(false);
  const [sendError, setSendError] = useState("");
  const locked = useRef(false);
  const mounted = useRef(false);
  useEffect(() => { mounted.current = true; return () => { mounted.current = false; }; }, []);
  useEffect(() => {
    if (!active) return;
    let alive = true;
    Promise.all([liveChatApi.context(propertyId, partnerId), liveChatApi.messages(propertyId, partnerId)])
      .then(([context, messages]) => { if (alive) setResult({ key, context, messages }); })
      .catch((error: unknown) => { if (alive) setResult({ key, error: error instanceof Error ? error.message : "Không tải được lịch sử chat." }); });
    return () => { alive = false; };
  }, [propertyId, partnerId, key, version, revision, active]);
  useEffect(() => { if (!active) return; activate(key); return () => activate(null); }, [key, activate, active]);
  const messages = result?.key === key ? result.messages : undefined;
  useEffect(() => {
    if (!active) return;
    const mark = () => {
      if (document.visibilityState === "visible" && document.hasFocus() && messages?.length) read(key, Math.max(...messages.map(m => m.id)));
    };
    mark(); addEventListener("focus", mark); document.addEventListener("visibilitychange", mark);
    return () => { removeEventListener("focus", mark); document.removeEventListener("visibilitychange", mark); };
  }, [messages, key, read, active]);
  async function send(text: string) {
    if (!active || locked.current || !text.trim() || text.trim().length > 4000) return false;
    locked.current = true; setSending(true); setSendError("");
    try {
      const message = await liveChatApi.send(propertyId, partnerId, text.trim());
      if (mounted.current) { received(message); setVersion(v => v + 1); }
      return true;
    } catch (error) {
      if (mounted.current) setSendError(error instanceof Error ? error.message : "Chưa gửi được tin nhắn.");
      return false;
    } finally { locked.current = false; if (mounted.current) setSending(false); }
  }
  return { context: result?.key === key ? result.context : undefined, messages, error: result?.key === key ? result.error : undefined,
    loading: result?.key !== key, sending, sendError, send, retry: () => { setSendError(""); setVersion(v => v + 1); } };
}
