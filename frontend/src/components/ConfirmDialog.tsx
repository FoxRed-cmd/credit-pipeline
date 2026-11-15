import { Modal } from "react-bootstrap";

interface ConfirmDialogProps {
  open: boolean;
  title: string;
  text: string;
  confirmLabel?: string;
  danger?: boolean;
  busy?: boolean;
  onCancel: () => void;
  onConfirm: () => void;
}

/** Подтверждение в оформлении дизайн-системы вместо системного окна браузера. */
export function ConfirmDialog({
  open,
  title,
  text,
  confirmLabel = "Подтвердить",
  danger = false,
  busy = false,
  onCancel,
  onConfirm,
}: ConfirmDialogProps) {
  return (
    <Modal show={open} onHide={onCancel} centered>
      <Modal.Header closeButton>
        <Modal.Title>{title}</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        <p className="body-sm muted">{text}</p>
      </Modal.Body>
      <Modal.Footer>
        <button type="button" className="btn btn--secondary" onClick={onCancel}>
          Отмена
        </button>
        <button
          type="button"
          className={`btn ${danger ? "btn--danger" : "btn--primary"}`}
          onClick={onConfirm}
          disabled={busy}
        >
          {busy ? "Удаляем…" : confirmLabel}
        </button>
      </Modal.Footer>
    </Modal>
  );
}
