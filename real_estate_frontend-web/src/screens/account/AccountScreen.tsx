import { useEffect, useRef, useState } from "react";
import { Camera, Check, CircleUserRound, LoaderCircle, LogOut, Pencil } from "lucide-react";
import { accountApi } from "../../services/api/account/accountApi";
import { session } from "../../services/api/core/session";
import type { UserProfile } from "../../types";
import { LoadingButton } from "../../components/ui/LoadingButton";
import { useProfileEditor } from "../../hooks/useProfileEditor";
import { ProfileEditForm } from "./ProfileEditForm";

export function AccountPage() {
  const [profile, setProfile] = useState<UserProfile>();
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [file, setFile] = useState<File>();
  const [preview, setPreview] = useState("");
  const [failedImage, setFailedImage] = useState("");
  const [saving, setSaving] = useState(false);
  const submitting = useRef(false);
  const previewRef = useRef("");
  const fileInput = useRef<HTMLInputElement>(null);
  const mounted = useRef(false);
  const editor = useProfileEditor(profile, setProfile);
  const busy = saving || editor.saving;
  const editButton = useRef<HTMLButtonElement>(null);
  const wasEditing = useRef(false);
  useEffect(() => {
    if (wasEditing.current && !editor.editing) editButton.current?.focus();
    wasEditing.current = editor.editing;
  }, [editor.editing]);
  useEffect(() => {
    mounted.current = true;
    let active = true;
    const generation = session.generation;
    const controller = new AbortController();
    accountApi.getProfile(AbortSignal.any([controller.signal, AbortSignal.timeout(20_000)])).then((data) => {
      if (active && generation === session.generation) setProfile(data);
    }).catch((error) => {
      if (active && generation === session.generation) setError(error instanceof Error ? error.message : "Không tải được hồ sơ.");
    });
    return () => {
      mounted.current = false;
      active = false;
      controller.abort();
      if (previewRef.current) URL.revokeObjectURL(previewRef.current);
    };
  }, []);
  useEffect(() => {
    const reset = () => {
      if (previewRef.current) URL.revokeObjectURL(previewRef.current);
      previewRef.current = "";
      setProfile(undefined); setFile(undefined); setPreview("");
      setSuccess(""); setError(""); setSaving(false);
    };
    window.addEventListener("session-cleared", reset);
    return () => window.removeEventListener("session-cleared", reset);
  }, []);

  function resetSelection() {
    if (previewRef.current) URL.revokeObjectURL(previewRef.current);
    previewRef.current = "";
    setPreview("");
    setFile(undefined);
    if (fileInput.current) fileInput.current.value = "";
  }

  async function saveAvatar(event: React.SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!file || !profile || submitting.current || editor.editing || editor.saving) return;
    submitting.current = true;
    const generation = session.generation;
    setSaving(true);
    setError("");
    setSuccess("");
    try {
      const updated = await accountApi.updateAvatar(file, profile);
      if (!mounted.current || generation !== session.generation) return;
      setProfile(updated);
      setFailedImage("");
      resetSelection();
      setSuccess("Đã cập nhật ảnh đại diện.");
    } catch (error) {
      if (!mounted.current || generation !== session.generation) return;
      setError(error instanceof Error ? error.message : "Không thể cập nhật ảnh đại diện.");
    } finally {
      submitting.current = false;
      if (mounted.current && generation === session.generation) setSaving(false);
    }
  }
  const avatar = preview || profile?.avatar;
  return (
    <div className="page-shell">
      <div className="container narrow">
        <div className="page-intro compact-intro">
          <span className="eyebrow">Tài khoản</span>
          <h1>Hồ sơ của bạn</h1>
        </div>
        <div className="profile-card">
          <button
            type="button"
            className="avatar-editor"
            aria-label="Đổi ảnh đại diện"
            disabled={!profile || busy || editor.editing}
            onClick={() => fileInput.current?.click()}
          >
            <span className="avatar">
            {avatar && avatar !== failedImage ? (
              <img src={avatar} alt="Ảnh đại diện" decoding="async" onError={() => setFailedImage(avatar)} />
            ) : (
              <CircleUserRound />
            )}
            </span>
            <span className="avatar-edit-overlay" aria-hidden="true">
              <Camera />
              <span>Đổi ảnh</span>
            </span>
            <span className="avatar-edit-badge" aria-hidden="true">
              {saving ? <LoaderCircle className="spin" /> : <Camera />}
            </span>
          </button>
          <div className="profile-identity">
            <h2>{profile ? profile.fullname || profile.username : error ? "Không tải được hồ sơ" : "Đang tải..."}</h2>
            {profile && <>
              <p>@{profile.username}</p>
              <dl className="profile-contact">
                <div>
                  <dt>Email</dt>
                  <dd>{profile.email || "Chưa cập nhật"}</dd>
                </div>
                <div>
                  <dt>Số điện thoại</dt>
                  <dd>{profile.phone || "Chưa cập nhật"}</dd>
                </div>
              </dl>
            </>}
          </div>
          {editor.editing && <ProfileEditForm editor={editor} />}
          {editor.success && <p className="profile-save-success" role="status"><Check aria-hidden="true" />{editor.success}</p>}
          <form className="avatar-form" onSubmit={saveAvatar} hidden={!file && !error && !success}>
            <input
              hidden
              aria-label="Thay đổi ảnh đại diện"
              ref={fileInput}
              id="avatar-file"
              type="file"
              accept="image/jpeg,image/png,image/webp"
              disabled={!profile || busy || editor.editing}
              onChange={(event) => {
                const selected = event.currentTarget.files?.[0];
                resetSelection();
                setError("");
                setSuccess("");
                if (!selected) return;
                if (!["image/jpeg", "image/png", "image/webp"].includes(selected.type)) {
                  setError("Vui lòng chọn ảnh JPG, PNG hoặc WebP.");
                  return;
                }
                if (!selected.size || selected.size > 5 * 1024 * 1024) {
                  setError("Ảnh phải có dung lượng lớn hơn 0 và tối đa 5 MB.");
                  return;
                }
                previewRef.current = URL.createObjectURL(selected);
                setPreview(previewRef.current);
                setFile(selected);
              }}
            />
            {error && <div className="form-error" role="alert">{error}</div>}
            {success && <p className="avatar-success" role="status"><Check aria-hidden="true" />{success}</p>}
            {file && <div className="avatar-selection">
              <p className="avatar-preview-note" role="status">Ảnh mới đang được xem trước. Nhấn lưu để cập nhật.</p>
              <div className="avatar-actions">
              <LoadingButton type="submit" className="button button-primary" loading={saving} loadingLabel="Đang lưu...">Lưu ảnh đại diện</LoadingButton>
              <button type="button" className="button button-secondary" disabled={saving} onClick={() => { resetSelection(); setError(""); setSuccess(""); }}>Hủy</button>
              </div>
            </div>}
          </form>
          <div className="profile-actions">
          {!editor.editing && <button ref={editButton} type="button" className="button button-primary" disabled={!profile || busy}
            onClick={() => { resetSelection(); setError(""); setSuccess(""); editor.start(); }}>
            <Pencil aria-hidden="true" /> Chỉnh sửa thông tin
          </button>}
          <button
            type="button"
            className="button button-secondary"
            disabled={busy}
            onClick={() => {
              session.clear();
              location.href = "/";
            }}
          >
            <LogOut /> Đăng xuất
          </button>
          </div>
        </div>
      </div>
    </div>
  );
}

