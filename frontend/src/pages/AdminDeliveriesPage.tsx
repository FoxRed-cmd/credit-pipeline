import { useMemo, useState } from "react";
import { retryAdminDelivery } from "../api/client";
import { readProblem } from "../api/errors";
import type { DeliveryDto, DeliveryStatus } from "../api/generated";
import { useAdminDeliveries } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { Icon } from "../components/Icon";
import { Notice } from "../components/Notice";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { Pagination } from "../components/Pagination";
import { formatDateTime } from "../format";
import { DELIVERY_STATUS_LABELS, DELIVERY_STATUS_TONES, NOTIFICATION_TYPE_LABELS } from "../status";

const PAGE_SIZE = 10;

/** Порядок статусов в фильтре — как в прототипе; SENDING не выносим в отдельную кнопку. */
const STATUS_FILTERS: Array<{ value: "" | DeliveryStatus; label: string }> = [
  { value: "", label: "Все" },
  { value: "SENT", label: "Доставлено" },
  { value: "PENDING", label: "В очереди" },
  { value: "FAILED", label: "Ошибка" },
  { value: "DEAD", label: "Не доставлено" },
];

/** Повторять имеет смысл только то, что не ушло: PENDING уже стоит в очереди. */
const RETRYABLE: ReadonlySet<DeliveryStatus> = new Set(["FAILED", "DEAD"]);

interface RetryNotice {
  tone: "ok" | "danger";
  title: string;
  detail?: string;
}

/**
 * Очередь писем: администратор видит, кому и какое письмо не ушло, сколько было попыток
 * и текст последней ошибки. Повтор возвращает доставку в `PENDING`, а шедуллер отправит
 * её при следующем проходе.
 */
export function AdminDeliveriesPage() {
  const [status, setStatus] = useState<"" | DeliveryStatus>("");
  const [page, setPage] = useState(0);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [notice, setNotice] = useState<RetryNotice | null>(null);

  const deliveries = useAdminDeliveries({
    page,
    size: PAGE_SIZE,
    status: status || undefined,
  });
  // Счётчики считаются по всей очереди: так фильтр показывает, сколько писем в каждом статусе.
  const countsQuery = useAdminDeliveries({ page: 0, size: 100 });
  const problem = useProblem(deliveries.error);
  const totalPages = deliveries.data?.totalPages ?? 0;
  const content = deliveries.data?.content ?? [];

  const counts = useMemo(() => {
    const result: Partial<Record<DeliveryStatus, number>> = {};
    for (const delivery of countsQuery.data?.content ?? []) {
      result[delivery.status] = (result[delivery.status] ?? 0) + 1;
    }
    return result;
  }, [countsQuery.data]);

  // API отдаёт не больше 100 строк: при большей очереди цифры были бы занижены.
  const countsTruncated =
    (countsQuery.data?.totalElements ?? 0) > (countsQuery.data?.content.length ?? 0);

  const retry = async (delivery: DeliveryDto) => {
    setBusyId(delivery.id);
    setNotice(null);
    try {
      await retryAdminDelivery(delivery.id);
      setNotice({
        tone: "ok",
        title: "Письмо возвращено в очередь",
        detail: `«${NOTIFICATION_TYPE_LABELS[delivery.notificationType] ?? delivery.notificationType}» для ${
          delivery.recipientEmail ?? "получателя без адреса"
        }. Попытки сброшены; отправка произойдёт при следующем проходе шедуллера.`,
      });
      await Promise.all([deliveries.refetch(), countsQuery.refetch()]);
    } catch (error) {
      const failure = await readProblem(error);
      setNotice({
        tone: "danger",
        title: "Повторить не удалось",
        detail: failure.detail ? `${failure.title} — ${failure.detail}` : failure.title,
      });
    } finally {
      setBusyId(null);
    }
  };

  const countOf = (value: "" | DeliveryStatus): number | null => {
    if (value === "") {
      return null;
    }
    return countsTruncated ? null : (counts[value] ?? 0);
  };

  return (
    <>
      <PageHeader
        title="Доставки писем"
        description="Очередь исходящих писем и результат попыток доставки."
      />

      <div className="toolbar">
        <div className="segmented" role="group" aria-label="Фильтр по статусу доставки">
          {STATUS_FILTERS.map((filter) => {
            const count = countOf(filter.value);
            return (
              <button
                type="button"
                key={filter.value || "all"}
                className="segmented__btn"
                aria-pressed={status === filter.value}
                onClick={() => {
                  setStatus(filter.value);
                  setPage(0);
                }}
              >
                {filter.label}
                {count === null ? null : ` ${count}`}
              </button>
            );
          })}
        </div>
      </div>

      {notice ? (
        <div style={{ marginBottom: "var(--space-4)" }}>
          <Notice variant={notice.tone} title={notice.title}>
            {notice.detail ? <p>{notice.detail}</p> : null}
          </Notice>
        </div>
      ) : null}

      {deliveries.isPending && !deliveries.data ? (
        <LoadingBlock label="Загружаем очередь писем…" />
      ) : null}

      {deliveries.error && problem ? (
        <ErrorPanel problem={problem} onRetry={() => void deliveries.refetch()} />
      ) : null}

      {deliveries.data ? (
        <div className="panel panel--flush">
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th scope="col">Получатель</th>
                  <th scope="col">Письмо</th>
                  <th scope="col">Статус</th>
                  <th scope="col">Попытки</th>
                  <th scope="col">Последняя ошибка</th>
                  <th scope="col">Следующая попытка</th>
                  <th scope="col" />
                </tr>
              </thead>
              <tbody>
                {content.length === 0 ? (
                  <tr>
                    <td colSpan={7}>
                      <EmptyState
                        icon={<Icon name="mail" size="lg" />}
                        title="Доставок нет"
                        description={
                          status
                            ? "В очереди нет писем с выбранным статусом."
                            : "Outbox пуст: все уведомления уже доставлены или ещё не создавались."
                        }
                      />
                    </td>
                  </tr>
                ) : null}
                {content.map((delivery) => (
                  <tr key={delivery.id}>
                    <td>
                      {delivery.recipientEmail ? (
                        <span className="cell-main">{delivery.recipientEmail}</span>
                      ) : (
                        <span className="muted">нет адреса</span>
                      )}
                    </td>
                    <td>
                      {NOTIFICATION_TYPE_LABELS[delivery.notificationType] ??
                        delivery.notificationType}
                    </td>
                    <td>
                      <span className={`badge badge--${DELIVERY_STATUS_TONES[delivery.status]}`}>
                        <span className="badge__dot" aria-hidden="true" />
                        {DELIVERY_STATUS_LABELS[delivery.status] ?? delivery.status}
                      </span>
                    </td>
                    <td className="td-num">{delivery.attempts}</td>
                    <td>
                      {delivery.lastError ? (
                        <span className="delivery-error">{delivery.lastError}</span>
                      ) : (
                        <span className="muted">—</span>
                      )}
                    </td>
                    <td style={{ whiteSpace: "nowrap" }}>
                      {delivery.status === "SENT" ? "—" : formatDateTime(delivery.nextAttemptAt)}
                    </td>
                    <td style={{ textAlign: "right" }}>
                      {RETRYABLE.has(delivery.status) ? (
                        delivery.recipientEmail ? (
                          <button
                            type="button"
                            className="btn btn--secondary btn--sm"
                            disabled={busyId === delivery.id}
                            onClick={() => void retry(delivery)}
                          >
                            <Icon name="refresh" size="sm" />
                            {busyId === delivery.id ? "Повторяем…" : "Повторить"}
                          </button>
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
            </table>
          </div>
          <Pagination
            page={page}
            pageSize={PAGE_SIZE}
            totalPages={totalPages}
            totalElements={deliveries.data.totalElements}
            visibleCount={content.length}
            onPageChange={setPage}
          />
        </div>
      ) : null}

      <p className="meta" style={{ marginTop: "var(--space-3)" }}>
        Повтор сбрасывает счётчик попыток и возвращает письмо в очередь. Недоставленные письма
        остаются в журнале.
      </p>
    </>
  );
}
