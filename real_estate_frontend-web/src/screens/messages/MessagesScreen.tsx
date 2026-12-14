import { MessageCircle } from "lucide-react";
import { useSearchParams } from "react-router-dom";
import { Link } from "../../components/ui/Navigation";
import { useChat } from "../../features/live-chat/context";
import { chatHref, conversationKey } from "../../features/live-chat/api";
import { ConversationPanel } from "../../features/live-chat/ConversationPanel";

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
