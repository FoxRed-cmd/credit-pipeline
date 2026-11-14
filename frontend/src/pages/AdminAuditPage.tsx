import { useState } from "react";
import { Button, Form, Table } from "react-bootstrap";
import { useAuditLog } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { formatDateTime } from "../format";

/** Действия совпадают с CHECK-списком `audit.audit_log` (спека 02 §2.12). */
const ACTIONS: { value: string; label: string }[] = [
  { value: "LOGIN", label: "Вход" },
  { value: "LOGOUT", label: "Выход" },
  { value: "CREATE", label: "Создание" },
  { value: "UPDATE", label: "Изменение" },
  { value: "DELETE", label: "Удаление" },
  { value: "STATUS_CHANGE", label: "Смена статуса" },
  { value: "DECISION", label: "Решение" },
  { value: "SIGN", label: "Подпись" },
  { value: "DECLINE", label: "Отказ" },
  { value: "EXPIRE", label: "Истечение срока" },
  { value: "ISSUE", label: "Выдача" },
  { value: "IDENTITY_CODE_SENT", label: "Код подтверждения отправлен" },
  { value: "IDENTITY_CONFIRMED", label: "Личность подтверждена" },
  { value: "IDENTITY_FAILED", label: "Подтверждение личности не удалось" },
];

const ACTION_LABEL = new Map(ACTIONS.map((action) => [action.value, action.label]));

/** Даты приходят из input[type=date] строками; API принимает их без времени. */
function toDate(value: string): Date | undefined {
  if (!value) {
    return undefined;
  }
  const [year, month, day] = value.split("-").map(Number);
  return new Date(year, month - 1, day);
}

interface AuditFilter {
  page: number;
  createdFrom?: Date;
  createdTo?: Date;
  actorEmail: string;
  action: string;
}

const EMPTY_FILTER: Omit<AuditFilter, "page"> = {
  createdFrom: undefined,
  createdTo: undefined,
  actorEmail: "",
  action: "",
};

/**
 * Журнал действий: фильтры по дате, пользователю и действию. Значения `action` берутся
 * из CHECK-списка, поэтому неизвестного действия в фильтре быть не может.
 */
export function AdminAuditPage() {
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [actorEmailDraft, setActorEmailDraft] = useState("");
  const [actionDraft, setActionDraft] = useState("");
  const [filter, setFilter] = useState<AuditFilter>({ ...EMPTY_FILTER, page: 0 });

  const audit = useAuditLog(filter);
  const problem = useProblem(audit.error);
  const totalPages = audit.data?.totalPages ?? 0;

  if (audit.isPending) {
    return <LoadingBlock label="Загружаем журнал аудита…" />;
  }

  if (audit.error || !audit.data) {
    return problem ? (
      <ErrorPanel problem={problem} onRetry={() => void audit.refetch()} />
    ) : (
      <LoadingBlock label="Загружаем журнал аудита…" />
    );
  }

  const content = audit.data.content;

  return (
    <>
      <PageHeader
        eyebrow="Администрирование"
        title="Журнал аудита"
        description="Кто, что и над чем сделал. Автоматические действия пишутся с актором «система»."
      />

      <Form
        className="d-flex flex-wrap gap-3 align-items-end mb-3"
        onSubmit={(event) => {
          event.preventDefault();
          setFilter({
            page: 0,
            createdFrom: toDate(from),
            createdTo: toDate(to),
            actorEmail: actorEmailDraft.trim(),
            action: actionDraft,
          });
        }}
      >
        <Form.Group controlId="auditFrom" className="mb-0">
          <Form.Label className="small text-muted mb-1">Дата с</Form.Label>
          <Form.Control
            type="date"
            value={from}
            onChange={(event) => setFrom(event.target.value)}
          />
        </Form.Group>
        <Form.Group controlId="auditTo" className="mb-0">
          <Form.Label className="small text-muted mb-1">Дата по</Form.Label>
          <Form.Control type="date" value={to} onChange={(event) => setTo(event.target.value)} />
        </Form.Group>
        <Form.Group controlId="auditActor" className="mb-0">
          <Form.Label className="small text-muted mb-1">Пользователь</Form.Label>
          <Form.Control
            type="email"
            placeholder="officer@example.com"
            value={actorEmailDraft}
            onChange={(event) => setActorEmailDraft(event.target.value)}
          />
        </Form.Group>
        <Form.Group controlId="auditAction" className="mb-0">
          <Form.Label className="small text-muted mb-1">Действие</Form.Label>
          <Form.Select value={actionDraft} onChange={(event) => setActionDraft(event.target.value)}>
            <option value="">Любое</option>
            {ACTIONS.map((action) => (
              <option key={action.value} value={action.value}>
                {action.label}
              </option>
            ))}
          </Form.Select>
        </Form.Group>
        <Button type="submit" variant="primary">
          Применить
        </Button>
        <Button
          variant="outline-secondary"
          onClick={() => {
            setFrom("");
            setTo("");
            setActorEmailDraft("");
            setActionDraft("");
            setFilter({ ...EMPTY_FILTER, page: 0 });
          }}
        >
          Сбросить
        </Button>
      </Form>

      {content.length === 0 ? (
        <EmptyState
          title="Записей не найдено"
          description="Измените период, пользователя или действие."
        />
      ) : (
        <>
          <Table className="applications-table" hover responsive>
            <thead>
              <tr>
                <th>Время</th>
                <th>Пользователь</th>
                <th>Действие</th>
                <th>Объект</th>
                <th>Детали</th>
              </tr>
            </thead>
            <tbody>
              {content.map((entry) => (
                <tr key={entry.id}>
                  <td className="text-nowrap">{formatDateTime(entry.createdAt)}</td>
                  <td>{entry.actorEmail ?? "система"}</td>
                  <td>{ACTION_LABEL.get(entry.action) ?? entry.action}</td>
                  <td>
                    {entry.entityType}
                    {entry.entityId != null ? ` #${entry.entityId}` : ""}
                  </td>
                  <td className="audit-details">{formatDetails(entry.details)}</td>
                </tr>
              ))}
            </tbody>
          </Table>

          <div className="d-flex justify-content-between align-items-center">
            <span className="text-muted small">
              Всего: {audit.data.totalElements}; страница {audit.data.page + 1} из{" "}
              {Math.max(totalPages, 1)}
            </span>
            <div className="d-flex gap-2">
              <Button
                size="sm"
                variant="outline-secondary"
                disabled={filter.page === 0}
                onClick={() =>
                  setFilter((current) => ({ ...current, page: Math.max(0, current.page - 1) }))
                }
              >
                Назад
              </Button>
              <Button
                size="sm"
                variant="outline-secondary"
                disabled={filter.page + 1 >= totalPages}
                onClick={() => setFilter((current) => ({ ...current, page: current.page + 1 }))}
              >
                Вперёд
              </Button>
            </div>
          </div>
        </>
      )}
    </>
  );
}

function formatDetails(details: Record<string, unknown> | undefined): string {
  if (!details || Object.keys(details).length === 0) {
    return "—";
  }
  const text = JSON.stringify(details);
  return text.length > 120 ? `${text.slice(0, 117)}…` : text;
}
