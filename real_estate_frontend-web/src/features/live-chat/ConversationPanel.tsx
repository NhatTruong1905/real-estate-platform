import { useEffect, useId, useRef, useState } from "react";
import { RefreshCw, Send, X } from "lucide-react";
import { Link } from "../../components/ui/Navigation";
import { useChat } from "./context";
import { useConversation } from "./useConversation";
import { formatDate } from "../../utils/format";
import { AppointmentCard } from "../../entities/appointment/AppointmentCard";
import { AppointmentForm } from "../../entities/appointment/AppointmentForm";

interface Props {
  propertyId: number;
  partnerId: number;
  seller?: boolean;
  active?: boolean;
  partnerName?: string;
  propertyTitle?: string;
  onClose?: () => void;
}

export function ConversationPanel({ propertyId, partnerId, seller = false, active = true, partnerName, propertyTitle, onClose }: Props) {
  const chat = useChat();
  const thread = useConversation(propertyId, partnerId, active);
  const draftId = useId();
  const [draft, setDraft] = useState("");
  const history = useRef<HTMLDivElement>(null);
  const followLatest = useRef(true);
  const textarea = useRef<HTMLTextAreaElement>(null);
  const alive = useRef(false);
  useEffect(() => { alive.current = true; return () => { alive.current = false; }; }, []);
  useEffect(() => {
    if (history.current && followLatest.current) history.current.scrollTop = history.current.scrollHeight;
  }, [thread.messages?.length, active]);
  useEffect(() => {
    if (active && onClose && !thread.loading && !thread.error) textarea.current?.focus({ preventScroll: true });
  }, [active, onClose, thread.loading, thread.error]);
  return <section className="conversation-panel" aria-label="Khung chat">
    <header><div>{!onClose && <Link className="conversation-back" to={seller ? "/seller/messages" : "/messages"}>Tất cả cuộc trò chuyện</Link>}<h2>{thread.context?.partnerName || partnerName || "Cuộc trò chuyện"}</h2>
      {onClose ? <p className="property-chat-title">{thread.context?.propertyTitle || propertyTitle}</p> : thread.context && <Link to={seller ? `/seller/properties/${propertyId}` : `/properties/${propertyId}`}>{thread.context.propertyTitle}</Link>}
      <p role="status" className={chat.connected ? "chat-connection-live" : "chat-connection-note"}>{chat.connected ? "Đã kết nối trực tiếp" : "Đang kết nối lại — bạn vẫn có thể gửi tin và tải lại lịch sử"}</p></div>
      <div className="conversation-header-actions"><button type="button" className="icon-button" onClick={thread.retry} aria-label="Tải lại lịch sử tin nhắn"><RefreshCw size={19} /></button>
        {onClose && <button type="button" className="icon-button" onClick={onClose} aria-label="Đóng khung chat"><X size={20} /></button>}
      </div>
    </header>
    {seller && thread.context?.sellerId === chat.profile?.id && !thread.loading && !thread.error &&
      <div className="conversation-appointment-tools"><AppointmentForm propertyId={propertyId} customerId={partnerId}
        onBooked={() => { thread.retry(); chat.refresh(); }} /></div>}
    <div ref={history} className="conversation-history" onScroll={() => {
      const element = history.current;
      if (element) followLatest.current = element.scrollHeight - element.scrollTop - element.clientHeight < 80;
    }} aria-label="Lịch sử tin nhắn" role="log" aria-live="polite" aria-relevant="additions">
      {thread.loading ? <p role="status">Đang tải lịch sử…</p> : thread.error ? <div role="alert"><p>{thread.error}</p><button className="button button-secondary" onClick={thread.retry}>Tải lại</button></div>
        : thread.messages?.length ? thread.messages.map(message => <article key={message.id} className={`chat-bubble${message.senderId === chat.profile?.id ? " mine" : ""}${message.appointment ? " has-appointment" : ""}`}>
          {message.appointment ? <AppointmentCard appointment={message.appointment} viewerId={chat.profile?.id}
            onChanged={() => { thread.retry(); chat.refresh(); }} /> : <p>{message.message}</p>}<time>{formatDate(message.timestamp || message.createdDate)}</time>
        </article>) : <p className="chat-start-note">Chưa có tin nhắn. Gửi câu hỏi về bất động sản này để bắt đầu trao đổi.</p>}
    </div>
    <form className="conversation-composer" onSubmit={async event => {
      event.preventDefault(); followLatest.current = true; const sent = await thread.send(draft);
      if (sent && alive.current) { setDraft(""); textarea.current?.focus(); }
    }}>
      {thread.sendError && <p role="alert" className="form-error">{thread.sendError}</p>}
      <label htmlFor={draftId}>Tin nhắn</label><div><textarea ref={textarea} id={draftId} rows={2} maxLength={4000} value={draft} onChange={event => setDraft(event.target.value)} disabled={!active || thread.sending || thread.loading || Boolean(thread.error)} placeholder="Nhập nội dung trao đổi…" required />
        <button className="button button-primary" aria-label={thread.sending ? "Đang gửi tin nhắn" : "Gửi tin nhắn"} disabled={!active || thread.sending || thread.loading || Boolean(thread.error) || !draft.trim()} type="submit"><Send size={18} aria-hidden="true" /><span>{thread.sending ? "Đang gửi…" : "Gửi"}</span></button></div>
    </form>
  </section>;
}
