import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useOfficerApplications } from "../api/hooks";
import { ApplicationStatus, type DecisionMode } from "../api/generated";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { Icon } from "../components/Icon";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { StatusBadge } from "../components/StatusBadge";
import { formatDate, formatMoney, formatPercent } from "../format";
import { STATUS_LABELS, STATUS_VARIANTS } from "../status";

type Scope = "exceptions" | "all";
type Period = "all" | "7" | "30" | "90";
type SortKey = "amount" | "score" | "createdAt";

const PAGE_SIZE = 20;

/** Рабочий период в фильтре: сколько дней назад от сегодняшней полуночи. */
const PERIOD_OPTIONS: Array<{ value: Period; label: string }> = [
  { value: "all", label: "За всё время" },
  { value: "7", label: "За 7 дней" },
  { value: "30", label: "За 30 дней" },
  { value: "90", label: "За 90 дней" },
];

/** Порядок статусов в фильтре — как в контракте; черновики в реестр не попадают. */
const FILTER_STATUSES = Object.values(ApplicationStatus).filter((value) => value !== "DRAFT");

const STATUS_DOT_COLORS: Record<string, string> = {
  ok: "var(--ok)",
  warn: "var(--warn)",
  danger: "var(--danger)",
  info: "var(--info)",
  neutral: "var(--ink-400)",
};

function periodStart(period: Period): Date | undefined {
  if (period === "all") {
    return undefined;
  }
  const date = new Date();
  date.setHours(0, 0, 0, 0);
  date.setDate(date.getDate() - Number(period));
  return date;
}

/**
 * Реестр специалиста (спека 04 §3.5): по умолчанию очередь исключений, переключатель
 * «Все заявки» показывает полный реестр. Фильтры, сортировка и пагинация — на сервере.
 */
export function OfficerApplicationsPage() {
  const navigate = useNavigate();
  const [scope, setScope] = useState<Scope>("exceptions");
  const [statuses, setStatuses] = useState<ApplicationStatus[]>([]);
  const [period, setPeriod] = useState<Period>("all");
  const [mode, setMode] = useState<DecisionMode | "">("");
  const [searchInput, setSearchInput] = useState("");
  const [clientName, setClientName] = useState("");
  const [sortKey, setSortKey] = useState<SortKey>("createdAt");
  const [sortDir, setSortDir] = useState<"asc" | "desc">("desc");
  const [page, setPage] = useState(0);

  const createdFrom = useMemo(() => periodStart(period), [period]);
  const sort = `${sortKey},${sortDir}`;
  const normalizedMode = mode === "" ? undefined : mode;

  const applications = useOfficerApplications({
    page,
    size: PAGE_SIZE,
    scope,
    statuses,
    createdFrom,
    clientName,
    mode: normalizedMode,
    sort,
  });
  // Счётчики чипов считаются без фильтра по статусу: как в прототипе, они показывают,
  // сколько заявок осталось в каждом статусе под остальные фильтры.
  const countsQuery = useOfficerApplications({
    page: 0,
    size: 100,
    scope,
    statuses: [],
    createdFrom,
    clientName,
    mode: normalizedMode,
    sort: "createdAt,desc",
  });
  const problem = useProblem(applications.error);

  // Поиск по фамилии отправляет запрос после паузы, а не на каждый символ.
  useEffect(() => {
    const timer = window.setTimeout(() => {
      setClientName(searchInput.trim());
      setPage(0);
    }, 320);
    return () => window.clearTimeout(timer);
  }, [searchInput]);

  const counts = useMemo(() => {
    const result: Record<string, number> = {};
    for (const application of countsQuery.data?.content ?? []) {
      result[application.status] = (result[application.status] ?? 0) + 1;
    }
    return result;
  }, [countsQuery.data]);

  const toggleStatus = (status: ApplicationStatus) => {
    setStatuses((current) =>
      current.includes(status) ? current.filter((value) => value !== status) : [...current, status],
    );
    setPage(0);
  };

  const changeScope = (value: Scope) => {
    setScope(value);
    setPage(0);
  };

  const sortBy = (key: SortKey) => {
    if (key === sortKey) {
      setSortDir(sortDir === "asc" ? "desc" : "asc");
    } else {
      setSortKey(key);
      setSortDir("desc");
    }
    setPage(0);
  };

  const resetFilters = () => {
    setSearchInput("");
    setClientName("");
    setStatuses([]);
    setPeriod("all");
    setMode("");
    setPage(0);
  };

  const refresh = () => {
    void applications.refetch();
    void countsQuery.refetch();
  };

  const sortableHeader = (key: SortKey, label: string) => {
    const active = sortKey === key;
    return (
      <th
        scope="col"
        className="sortable"
        tabIndex={0}
        aria-sort={active ? (sortDir === "asc" ? "ascending" : "descending") : "none"}
        onClick={() => sortBy(key)}
        onKeyDown={(event) => {
          if (event.key === "Enter" || event.key === " ") {
            event.preventDefault();
            sortBy(key);
          }
        }}
      >
        {label}
        <span className={`sort-mark${active ? " is-active" : ""}`}>
          {active ? (sortDir === "asc" ? "↑" : "↓") : "↕"}
        </span>
      </th>
    );
  };

  const data = applications.data;
  const totalPages = data?.totalPages ?? 0;
  const totalElements = data?.totalElements ?? 0;
  const start = page * PAGE_SIZE;
  const items = data?.content ?? [];
  const selectedStatusSet = useMemo(() => new Set(statuses), [statuses]);
  // API отдаёт не больше 100 строк: на больших реестрах счётчики были бы занижены,
  // поэтому чипы показываются без цифр, но фильтрация по статусу работает.
  const countsTruncated =
    (countsQuery.data?.totalElements ?? 0) > (countsQuery.data?.content.length ?? 0);
  const visibleStatuses = countsTruncated
    ? FILTER_STATUSES
    : FILTER_STATUSES.filter(
        (status) => (counts[status] ?? 0) > 0 || selectedStatusSet.has(status),
      );

  return (
    <>
      <PageHeader
        title="Реестр заявок"
        description="По умолчанию показаны только исключения — заявки, которые правила не смогли провести автоматически."
        actions={
          <button type="button" className="btn btn--secondary" onClick={refresh}>
            <Icon name="refresh" size="sm" />
            Обновить
          </button>
        }
      />

      <div className="toolbar">
        <div className="segmented" role="group" aria-label="Область реестра">
          <button
            type="button"
            className="segmented__btn"
            aria-pressed={scope === "exceptions"}
            onClick={() => changeScope("exceptions")}
          >
            Очередь исключений
          </button>
          <button
            type="button"
            className="segmented__btn"
            aria-pressed={scope === "all"}
            onClick={() => changeScope("all")}
          >
            Все заявки
          </button>
        </div>
        <div className="toolbar__search">
          <Icon name="search" size="sm" />
          <input
            className="input"
            type="search"
            value={searchInput}
            onChange={(event) => setSearchInput(event.target.value)}
            placeholder="Поиск по фамилии клиента"
            aria-label="Поиск по заявкам"
          />
        </div>
        <select
          className="filter-select"
          aria-label="Период создания"
          value={period}
          onChange={(event) => {
            setPeriod(event.target.value as Period);
            setPage(0);
          }}
        >
          {PERIOD_OPTIONS.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
        <select
          className="filter-select"
          aria-label="Тип решения"
          value={mode}
          onChange={(event) => {
            setMode(event.target.value as DecisionMode | "");
            setPage(0);
          }}
        >
          <option value="">Все решения</option>
          <option value="AUTO">Автоматические</option>
          <option value="MANUAL">Ручные</option>
        </select>
      </div>

      {applications.isPending && !data ? <LoadingBlock label="Загружаем заявки…" /> : null}

      {applications.error && problem ? (
        <ErrorPanel problem={problem} onRetry={() => void applications.refetch()} />
      ) : null}

      {data ? (
        <div className="panel panel--flush">
          <div className="filter-bar">
            <span className="filter-bar__label">Статус:</span>
            <div className="chip-rail">
              {visibleStatuses.length > 0 ? (
                visibleStatuses.map((status) => (
                  <button
                    type="button"
                    key={status}
                    className="chip"
                    aria-pressed={selectedStatusSet.has(status)}
                    onClick={() => toggleStatus(status)}
                  >
                    <span
                      className="badge__dot"
                      style={{ background: STATUS_DOT_COLORS[STATUS_VARIANTS[status]] }}
                      aria-hidden="true"
                    />
                    {STATUS_LABELS[status]}{" "}
                    {countsTruncated ? null : (
                      <span className="chip__count">{counts[status] ?? 0}</span>
                    )}
                  </button>
                ))
              ) : (
                <span className="meta">Нет заявок под текущие фильтры</span>
              )}
            </div>
          </div>

          {items.length > 0 ? (
            <>
              <div className="table-wrap">
                <table className="table">
                  <thead>
                    <tr>
                      <th scope="col">Заявка</th>
                      <th scope="col">Клиент</th>
                      {sortableHeader("amount", "Сумма")}
                      <th scope="col">Срок</th>
                      <th scope="col">Статус</th>
                      {sortableHeader("score", "Балл")}
                      <th scope="col">ПДН</th>
                      {sortableHeader("createdAt", "Создана")}
                    </tr>
                  </thead>
                  <tbody>
                    {items.map((application) => {
                      const open = () => navigate(`/officer/applications/${application.id}`);
                      return (
                        <tr
                          key={application.id}
                          tabIndex={0}
                          role="link"
                          onClick={open}
                          onKeyDown={(event) => {
                            if (event.key === "Enter" || event.key === " ") {
                              event.preventDefault();
                              open();
                            }
                          }}
                        >
                          <td>
                            <span className="cell-main mono">{application.number}</span>
                            <span className="cell-sub">{application.purpose || "—"}</span>
                          </td>
                          <td>
                            <span className="cell-main nowrap">{application.clientName}</span>
                            <span className="cell-sub">
                              {application.documentsVerifiedAt
                                ? "Документы проверены"
                                : "Документы не проверены"}
                            </span>
                          </td>
                          <td className="td-num">{formatMoney(application.amount)}</td>
                          <td className="td-num">{application.termMonths}</td>
                          <td>
                            <StatusBadge status={application.status} />
                          </td>
                          <td className="td-num">{application.score ?? "—"}</td>
                          <td className="td-num">
                            {application.pdn === undefined
                              ? "—"
                              : formatPercent(application.pdn, 1)}
                          </td>
                          <td>
                            <span className="cell-main">{formatDate(application.createdAt)}</span>
                            <span className="cell-sub">
                              {application.decisionMode
                                ? application.decisionMode === "AUTO"
                                  ? "авто"
                                  : "вручную"
                                : "—"}
                            </span>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
              <div className="pagination">
                <span>
                  Показано {start + 1}–{Math.min(start + items.length, totalElements)} из{" "}
                  {totalElements}
                </span>
                <div className="pagination__pages">
                  <button
                    type="button"
                    className="page-btn"
                    aria-label="Предыдущая страница"
                    disabled={page === 0}
                    onClick={() => setPage((current) => Math.max(0, current - 1))}
                  >
                    <Icon name="chevron-left" size="sm" />
                  </button>
                  {Array.from({ length: totalPages }, (_, index) => (
                    <button
                      type="button"
                      key={index}
                      className="page-btn"
                      aria-current={page === index ? "true" : undefined}
                      onClick={() => setPage(index)}
                    >
                      {index + 1}
                    </button>
                  ))}
                  <button
                    type="button"
                    className="page-btn"
                    aria-label="Следующая страница"
                    disabled={page + 1 >= totalPages}
                    onClick={() => setPage((current) => current + 1)}
                  >
                    <Icon name="chevron-right" size="sm" />
                  </button>
                </div>
              </div>
            </>
          ) : (
            <EmptyState
              icon={<Icon name="file" size="lg" />}
              title={scope === "exceptions" ? "Очередь пуста" : "Заявки не найдены"}
              description={
                scope === "exceptions"
                  ? "Все заявки прошли без участия человека. Переключитесь на полный реестр, чтобы увидеть остальные."
                  : "Измените фильтры или поисковый запрос."
              }
              action={
                <button type="button" className="btn btn--secondary" onClick={resetFilters}>
                  Сбросить фильтры
                </button>
              }
            />
          )}
        </div>
      ) : null}
    </>
  );
}
