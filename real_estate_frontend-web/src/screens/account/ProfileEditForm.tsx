import { useEffect, useRef } from "react";
import { Save } from "lucide-react";
import { LoadingButton } from "../../components/ui/LoadingButton";
import type { useProfileEditor } from "../../hooks/useProfileEditor";

export function ProfileEditForm({ editor }: { editor: ReturnType<typeof useProfileEditor> }) {
  const form = useRef<HTMLFormElement>(null);
  useEffect(() => { form.current?.querySelector<HTMLInputElement>("input")?.focus(); }, []);
  useEffect(() => { form.current?.querySelector<HTMLInputElement>('[aria-invalid="true"]')?.focus(); }, [editor.errors]);

  return <form ref={form} className="profile-edit-form" aria-labelledby="profile-edit-heading" noValidate
    onSubmit={event => { event.preventDefault(); void editor.save(); }}>
    <h3 id="profile-edit-heading">Chỉnh sửa thông tin</h3>
    <fieldset disabled={editor.saving}>
      <div className="profile-edit-fields">
        <div><label htmlFor="profile-fullname">Họ và tên</label>
          <input id="profile-fullname" name="fullname" autoComplete="name" maxLength={255}
            value={editor.values.fullname} onChange={event => editor.change("fullname", event.target.value)}
            aria-invalid={Boolean(editor.errors.fullname)} aria-describedby={editor.errors.fullname ? "profile-fullname-error" : undefined} />
          {editor.errors.fullname && <span id="profile-fullname-error" className="profile-field-error">{editor.errors.fullname}</span>}
        </div>
        <div><label htmlFor="profile-email">Email</label>
          <input id="profile-email" name="email" type="email" autoComplete="email" maxLength={255}
            value={editor.values.email} onChange={event => editor.change("email", event.target.value)}
            aria-invalid={Boolean(editor.errors.email)} aria-describedby={editor.errors.email ? "profile-email-error" : undefined} />
          {editor.errors.email && <span id="profile-email-error" className="profile-field-error">{editor.errors.email}</span>}
        </div>
        <div><label htmlFor="profile-phone">Số điện thoại</label>
          <input id="profile-phone" name="phone" type="tel" autoComplete="tel" inputMode="tel" maxLength={50}
            value={editor.values.phone} onChange={event => editor.change("phone", event.target.value)}
            aria-invalid={Boolean(editor.errors.phone)} aria-describedby={editor.errors.phone ? "profile-phone-error" : "profile-phone-hint"} />
          <span id="profile-phone-hint" className="profile-field-hint">Bắt đầu bằng 0, gồm 10 chữ số.</span>
          {editor.errors.phone && <span id="profile-phone-error" className="profile-field-error">{editor.errors.phone}</span>}
        </div>
      </div>
    </fieldset>
    {editor.error && <div className="form-error" role="alert">{editor.error}</div>}
    <div className="avatar-actions">
      <LoadingButton className="button button-primary" type="submit" loading={editor.saving} loadingLabel="Đang lưu..." disabled={!editor.dirty}>
        <Save aria-hidden="true" /> Lưu thay đổi
      </LoadingButton>
      <button className="button button-secondary" type="button" disabled={editor.saving} onClick={editor.cancel}>Hủy</button>
    </div>
  </form>;
}
