import { useState } from "react";
import type { AuditEntryDto } from "../api/generated";
import { useAuditLog } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { Icon } from "../components/Icon";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { Pagination } from "../components/Pagination";
import { formatDateTime } from "../format";
import { useDebouncedValue } from "../useDebouncedValue";

type Period = "all" | "7" | "30";

const PAGE_SIZE = 12;

/** Действия совпадают с CHECK-списком `audit.audit_log` (спека 02 §2.12). */
const ACTIONS: { value: string; label: string }[] = [
  { value: "LOGIN", label: "Вход в систему" },
  { value: "LOGOUT", label: "Выход" },
  { value: "CREATE", label: "Создание" },
  { value: "UPDATE", label: "Изменение" },
  { value: "DELETE", label: "Удаление" },
  { value: "STATUS_CHANGE", label: "Смена статуса" },
  { value: "DECISION", label: "Кредитное решение" },
  { value: "SIGN", label: "Подписание договора" },
  { value: "DECLINE", label: "Отказ клиента" },
  { value: "EXPIRE", label: "Истечение срока" },
  { value: "ISSUE", label: "Выдача кредита" },
  { value: "IDENTITY_CODE_SENT", label: "Код подтверждения отправлен" },
  { value: "IDENTITY_CONFIRMED", label: "Личность подтверждена" },
  { value: "IDENTITY_FAILED", label: "Подтверждение личности не удалось" },
  { value: "PROFILE_LOCKED", label: "Профиль заблокирован" },
];

const ACTION_LABEL = new Map(ACTIONS.map((action) => [action.value, action.label]));

/** Технические имена сущностей читаются как разделы интерфейса. */
const ENTITY_LABELS: Record<string, string> = {
  User: "Пользователь",
  CreditApplication: "Заявка",
  ClientProfile: "Профиль клиента",
  BorrowerProfile: "Анкета заёмщика",
  Document: "Документ",
  Delivery: "Доставка",
  Notification: "Уведомление",
  Session: "Сессия",
  ScoringRun: "Скоринг",
  Decision: "Решение",
};

const PERIOD_OPTIONS: Array<{ value: Period; label: string }> = [
  { value: "all", label: "За всё время" },
  { value: "7", label: "За 7 дней" },
  { value: "30", label: "За 30 дней" },
];

/**
 * Журнал действий: фильтры по периоду, пользователю и действию. Значения `action` берутся
 * из CHECK-списка, поэтому неизвестного действия в фильтре быть не может.
 */
export function AdminAuditPage() {
  const [searchDraft, setSearchDraft] = useState("");
  const [period, setPeriod] = useState<Period>("all");
  const [createdFrom, setCreatedFrom] = useState<Date | undefined>(undefined);
  const [action, setAction] = useState("");
  const [page, setPage] = useState(0);

  const actorEmail = useDebouncedValue(searchDraft, 320).trim();

  // Прототип считает период скользящим окном от текущего момента, а не от полуночи.
  const changePeriod = (value: Period) => {
    setPeriod(value);
    setCreatedFrom(value === "all" ? undefined : new Date(Date.now() - Number(value) * 86_400_000));
    setPage(0);
  };

  const audit = useAuditLog({
    page,
    size: PAGE_SIZE,
    createdFrom,
    actorEmail: actorEmail || undefined,
    action: action || undefined,
  });
  const problem = useProblem(audit.error);
  const totalPages = audit.data?.totalPages ?? 0;
  const content = audit.data?.content ?? [];

  return (
    <>
      <PageHeader
        title="Журнал аудита"
        description="Все значимые действия пользователей и системы. Записи не редактируются."
      />

      <div className="toolbar">
        <div className="toolbar__search">
          <Icon name="search" size="sm" />
          <input
            className="input"
            type="search"
            value={searchDraft}
            onChange={(event) => {
              setSearchDraft(event.target.value);
              setPage(0);
            }}
            placeholder="Поиск по email пользователя"
            aria-label="Поиск в журнале аудита"
          />
        </div>
        <select
          className="filter-select"
          aria-label="Тип действия"
          value={action}
          onChange={(event) => {
            setAction(event.target.value);
            setPage(0);
          }}
        >
          <option value="">Все действия</option>
          {ACTIONS.map((item) => (
            <option key={item.value} value={item.value}>
              {item.label}
            </option>
          ))}
        </select>
        <select
          className="filter-select"
          aria-label="Период"
          value={period}
          onChange={(event) => changePeriod(event.target.value as Period)}
        >
          {PERIOD_OPTIONS.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
      </div>

      {audit.isPending && !audit.data ? <LoadingBlock label="Загружаем журнал аудита…" /> : null}

      {audit.error && problem ? (
        <ErrorPanel problem={problem} onRetry={() => void audit.refetch()} />
      ) : null}

      {audit.data ? (
        <div className="panel panel--flush">
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th scope="col">Время</th>
                  <th scope="col">Пользователь</th>
                  <th scope="col">Действие</th>
                  <th scope="col">Объект</th>
                  <th scope="col">Детали</th>
                </tr>
              </thead>
              <tbody>
                {content.length === 0 ? (
                  <tr>
                    <td colSpan={5}>
                      <EmptyState
                        icon={<Icon name="shield" size="lg" />}
                        title="Записей нет"
                        description="Измените фильтры или период."
                      />
                    </td>
                  </tr>
                ) : null}
                {content.map((entry) => (
                  <tr key={entry.id}>
                    <td className="mono" style={{ whiteSpace: "nowrap" }}>
                      {formatDateTime(entry.createdAt)}
                    </td>
                    <td>
                      {entry.actorEmail ? (
                        entry.actorEmail
                      ) : (
                        <span className="tag tag--system">система</span>
                      )}
                    </td>
                    <td>
                      <span className="cell-main">
                        {ACTION_LABEL.get(entry.action) ?? entry.action}
                      </span>
                      <span className="cell-sub mono">{entry.action}</span>
                    </td>
                    <td className="mono">{entityLabel(entry)}</td>
                    <td style={{ maxWidth: "26rem", overflowWrap: "anywhere" }}>
                      {formatDetails(entry.details)}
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
            totalElements={audit.data.totalElements}
            visibleCount={content.length}
            onPageChange={setPage}
          />
        </div>
      ) : null}
    </>
  );
}

function entityLabel(entry: AuditEntryDto): string {
  // У заявок в деталях есть читаемый номер: он полезнее технического идентификатора.
  const number = entry.details?.number;
  if (entry.entityType === "CreditApplication" && typeof number === "string") {
    return number;
  }
  const label = ENTITY_LABELS[entry.entityType] ?? entry.entityType;
  return entry.entityId != null ? `${label} #${entry.entityId}` : label;
}

/** Детали приходят как JSON-объект: показываем пары «ключ: значение» без фигурных скобок. */
function formatDetails(details: Record<string, unknown> | undefined): string {
  const entries = Object.entries(details ?? {}).filter(
    ([, value]) => value !== null && value !== undefined && value !== "",
  );
  if (entries.length === 0) {
    return "—";
  }
  return entries.map(([key, value]) => `${key}: ${formatDetailValue(value)}`).join("; ");
}

function formatDetailValue(value: unknown): string {
  if (typeof value === "string") {
    return value;
  }
  if (typeof value === "number" || typeof value === "boolean") {
    return String(value);
  }
  return JSON.stringify(value);
}
