import { useEffect, useRef, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { Check, ChevronLeft, ChevronRight, LoaderCircle, Mail, Phone, Search, Users, X } from "lucide-react";
import { Link } from "../../components/ui/Navigation";
import { LoadingButton } from "../../components/ui/LoadingButton";
import { State } from "../../components/ui/State";
import { useCustomerActivities, useSellerCustomers } from "../../hooks/useSellerCustomers";
import { sellerApi } from "../../services/api/seller/sellerApi";
import type { SellerCustomer } from "../../services/api/seller/customerApi";
import type { Property } from "../../types";
import { formatDate } from "../../utils/format";
import { chatHref } from "../../features/live-chat/api";
import { useChat } from "../../features/live-chat/context";
import { useAppointments } from "../../entities/appointment/useAppointments";
import { AppointmentCard } from "../../entities/appointment/AppointmentCard";

export function SellerCustomers() {
  const chat = useChat();
  const [params, setParams] = useSearchParams();
  const pageValue = Number(params.get("page") || 1);
  const page = Number.isSafeInteger(pageValue) && pageValue > 0 ? pageValue : 1;
  const status = ["0", "1"].includes(params.get("status") || "") ? params.get("status")! : "";
  const propertyValue = Number(params.get("propertyId"));
  const propertyId = Number.isSafeInteger(propertyValue) && propertyValue > 0 ? String(propertyValue) : "";
  const keyword = params.get("keyword")?.trim() || "";
  const query = new URLSearchParams({ page: String(page), limit: "10" });
  if (status) query.set("status", status);
  if (propertyId) query.set("propertyId", propertyId);
  if (keyword) query.set("keyword", keyword);
  const customers = useSellerCustomers(query.toString(), chat.revision);
  const [properties, setProperties] = useState<Property[]>([]);
  const [propertyError, setPropertyError] = useState("");
  const [selected, setSelected] = useState<SellerCustomer | null>(null);
  useEffect(() => {
    let active = true;
    sellerApi.listMyProperties(AbortSignal.timeout(20_000)).then((items) => { if (active) setProperties(items); })
      .catch(() => { if (active) setPropertyError("Chưa tải được bộ lọc tin đăng. Bạn vẫn có thể tìm khách theo từ khóa và trạng thái."); });
    return () => { active = false; };
  }, []);
  useEffect(() => {
    if (customers.data && page > Math.max(1, customers.data.totalPages)) {
      setParams((current) => { const next = new URLSearchParams(current); next.set("page", String(Math.max(1, customers.data!.totalPages))); return next; }, { replace: true });
    }
  }, [customers.data, page, setParams]);

  function goToPage(nextPage: number) {
    setSelected(null); const next = new URLSearchParams(params); next.set("page", String(nextPage)); setParams(next);
  }

  return <div className="customer-page">
    <div className="seller-header"><div><h1>Khách hàng</h1><p>Theo dõi người quan tâm và các yêu cầu trên tin đăng của bạn.</p></div></div>
    <form key={`${keyword}:${status}:${propertyId}`} className="customer-filters" onSubmit={(event) => {
      event.preventDefault(); const form = new FormData(event.currentTarget); const next = new URLSearchParams();
      for (const field of ["keyword", "status", "propertyId"]) { const value = String(form.get(field) || "").trim(); if (value) next.set(field, value); }
      setSelected(null); setParams(next);
    }}>
      <label>Tìm khách hàng<input name="keyword" type="search" maxLength={200} defaultValue={keyword} placeholder="Tên, email, số điện thoại hoặc tin đăng" /></label>
      <label>Trạng thái<select name="status" defaultValue={status}><option value="">Tất cả</option><option value="1">Cần theo dõi</option><option value="0">Đã hoàn tất</option></select></label>
      <label>Tin đăng<select name="propertyId" defaultValue={propertyId} disabled={Boolean(propertyError)}><option value="">Tất cả tin đăng</option>{properties.map((property) => <option key={property.id} value={property.id}>{property.title}</option>)}
        {propertyId && !properties.some((property) => String(property.id) === propertyId) && <option value={propertyId}>Tin #{propertyId}</option>}
      </select></label>
      <button type="submit" className="button button-primary"><Search size={18} aria-hidden="true" /> Tìm kiếm</button>
    </form>
    {propertyError && <p className="customer-note" role="status">{propertyError}</p>}
    <div className="customer-result-summary" role="status">{customers.data ? `${customers.data.totalItems} lượt khách quan tâm theo từng tin đăng` : customers.loading ? "Đang tải khách hàng…" : "Không tải được danh sách"}</div>
    <div className={`customer-workspace${selected ? " has-selection" : ""}`}>
      <section aria-label="Danh sách khách hàng" aria-busy={customers.loading}>
        {customers.loading ? <p className="seller-list-loading"><LoaderCircle className="spin" aria-hidden="true" /> Đang tải danh sách…</p>
          : customers.error ? <div role="alert"><p>{customers.error}</p><button className="button button-secondary" onClick={customers.refresh}>Tải lại</button></div>
          : customers.data?.content.length ? <div className="customer-list">{customers.data.content.map((customer) => {
            const isSelected = selected?.customerId === customer.customerId && selected?.propertyId === customer.propertyId;
            return <article className={`customer-row${isSelected ? " selected" : ""}`} key={`${customer.customerId}:${customer.propertyId}`}>
              <div className="customer-row-heading"><button type="button" className="customer-name" aria-expanded={isSelected} aria-controls={isSelected ? "customer-detail" : undefined}
                onClick={() => setSelected(isSelected ? null : customer)}>{customer.customerFullname || customer.customerUsername}</button>
                <span className={`status-pill${customer.status === 0 ? " completed" : ""}`}>{customer.status === 0 ? "Đã hoàn tất" : customer.status === 1 ? "Cần theo dõi" : "Chưa rõ"}</span></div>
              <Link className="customer-property" to={`/seller/properties/${customer.propertyId}`}>{customer.propertyTitle}</Link>
              <p className="customer-preview">{customer.latestMessage || customer.latestChannelName || "Đã quan tâm đến tin đăng"}</p>
              <Link className="text-link" to={chatHref(true, customer.propertyId, customer.customerId)}>Chat với khách hàng</Link>
              <div className="customer-row-footer"><span>{customer.latestChannelName || "Tương tác"} · {customer.totalActivities} hoạt động</span><time>{formatDate(customer.lastActivityAt)}</time></div>
            </article>;
          })}</div> : <State icon={<Users />} title="Chưa có khách hàng phù hợp" text="Khách quan tâm đến tin của bạn sẽ xuất hiện ở đây. Bạn có thể thay đổi bộ lọc để xem thêm." />}
      </section>
      {selected && <CustomerDetail key={`${selected.customerId}:${selected.propertyId}`} customer={selected} onClose={() => setSelected(null)} onCompleted={customers.refresh} />}
    </div>
    {customers.data && customers.data.totalPages > 1 && <nav className="customer-pagination" aria-label="Phân trang khách hàng">
      <button className="button button-secondary" disabled={page <= 1} onClick={() => goToPage(page - 1)}><ChevronLeft size={18} aria-hidden="true" /> Trước</button>
      <span>Trang {page} / {customers.data.totalPages}</span>
      <button className="button button-secondary" disabled={page >= customers.data.totalPages} onClick={() => goToPage(page + 1)}>Sau <ChevronRight size={18} aria-hidden="true" /></button>
    </nav>}
  </div>;
}

function CustomerDetail({ customer, onClose, onCompleted }: { customer: SellerCustomer; onClose: () => void; onCompleted: () => void }) {
  const chat = useChat();
  const detail = useCustomerActivities(customer, onCompleted, chat.revision);
  const appointments = useAppointments(customer.propertyId, customer.customerId, chat.revision);
  const waitingForCustomer = appointments.data?.some(appointment => appointment.status === "PENDING");
  const heading = useRef<HTMLHeadingElement>(null);
  useEffect(() => { heading.current?.focus(); }, []);
  return <section className="customer-detail" id="customer-detail" aria-label={`Chi tiết ${customer.customerFullname}`}>
    <div className="customer-detail-heading"><h2 ref={heading} tabIndex={-1}>{customer.customerFullname || customer.customerUsername}</h2><button type="button" className="icon-button" aria-label="Đóng chi tiết khách hàng" onClick={onClose}><X aria-hidden="true" /></button></div>
    <Link className="customer-property" to={`/seller/properties/${customer.propertyId}`}>{customer.propertyTitle}</Link>
    <Link className="button button-secondary full" to={chatHref(true, customer.propertyId, customer.customerId)}>Mở cuộc trò chuyện</Link>
    <div className="customer-contacts">
      {customer.customerPhone && <a href={`tel:${customer.customerPhone}`}><Phone size={16} aria-hidden="true" />{customer.customerPhone}</a>}
      {customer.customerEmail && <a href={`mailto:${customer.customerEmail}`}><Mail size={16} aria-hidden="true" />{customer.customerEmail}</a>}
      {!customer.customerPhone && !customer.customerEmail && <p>Khách hàng chưa cung cấp thông tin liên hệ.</p>}
    </div>
    <h3>Lịch hẹn xem bất động sản</h3>
    {appointments.loading ? <p role="status">Đang tải lịch hẹn…</p> : appointments.error ? <div role="alert"><p>{appointments.error}</p><button type="button" className="text-link" onClick={appointments.refresh}>Tải lại lịch hẹn</button></div>
      : appointments.data?.length ? <div className="customer-appointments">{appointments.data.map(appointment => <AppointmentCard key={appointment.id} appointment={appointment} />)}</div> : <p>Chưa có lịch hẹn.</p>}
    <h3>Lịch sử tương tác</h3>
    {detail.loading ? <p role="status">Đang tải lịch sử…</p> : detail.error ? <div role="alert"><p>{detail.error}</p><button className="button button-secondary" onClick={detail.retry}>Tải lại</button></div>
      : detail.data?.length ? <ol className="customer-timeline">{detail.data.map((activity) => <li key={activity.id}>
        <div><strong>{activity.interactionTypeName || "Tương tác"}</strong><time>{formatDate(activity.createdDate)}</time></div>
        <p>{activity.message || "Không có nội dung bổ sung."}</p><small>{activity.status === 0 ? "Đã hoàn tất" : "Chưa hoàn tất"}</small>
      </li>)}</ol> : <p>Chưa có lịch sử tương tác.</p>}
    {detail.actionError && <p className="form-error" role="alert">{detail.actionError}</p>}
    {detail.completed && <p className="customer-success" role="status"><Check size={18} aria-hidden="true" /> Đã đánh dấu hoàn tất hỗ trợ.</p>}
    <LoadingButton className="button button-primary full" loading={detail.saving} loadingLabel="Đang cập nhật…" disabled={!detail.canComplete || detail.loading || appointments.loading || Boolean(appointments.error) || waitingForCustomer} onClick={() => void detail.complete()}>Hoàn tất hỗ trợ</LoadingButton>
    <p className="customer-note">{waitingForCustomer ? "Còn lịch hẹn đang chờ khách phản hồi." : "Đánh dấu các yêu cầu liên hệ và lịch hẹn đã xác nhận của khách trên tin này là hoàn tất."}</p>
  </section>;
}
