import { useCallback, useEffect, useRef, useState, useSyncExternalStore } from "react";
import type { ReactNode } from "react";
import { Client } from "@stomp/stompjs";
import { accountApi } from "../../services/api/account/accountApi";
import { session } from "../../services/api/core/session";
import type { UserProfile } from "../../types";
import { conversationKey, liveChatApi } from "./api";
import type { ChatMessage, Conversation } from "./api";
import { ChatContext } from "./context";

const subscribe = (sync: () => void) => { addEventListener("session-change", sync); return () => removeEventListener("session-change", sync); };
function readStorageKey(token: string) {
  try { const claims = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))); return `chat-read:${claims.id}`; }
  catch { return "chat-read:guest"; }
}
export function ChatProvider({ children }: { children: ReactNode }) {
  const token = useSyncExternalStore(subscribe, () => session.token || "");
  return <ChatSession key={token} token={token}>{children}</ChatSession>;
}
function ChatSession({ token, children }: { token: string; children: ReactNode }) {
  const [profile, setProfile] = useState<UserProfile>();
  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [loading, setLoading] = useState(Boolean(token));
  const [error, setError] = useState("");
  const [connected, setConnected] = useState(false);
  const [event, setEvent] = useState<ChatMessage>();
  const [revision, setRevision] = useState(0);
  const [reads, setReads] = useState<Record<string, number>>(() => {
    try { const value: unknown = JSON.parse(localStorage.getItem(readStorageKey(token)) || "{}");
      return value && typeof value === "object" && !Array.isArray(value) ? Object.fromEntries(Object.entries(value).filter(([, id]) => typeof id === "number" && Number.isSafeInteger(id))) : {};
    } catch { return {}; }
  });
  const active = useRef<string | null>(null);
  const currentUser = useRef<UserProfile | undefined>(undefined);
  const generation = useRef(0);
  const seen = useRef(new Set<number>());
  const [refreshVersion, setRefreshVersion] = useState(0);
  const refresh = useCallback(() => setRefreshVersion(v => v + 1), []);
  const activate = useCallback((key: string | null) => { active.current = key; }, []);
  const read = useCallback((key: string, id: number) => {
    setReads(old => id > (old[key] || 0) ? { ...old, [key]: id } : old);
  }, []);
  const received = useCallback((message: ChatMessage) => {
    if (!Number.isSafeInteger(message.id) || seen.current.has(message.id)) return;
    seen.current.add(message.id);
    if (seen.current.size > 2000) seen.current.delete(seen.current.values().next().value!);
    const me = currentUser.current;
    if (me && (message.senderId === me.id || message.receiverId === me.id)) {
      const key = conversationKey(message.propertyId, message.senderId === me.id ? message.receiverId : message.senderId);
      if (active.current === key && document.visibilityState === "visible" && document.hasFocus()) read(key, message.id);
    }
    setEvent(message); setRevision(v => v + 1); refresh();
  }, [read, refresh]);
  useEffect(() => {
    if (!token) return;
    let alive = true;
    const requestId = ++generation.current;
    Promise.all([accountApi.getProfile(AbortSignal.timeout(20_000)), liveChatApi.conversations()]).then(([user, items]) => {
      if (alive && requestId === generation.current) { currentUser.current = user; setProfile(user); setConversations(items); setError(""); setLoading(false); setRevision(v => v + 1); }
    }).catch((failure: unknown) => { if (alive && requestId === generation.current) { setError(failure instanceof Error ? failure.message : "Không tải được tin nhắn."); setLoading(false); } });
    return () => { alive = false; };
  }, [token, refreshVersion]);
  useEffect(() => {
    if (!token) return;
    let alive = true;
    const apiBase = (import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api").replace(/\/api\/?$/, "");
    const brokerURL = import.meta.env.VITE_WS_URL || `${apiBase.replace(/^http/, "ws")}/ws`;
    const client = new Client({ brokerURL, connectHeaders: { Authorization: `Bearer ${token}` }, reconnectDelay: 4000, connectionTimeout: 10000,
      heartbeatIncoming: 10000, heartbeatOutgoing: 10000,
      onConnect: () => {
        if (!alive) return;
        client.subscribe("/user/queue/live-chat", frame => { try { if (alive) received(JSON.parse(frame.body)); } catch { /* Ignore invalid frames. */ } });
        setConnected(true); refresh();
      },
      onWebSocketClose: () => { if (alive) setConnected(false); },
      onStompError: () => { if (alive) setConnected(false); },
    });
    client.activate();
    const sync = () => { if (document.visibilityState === "visible") refresh(); };
    addEventListener("focus", sync); document.addEventListener("visibilitychange", sync);
    // Recover persisted messages after a missed socket event or server restart.
    const timer = window.setInterval(sync, 30000);
    return () => { alive = false; clearInterval(timer); removeEventListener("focus", sync); document.removeEventListener("visibilitychange", sync); void client.deactivate(); };
  }, [token, received, refresh]);
  useEffect(() => {
    if (!token) return;
    try { localStorage.setItem(readStorageKey(token), JSON.stringify(reads)); } catch { /* Chat remains usable without storage. */ }
  }, [token, reads]);
  return <ChatContext.Provider value={{ profile, conversations, loading, error, connected, event, revision, refresh, received, read,
    activate,
    unread: c => Boolean(profile && c.lastSenderId !== profile.id && c.lastMessageId > (reads[conversationKey(c.propertyId, c.partnerId)] || 0)),
  }}>{children}</ChatContext.Provider>;
}
