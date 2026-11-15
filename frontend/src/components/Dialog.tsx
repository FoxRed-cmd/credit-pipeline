import { useEffect, useRef, type ReactNode } from "react";
import { Icon } from "./Icon";

interface DialogProps {
  open: boolean;
  title: string;
  subtitle?: string;
  wide?: boolean;
  footer?: ReactNode;
  children: ReactNode;
  onClose: () => void;
}

/**
 * Модальное окно дизайн-системы (`<dialog>` из прототипа): заголовок с подписью,
 * закрытие по Esc и клику по подложке, действия — в собственном футере.
 */
export function Dialog({
  open,
  title,
  subtitle,
  wide = false,
  footer,
  children,
  onClose,
}: DialogProps) {
  const ref = useRef<HTMLDialogElement | null>(null);

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) {
      return;
    }
    const handleCancel = (event: Event) => {
      event.preventDefault();
      onClose();
    };
    dialog.addEventListener("cancel", handleCancel);
    return () => dialog.removeEventListener("cancel", handleCancel);
  }, [onClose]);

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) {
      return;
    }
    if (open && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  return (
    <dialog
      ref={ref}
      className={`od-dialog${wide ? " od-dialog--wide" : ""}`}
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          onClose();
        }
      }}
    >
      <div className="od-dialog__head">
        <div>
          <div className="od-dialog__title">{title}</div>
          {subtitle ? <div className="od-dialog__sub">{subtitle}</div> : null}
        </div>
        <button type="button" className="od-dialog__close" aria-label="Закрыть" onClick={onClose}>
          <Icon name="x" />
        </button>
      </div>
      <div className="od-dialog__body">{children}</div>
      {footer ? <div className="od-dialog__foot">{footer}</div> : null}
    </dialog>
  );
}
