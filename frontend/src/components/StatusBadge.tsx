import { Badge } from "react-bootstrap";
import type { ApplicationStatus } from "../api/generated";
import { STATUS_LABELS, STATUS_VARIANTS } from "../status";

export function StatusBadge({ status }: { status: ApplicationStatus }) {
  return (
    <Badge bg={STATUS_VARIANTS[status] ?? "secondary"} className="status-badge">
      {STATUS_LABELS[status] ?? status}
    </Badge>
  );
}
