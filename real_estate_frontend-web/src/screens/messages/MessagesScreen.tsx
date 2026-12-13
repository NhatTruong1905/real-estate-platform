import { useEffect, useRef, useState } from "react";
import { MessageCircle, RefreshCw, Send } from "lucide-react";
import { useSearchParams } from "react-router-dom";
import { Link } from "../../components/ui/Navigation";
import { useChat } from "../../features/live-chat/context";
import { chatHref, conversationKey } from "../../features/live-chat/api";
import { useConversation } from "../../features/live-chat/useConversation";
import { formatDate } from "../../utils/format";

export function MessagesPage({ seller = false }: { seller?: boolean }) {
  const chat = useChat();
  const [params] = useSearchParams();
  const propertyId = Number(params.get("propertyId"));
  const partnerId = Number(params.get("partnerId"));
  const selected = Number.isSafeInteger(propertyId) && propertyId > 0 && Number.isSafeInteger(partnerId) && partnerId > 0;
  return <div className={`messages-page${seller ? "" : " container page-space"}`}>
    <div className="seller-header"><div><h1>Tin nhắn</h1><p>Trao đổi trực tiếp theo từng bất động sản.</p></div></div>
    <div className={`messages-workspace${selected ? " has-conversation" : ""}`}>
      <aside className="conversation-list" aria-label="Cuộc trò chuyện"><h2>Cuộc trò chuyện</h2>
        {chat.error && <div role="alert"><p>{chat.error}</p><button className="text-link" onClick={chat.refresh}>Tải lại</button></div>}
        {chat.loading ? <p role="status">Đang tải…</p> : chat.conversations.length ? <ul>{chat.conversations.map(c => <li key={conversationKey(c.propertyId, c.partnerId)}>
          <Link aria-current={selected && c.propertyId === propertyId && c.partnerId === partnerId ? "page" : undefined} to={chatHref(seller, c.propertyId, c.partnerId)}>
            <strong>{c.partnerFullname}{chat.unread(c) && <span className="conversation-unread">Chưa đọc</span>}</strong><span>{c.propertyTitle}</span><small>{c.lastMessage}</small>
          </Link></li>)}</ul> : !chat.error && <p>Chưa có cuộc trò chuyện. Mở tin nhắn từ một tin bất động sản để bắt đầu.</p>}
      </aside>
      {selected ? <ConversationPanel key={conversationKey(propertyId, partnerId)} propertyId={propertyId} partnerId={partnerId} seller={seller} /> : <section className="conversation-empty"><MessageCircle size={40} aria-hidden="true" /><h2>Chọn cuộc trò chuyện</h2><p>Mỗi khách hàng và tin đăng có lịch sử trao đổi riêng.</p></section>}
    </div>
  </div>;
}

function ConversationPanel({ propertyId, partnerId, seller }: { propertyId: number; partnerId: number; seller: boolean }) {
  const chat = useChat();
  const thread = useConversation(propertyId, partnerId);
  const [draft, setDraft] = useState("");
  const history = useRef<HTMLDivElement>(null);
  const followLatest = useRef(true);
  const textarea = useRef<HTMLTextAreaElement>(null);
  const alive = useRef(false);
  useEffect(() => { alive.current = true; return () => { alive.current = false; }; }, []);
  useEffect(() => {
    if (history.current && followLatest.current) history.current.scrollTop = history.current.scrollHeight;
  }, [thread.messages?.length]);
  return <section className="conversation-panel" aria-label="Khung chat">
    <header><div><Link className="conversation-back" to={seller ? "/seller/messages" : "/messages"}>Tất cả cuộc trò chuyện</Link><h2>{thread.context?.partnerName || "Cuộc trò chuyện"}</h2>{thread.context && <Link to={seller ? `/seller/properties/${propertyId}` : `/properties/${propertyId}`}>{thread.context.propertyTitle}</Link>}
      <p role="status" className={chat.connected ? "chat-connection-live" : "chat-connection-note"}>{chat.connected ? "Đã kết nối trực tiếp" : "Đang kết nối lại — bạn vẫn có thể gửi tin và tải lại lịch sử"}</p></div>
      <button className="icon-button" onClick={thread.retry} aria-label="Tải lại lịch sử tin nhắn"><RefreshCw size={19} /></button>
    </header>
    <div ref={history} className="conversation-history" onScroll={() => {
      const element = history.current;
      if (element) followLatest.current = element.scrollHeight - element.scrollTop - element.clientHeight < 80;
    }} aria-label="Lịch sử tin nhắn" role="log" aria-live="polite" aria-relevant="additions">
      {thread.loading ? <p role="status">Đang tải lịch sử…</p> : thread.error ? <div role="alert"><p>{thread.error}</p><button className="button button-secondary" onClick={thread.retry}>Tải lại</button></div>
        : thread.messages?.length ? thread.messages.map(message => <article key={message.id} className={`chat-bubble${message.senderId === chat.profile?.id ? " mine" : ""}`}>
          <p>{message.message}</p><time>{formatDate(message.timestamp || message.createdDate)}</time>
        </article>) : <p className="chat-start-note">Chưa có tin nhắn. Gửi câu hỏi về bất động sản này để bắt đầu trao đổi.</p>}
    </div>
    <form className="conversation-composer" onSubmit={async event => {
      event.preventDefault(); followLatest.current = true; const sent = await thread.send(draft);
      if (sent && alive.current) { setDraft(""); textarea.current?.focus(); }
    }}>
      {thread.sendError && <p role="alert" className="form-error">{thread.sendError}</p>}
      <label htmlFor="chat-draft">Tin nhắn</label><div><textarea ref={textarea} id="chat-draft" rows={2} maxLength={4000} value={draft} onChange={event => setDraft(event.target.value)} disabled={thread.sending || thread.loading || Boolean(thread.error)} placeholder="Nhập nội dung trao đổi…" required />
        <button className="button button-primary" aria-label={thread.sending ? "Đang gửi tin nhắn" : "Gửi tin nhắn"} disabled={thread.sending || thread.loading || Boolean(thread.error) || !draft.trim()} type="submit"><Send size={18} aria-hidden="true" /><span>{thread.sending ? "Đang gửi…" : "Gửi"}</span></button></div>
    </form>
  </section>;
}
