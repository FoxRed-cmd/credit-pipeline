import { useState } from "react";
import { Alert, Badge, Button, Form, Table } from "react-bootstrap";
import { retryAdminDelivery } from "../api/client";
import { readProblem, type ApiProblem } from "../api/errors";
import type { DeliveryDto, DeliveryStatus } from "../api/generated";
import { useAdminDeliveries, type AdminDeliveriesFilter } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { formatDateTime } from "../format";
import {
  DELIVERY_STATUS_LABELS,
  DELIVERY_STATUS_VARIANTS,
  NOTIFICATION_TYPE_LABELS,
} from "../status";

const STATUS_ORDER: DeliveryStatus[] = ["PENDING", "SENDING", "SENT", "FAILED", "DEAD"];

/** Повторять имеет смысл только то, что не ушло: PENDING уже стоит в очереди. */
const RETRYABLE: ReadonlySet<DeliveryStatus> = new Set(["FAILED", "DEAD"]);

interface RetryNotice {
  recipient?: string;
  type: DeliveryDto["notificationType"];
}

/**
 * Очередь писем: администратор видит, кому и какое письмо не ушло, сколько было попыток
 * и текст последней ошибки. Повтор возвращает доставку в `PENDING`, а шедуллер отправит
 * её при следующем проходе.
 */
export function AdminDeliveriesPage() {
  const [filter, setFilter] = useState<AdminDeliveriesFilter>({ page: 0 });
  const [busyId, setBusyId] = useState<number | null>(null);
  const [notice, setNotice] = useState<RetryNotice | null>(null);
  const [retryError, setRetryError] = useState<ApiProblem | null>(null);

  const deliveries = useAdminDeliveries(filter);
  const problem = useProblem(deliveries.error);
  const totalPages = deliveries.data?.totalPages ?? 0;

  const retry = async (delivery: DeliveryDto) => {
    setBusyId(delivery.id);
    setNotice(null);
    setRetryError(null);
    try {
      await retryAdminDelivery(delivery.id);
      setNotice({ recipient: delivery.recipientEmail, type: delivery.notificationType });
      await deliveries.refetch();
    } catch (error) {
      setRetryError(await readProblem(error));
    } finally {
      setBusyId(null);
    }
  };

  if (deliveries.isPending) {
    return <LoadingBlock label="Загружаем очередь писем…" />;
  }

  if (deliveries.error || !deliveries.data) {
    return problem ? (
      <ErrorPanel problem={problem} onRetry={() => void deliveries.refetch()} />
    ) : (
      <LoadingBlock label="Загружаем очередь писем…" />
    );
  }

  const content = deliveries.data.content;

  return (
    <>
      <PageHeader
        eyebrow="Администрирование"
        title="Доставки писем"
        description="Транзакционный outbox: письмо пишется в очередь вместе с уведомлением, а SMTP-сбой не откатывает бизнес-операцию."
      />

      <Form className="d-flex flex-wrap gap-2 align-items-end mb-3">
        <Form.Group controlId="deliveryStatus" className="mb-0">
          <Form.Label className="small text-muted mb-1">Статус</Form.Label>
          <Form.Select
            value={filter.status ?? ""}
            onChange={(event) =>
              setFilter({
                page: 0,
                status:
                  event.target.value === "" ? undefined : (event.target.value as DeliveryStatus),
              })
            }
          >
            <option value="">Все статусы</option>
            {STATUS_ORDER.map((status) => (
              <option key={status} value={status}>
                {DELIVERY_STATUS_LABELS[status]}
              </option>
            ))}
          </Form.Select>
        </Form.Group>
        {filter.status ? (
          <Button variant="outline-secondary" onClick={() => setFilter({ page: 0 })}>
            Сбросить
          </Button>
        ) : null}
      </Form>

      {notice ? (
        <Alert variant="success" dismissible onClose={() => setNotice(null)}>
          Письмо «{NOTIFICATION_TYPE_LABELS[notice.type]}» для{" "}
          {notice.recipient ?? "получателя без адреса"} снова в очереди. Попытки сброшены; отправка
          произойдёт при следующем проходе шедуллера.
        </Alert>
      ) : null}

      {retryError ? (
        <Alert variant="warning" dismissible onClose={() => setRetryError(null)}>
          Повторить не удалось: {retryError.title}
          {retryError.detail ? ` — ${retryError.detail}` : ""}
        </Alert>
      ) : null}

      {content.length === 0 ? (
        <EmptyState
          title="Доставок не найдено"
          description={
            filter.status
              ? "В этом статусе писем нет. Выберите другой статус или сбросьте фильтр."
              : "Outbox пуст: все уведомления уже доставлены или ещё не создавались."
          }
        />
      ) : (
        <>
          <Table className="applications-table" hover responsive>
            <thead>
              <tr>
                <th>Получатель</th>
                <th>Письмо</th>
                <th>Статус</th>
                <th>Попытки</th>
                <th>Последняя ошибка</th>
                <th>Следующая попытка</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {content.map((delivery) => (
                <tr key={delivery.id}>
                  <td>{delivery.recipientEmail ?? "нет адреса"}</td>
                  <td>
                    {NOTIFICATION_TYPE_LABELS[delivery.notificationType] ??
                      delivery.notificationType}
                  </td>
                  <td>
                    <Badge
                      bg={DELIVERY_STATUS_VARIANTS[delivery.status] ?? "secondary"}
                      className="status-badge"
                    >
                      {DELIVERY_STATUS_LABELS[delivery.status] ?? delivery.status}
                    </Badge>
                  </td>
                  <td>{delivery.attempts}</td>
                  <td className="delivery-error">{delivery.lastError ?? "—"}</td>
                  <td className="text-nowrap">
                    {delivery.status === "SENT" ? "—" : formatDateTime(delivery.nextAttemptAt)}
                  </td>
                  <td className="text-end">
                    {RETRYABLE.has(delivery.status) ? (
                      delivery.recipientEmail ? (
                        <Button
                          size="sm"
                          variant="outline-primary"
                          disabled={busyId === delivery.id}
                          onClick={() => void retry(delivery)}
                        >
                          {busyId === delivery.id ? "Повторяем…" : "Повторить"}
                        </Button>
                      ) : (
                        <span className="text-muted small" title="Письмо некуда отправить">
                          Нет адреса
                        </span>
                      )
                    ) : null}
                  </td>
                </tr>
              ))}
            </tbody>
          </Table>

          <div className="d-flex justify-content-between align-items-center">
            <span className="text-muted small">
              Всего: {deliveries.data.totalElements}; страница {deliveries.data.page + 1} из{" "}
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
