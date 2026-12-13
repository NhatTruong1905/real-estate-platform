import { createContext, useContext } from "react";
import type { UserProfile } from "../../types";
import type { ChatMessage, Conversation } from "./api";

export interface ChatState {
  profile?: UserProfile; conversations: Conversation[]; loading: boolean; error: string;
  connected: boolean; event?: ChatMessage; revision: number; unread: (c: Conversation) => boolean;
  refresh: () => void; received: (message: ChatMessage) => void;
  read: (key: string, id: number) => void; activate: (key: string | null) => void;
}
export const ChatContext = createContext<ChatState | null>(null);
export function useChat() { const context = useContext(ChatContext); if (!context) throw new Error("ChatProvider missing"); return context; }
