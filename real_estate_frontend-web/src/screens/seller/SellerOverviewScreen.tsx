import { ArrowRight, House, LoaderCircle, Users } from "lucide-react";
import { Link } from "../../components/ui/Navigation";
import { SellerPropertyRow } from "../../components/property/SellerPropertyRow";
import { State } from "../../components/ui/State";
import { useSellerOverview } from "../../hooks/useSellerOverview";
import { formatDate } from "../../utils/format";

export function SellerOverview() {
  const overview = useSellerOverview();
  const { data, loading, error } = overview;
  const properties = data?.recentProperties || [];
  return <div className="seller-overview">
    <div className="seller-header"><div><h1>Tổng quan</h1><p>Nắm tình hình tin đăng và những khách hàng cần theo dõi.</p></div>
      <Link className="button button-primary" to="/seller/post">Đăng tin mới <ArrowRight aria-hidden="true" /></Link>
    </div>
    {loading ? <p className="seller-list-loading" role="status"><LoaderCircle className="spin" aria-hidden="true" /> Đang tải tổng quan…</p>
      : error ? <div role="alert"><p>{error}</p><button className="button button-secondary" onClick={overview.refresh}>Tải lại</button></div>
        : data && <>
          <dl className="overview-metrics">
            <div><dt>Tổng số tin</dt><dd>{data.totalProperties.toLocaleString("vi-VN")}</dd><Link to="/seller/properties">Quản lý tin đăng <ArrowRight size={16} aria-hidden="true" /></Link></div>
            <div><dt>Đang hiển thị</dt><dd>{data.publishedProperties.toLocaleString("vi-VN")}</dd><span>Tin đã được duyệt</span></div>
            <div><dt>Chờ duyệt</dt><dd>{data.pendingProperties.toLocaleString("vi-VN")}</dd><span>Đang chờ xét duyệt</span></div>
            <div><dt>Lượt khách quan tâm</dt><dd>{data.totalCustomers.toLocaleString("vi-VN")}</dd><span>Tính theo từng khách và tin đăng</span></div>
          </dl>
          <div className="overview-follow-up"><div><h2>{data.waitingCustomers > 0 ? `${data.waitingCustomers} lượt khách cần theo dõi` : "Chưa có lượt khách cần theo dõi"}</h2>
            <p>{data.waitingCustomers > 0 ? "Xem yêu cầu mới nhất và liên hệ khách để trao đổi thêm." : "Tiếp tục theo dõi khách quan tâm trong khu vực Khách hàng."}</p></div>
            <Link className="button button-secondary" to="/seller/customers?status=1">Xem khách hàng <ArrowRight size={18} aria-hidden="true" /></Link>
          </div>
          <div className="overview-property-status"><span>Tin bị từ chối: <strong>{data.rejectedProperties}</strong></span><span>Tin đã xóa: <strong>{data.deletedProperties}</strong></span></div>
          <section className="seller-section"><div className="overview-section-heading"><h2>Khách quan tâm gần đây</h2><Link className="text-link" to="/seller/customers">Xem tất cả <ArrowRight size={16} aria-hidden="true" /></Link></div>
            {data.recentCustomers.length ? <div className="overview-customers">{data.recentCustomers.map((customer) => <article key={`${customer.customerId}:${customer.propertyId}`}>
              <div><h3><Link to={`/seller/customers?propertyId=${customer.propertyId}&keyword=${encodeURIComponent(customer.customerUsername)}`}>{customer.customerFullname || customer.customerUsername}</Link></h3>
                <p>{customer.propertyTitle}</p><small>{customer.latestChannelName || "Tương tác"} · {formatDate(customer.lastActivityAt)}</small></div>
              <span className="status-pill">{customer.status === 0 ? "Đã hoàn tất" : "Cần theo dõi"}</span>
            </article>)}</div> : <State icon={<Users />} title="Chưa có khách quan tâm" text="Những khách tương tác với tin đăng sẽ xuất hiện tại đây." />}
          </section>
          <section className="seller-section"><div className="overview-section-heading"><h2>Tin cập nhật gần đây</h2><Link className="text-link" to="/seller/properties">Xem tất cả <ArrowRight size={16} aria-hidden="true" /></Link></div>
            {properties.length ? <div className="seller-list">{properties.slice(0, 4).map((property) => <SellerPropertyRow key={property.id} property={property} />)}</div>
              : <State icon={<House />} title="Chưa có tin đăng" text="Tạo tin đầu tiên để bắt đầu tiếp cận người mua." action={<Link className="button button-primary" to="/seller/post">Đăng tin</Link>} />}
          </section>
        </>}
  </div>;
}
