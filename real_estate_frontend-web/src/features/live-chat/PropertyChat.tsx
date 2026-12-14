import { useCallback, useEffect, useId, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { MessageCircle } from "lucide-react";
import { ConversationPanel } from "./ConversationPanel";

interface Props {
  propertyId: number;
  partnerId: number;
  partnerName?: string;
  propertyTitle: string;
  disabled?: boolean;
}

export function PropertyChat({ propertyId, partnerId, partnerName, propertyTitle, disabled }: Props) {
  const [open, setOpen] = useState(false);
  const dialogId = useId();
  const dialog = useRef<HTMLDivElement>(null);
  const close = useCallback(() => setOpen(false), []);

  useEffect(() => {
    if (!open) return;
    const previousFocus = document.activeElement;
    const target = dialog.current?.querySelector<HTMLTextAreaElement>("textarea:not(:disabled)") || dialog.current;
    target?.focus({ preventScroll: true });
    const escape = (event: KeyboardEvent) => {
      if (event.key === "Escape") { event.preventDefault(); close(); }
    };
    window.addEventListener("keydown", escape);
    return () => {
      window.removeEventListener("keydown", escape);
      if (previousFocus instanceof HTMLElement && previousFocus.isConnected) previousFocus.focus({ preventScroll: true });
    };
  }, [open, close]);

  return <>
    <button type="button" className="button button-secondary full" disabled={disabled}
      aria-expanded={open} aria-controls={dialogId} aria-haspopup="dialog" onClick={() => setOpen(true)}>
      <MessageCircle aria-hidden="true" /> Mở tin nhắn
    </button>
    {createPortal(<div ref={dialog} id={dialogId} className="property-chat-dialog" role="dialog"
      aria-label={`Nhắn tin với ${partnerName || "người đăng tin"}`} tabIndex={-1} hidden={!open} inert={!open}>
      <ConversationPanel propertyId={propertyId} partnerId={partnerId} partnerName={partnerName}
        propertyTitle={propertyTitle} active={open} onClose={close} />
    </div>, document.body)}
  </>;
}
