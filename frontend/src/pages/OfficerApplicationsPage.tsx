import { useState } from "react";
import { Button, ButtonGroup, Form, Pagination, Table } from "react-bootstrap";
import { Link } from "react-router-dom";
import { useOfficerApplications } from "../api/hooks";
import type { ApplicationStatus } from "../api/generated";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { StatusBadge } from "../components/StatusBadge";
import { formatDateTime, formatMoney } from "../format";
import { STATUS_LABELS } from "../status";

type Scope = "exceptions" | "all";

const FILTER_STATUSES: ApplicationStatus[] = [
  "UNDER_REVIEW",
  "NEEDS_DOCUMENTS",
  "SUBMITTED",
  "DOCUMENT_CHECK",
  "SCORING",
  "APPROVED",
  "REJECTED",
  "CONTRACT_SIGNED",
  "ISSUED",
  "CANCELLED",
  "EXPIRED",
];

/**
 * Реестр специалиста (спека 04 §3.5): по умолчанию очередь исключений, переключатель
 * «Все заявки» показывает полный реестр. Фильтры и пагинация — на сервере.
 */
export function OfficerApplicationsPage() {
  const [scope, setScope] = useState<Scope>("exceptions");
  const [status, setStatus] = useState<ApplicationStatus | "">("");
  const [page, setPage] = useState(0);
  const applications = useOfficerApplications({
    page,
    scope,
    status: status === "" ? undefined : status,
  });
  const problem = useProblem(applications.error);

  const changeScope = (next: Scope) => {
    setScope(next);
    setPage(0);
  };
  const changeStatus = (next: ApplicationStatus | "") => {
    setStatus(next);
    setPage(0);
  };

  const totalPages = applications.data?.totalPages ?? 0;
  const totalElements = applications.data?.totalElements ?? 0;

  return (
    <>
      <PageHeader
        eyebrow="Рабочее место специалиста"
        title={scope === "exceptions" ? "Очередь исключений" : "Все заявки"}
        description={
          scope === "exceptions"
            ? "Заявки, которые правила не смогли провести сами: их разбирает специалист."
            : "Полный реестр, включая автоматические решения, отказы клиента и истёкшие одобрения."
        }
        actions={
          <ButtonGroup size="sm">
            <Button
              variant={scope === "exceptions" ? "primary" : "outline-primary"}
              onClick={() => changeScope("exceptions")}
            >
              Очередь исключений
            </Button>
            <Button
              variant={scope === "all" ? "primary" : "outline-primary"}
              onClick={() => changeScope("all")}
            >
              Все заявки
            </Button>
          </ButtonGroup>
        }
      />

      <div className="d-flex flex-wrap gap-3 align-items-end mb-3">
        <Form.Group controlId="officerStatus" className="mb-0">
          <Form.Label className="small text-muted mb-1">Статус</Form.Label>
          <Form.Select
            value={status}
            onChange={(event) => changeStatus(event.target.value as ApplicationStatus | "")}
          >
            <option value="">Все статусы</option>
            {FILTER_STATUSES.map((value) => (
              <option key={value} value={value}>
                {STATUS_LABELS[value]}
              </option>
            ))}
          </Form.Select>
        </Form.Group>
        <span className="form-hint">
          {totalElements > 0
            ? `Найдено заявок: ${totalElements}. Сортировка — по дате создания, новые сверху.`
            : "Сортировка — по дате создания, новые сверху."}
        </span>
      </div>

      {applications.isPending ? <LoadingBlock label="Загружаем заявки…" /> : null}

      {applications.error && problem ? (
        <ErrorPanel problem={problem} onRetry={() => void applications.refetch()} />
      ) : null}

      {applications.data && applications.data.content.length === 0 ? (
        <EmptyState
          title={scope === "exceptions" ? "Очередь пуста" : "Заявок нет"}
          description={
            scope === "exceptions"
              ? "Правила провели все заявки сами. Загляните в полный реестр, чтобы увидеть историю."
              : "В реестре пока нет заявок: они появятся после отправки клиентами."
          }
        />
      ) : null}

      {applications.data && applications.data.content.length > 0 ? (
        <>
          <div className="table-responsive">
            <Table hover className="applications-table align-middle">
              <thead>
                <tr>
                  <th>Номер</th>
                  <th>Клиент</th>
                  <th>Сумма</th>
                  <th>Срок</th>
                  <th>Статус</th>
                  <th>Балл</th>
                  <th>Создана</th>
                </tr>
              </thead>
              <tbody>
                {applications.data.content.map((application) => (
                  <tr key={application.id}>
                    <td>
                      <Link to={`/officer/applications/${application.id}`}>
                        {application.number}
                      </Link>
                    </td>
                    <td>{application.clientName}</td>
                    <td>{formatMoney(application.amount)}</td>
                    <td>{application.termMonths} мес.</td>
                    <td>
                      <StatusBadge status={application.status} />
                    </td>
                    <td>{application.score ?? "—"}</td>
                    <td>{formatDateTime(application.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </Table>
          </div>

          {totalPages > 1 ? (
            <div className="d-flex flex-wrap justify-content-between align-items-center gap-2">
              <span className="text-muted small">
                Страница {page + 1} из {totalPages}
              </span>
              <Pagination className="mb-0">
                <Pagination.Prev
                  disabled={page === 0}
                  onClick={() => setPage((current) => Math.max(0, current - 1))}
                />
                <Pagination.Item active>{page + 1}</Pagination.Item>
                <Pagination.Next
                  disabled={page + 1 >= totalPages}
                  onClick={() => setPage((current) => current + 1)}
                />
              </Pagination>
            </div>
          ) : null}
        </>
      ) : null}
    </>
  );
}
