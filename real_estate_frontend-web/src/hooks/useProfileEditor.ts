import { useEffect, useRef, useState } from "react";
import { accountApi } from "../services/api/account/accountApi";
import type { ProfileChanges } from "../services/api/account/accountApi";
import { ApiError } from "../services/api/core/http";
import { session } from "../services/api/core/session";
import type { UserProfile } from "../types";

type Fields = Record<"fullname" | "email" | "phone", string>;
const emptyFields: Fields = { fullname: "", email: "", phone: "" };

export function useProfileEditor(profile: UserProfile | undefined, onSaved: (profile: UserProfile) => void) {
  const [editing, setEditing] = useState(false);
  const [values, setValues] = useState<Fields>(emptyFields);
  const [errors, setErrors] = useState<Partial<Fields>>({});
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [saving, setSaving] = useState(false);
  const submitting = useRef(false);
  const mounted = useRef(false);

  useEffect(() => {
    mounted.current = true;
    const reset = () => { setEditing(false); setValues(emptyFields); setErrors({}); setError(""); setSuccess(""); setSaving(false); };
    window.addEventListener("session-cleared", reset);
    return () => { mounted.current = false; window.removeEventListener("session-cleared", reset); };
  }, []);

  const changes: ProfileChanges = {};
  for (const field of ["fullname", "email", "phone"] as const) {
    if (values[field].trim() !== (profile?.[field] || "")) changes[field] = values[field].trim();
  }
  const dirty = Object.keys(changes).length > 0;

  function start() {
    if (!profile || submitting.current) return;
    setValues({ fullname: profile.fullname || "", email: profile.email || "", phone: profile.phone || "" });
    setErrors({}); setError(""); setSuccess(""); setEditing(true);
  }

  function change(field: keyof Fields, value: string) {
    setValues(current => ({ ...current, [field]: value }));
    setErrors(current => ({ ...current, [field]: undefined }));
    setError(""); setSuccess("");
  }

  async function save() {
    if (!profile || !dirty || submitting.current) return;
    const invalid: Partial<Fields> = {};
    if (values.fullname.trim().length > 255) invalid.fullname = "Họ tên tối đa 255 ký tự.";
    const email = values.email.trim();
    if (email.length > 255 || (email && !/^[^\s@]+@[^\s@]+$/.test(email))) invalid.email = "Vui lòng nhập email hợp lệ.";
    if (changes.phone !== undefined && !/^0[0-9]{9}$/.test(changes.phone)) invalid.phone = "Số điện thoại phải bắt đầu bằng 0 và đủ 10 chữ số.";
    setErrors(invalid); setError(""); setSuccess("");
    if (Object.keys(invalid).length) return;
    submitting.current = true;
    setSaving(true);
    const generation = session.generation;
    try {
      const updated = await accountApi.updateProfile(changes, profile);
      if (!mounted.current || generation !== session.generation) return;
      onSaved(updated); setEditing(false); setValues(emptyFields); setSuccess("Đã cập nhật thông tin.");
    } catch (failure) {
      if (!mounted.current || generation !== session.generation) return;
      if (failure instanceof ApiError) {
        const fields: Partial<Fields> = {};
        for (const field of ["fullname", "email", "phone"] as const) {
          if (failure.fields[field]) fields[field] = failure.fields[field];
        }
        if (failure.fields.detail === "INVALID_PHONE") fields.phone = failure.message;
        setErrors(fields);
        setError(Object.keys(fields).length ? "Vui lòng kiểm tra thông tin được đánh dấu." : failure.message);
      } else setError(failure instanceof Error ? failure.message : "Không thể cập nhật thông tin.");
    } finally {
      submitting.current = false;
      if (mounted.current && generation === session.generation) setSaving(false);
    }
  }

  function cancel() {
    if (submitting.current) return;
    setEditing(false); setValues(emptyFields); setErrors({}); setError(""); setSuccess("");
  }

  return { editing, values, errors, error, success, saving, dirty, start, change, save, cancel };
}
