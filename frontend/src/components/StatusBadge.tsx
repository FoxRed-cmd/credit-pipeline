import type { ApplicationStatus } from "../api/generated";
import { STATUS_LABELS, STATUS_VARIANTS } from "../status";

/** Семантика статуса: цвет, точка и подпись — как в дизайн-системе. */
export function StatusBadge({ status }: { status: ApplicationStatus }) {
  const variant = STATUS_VARIANTS[status] ?? "neutral";
  return (
    <span className={`badge badge--${variant} status-badge`}>
      <span className="badge__dot" aria-hidden="true" />
      {STATUS_LABELS[status] ?? status}
    </span>
  );
}
