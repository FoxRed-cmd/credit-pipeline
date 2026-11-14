import { useState } from "react";
import { Button, ButtonGroup, Form, Pagination, Table } from "react-bootstrap";
import { Link, useNavigate } from "react-router-dom";
import { useOfficerApplications } from "../api/hooks";
import { ApplicationStatus, type DecisionMode } from "../api/generated";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { StatusBadge } from "../components/StatusBadge";
import { formatDateTime, formatMoney } from "../format";
import { STATUS_LABELS } from "../status";
type Scope = "exceptions" | "all";

/** Порядок статусов в фильтре — как в контракте, чтобы список не расходился с enum. */
const FILTER_STATUSES = Object.values(ApplicationStatus);

/** Даты приходят из input[type=date] строками; API принимает их без времени. */
function toDate(value: string): Date | undefined {
  if (!value) {
    return undefined;
  }
  const [year, month, day] = value.split("-").map(Number);
  return new Date(year, month - 1, day);
}

/**
 * Реестр специалиста (спека 04 §3.5): по умолчанию очередь исключений, переключатель
 * «Все заявки» показывает полный реестр. Фильтры, сортировка и пагинация — на сервере.
 */
export function OfficerApplicationsPage() {
  const navigate = useNavigate();
  const [scope, setScope] = useState<Scope>("exceptions");
  const [statuses, setStatuses] = useState<ApplicationStatus[]>([]);
  const [createdFrom, setCreatedFrom] = useState("");
  const [createdTo, setCreatedTo] = useState("");
  const [clientNameDraft, setClientNameDraft] = useState("");
  const [clientName, setClientName] = useState("");
  const [mode, setMode] = useState<DecisionMode | "">("");
  const [sort, setSort] = useState("createdAt,desc");
  const [page, setPage] = useState(0);

  const applications = useOfficerApplications({
    page,
    scope,
    statuses,
    createdFrom: toDate(createdFrom),
    createdTo: toDate(createdTo),
    clientName,
    mode: mode === "" ? undefined : mode,
    sort,
  });
  const problem = useProblem(applications.error);

  const update = <T,>(setter: (value: T) => void) => {
    return (value: T) => {
      setter(value);
      setPage(0);
    };
  };
  const changeScope = update(setScope);
  const changeMode = update(setMode);

  const [sortProperty, sortDirection] = sort.split(",");

  const sortBy = (property: string) => {
    const direction = sortProperty === property && sortDirection === "asc" ? "desc" : "asc";
    setSort(`${property},${direction}`);
    setPage(0);
  };

  const sortMark = (property: string) =>
    sortProperty === property ? (sortDirection === "asc" ? "↑" : "↓") : "";

  const sortableHeader = (property: string, label: string) => (
    <th>
      <button
        type="button"
        className="btn btn-link p-0 text-decoration-none"
        onClick={() => sortBy(property)}
      >
        {label} {sortMark(property)}
      </button>
    </th>
  );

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
        <Form.Group controlId="officerStatuses" className="mb-0">
          <Form.Label className="small text-muted mb-1">Статус (можно несколько)</Form.Label>
          <Form.Select
            multiple
            htmlSize={4}
            value={statuses}
            onChange={(event) =>
              update(setStatuses)(
                Array.from(
                  event.target.selectedOptions,
                  (option) => option.value as ApplicationStatus,
                ),
              )
            }
          >
            {FILTER_STATUSES.map((value) => (
              <option key={value} value={value}>
                {STATUS_LABELS[value]}
              </option>
            ))}
          </Form.Select>
        </Form.Group>

        <Form.Group controlId="officerCreatedFrom" className="mb-0">
          <Form.Label className="small text-muted mb-1">Создана с</Form.Label>
          <Form.Control
            type="date"
            value={createdFrom}
            onChange={(event) => update(setCreatedFrom)(event.target.value)}
          />
        </Form.Group>

        <Form.Group controlId="officerCreatedTo" className="mb-0">
          <Form.Label className="small text-muted mb-1">Создана по</Form.Label>
          <Form.Control
            type="date"
            value={createdTo}
            onChange={(event) => update(setCreatedTo)(event.target.value)}
          />
        </Form.Group>

        <Form.Group controlId="officerMode" className="mb-0">
          <Form.Label className="small text-muted mb-1">Решение</Form.Label>
          <Form.Select
            value={mode}
            onChange={(event) => changeMode(event.target.value as DecisionMode | "")}
          >
            <option value="">Любое</option>
            <option value="AUTO">Авто</option>
            <option value="MANUAL">Ручное</option>
          </Form.Select>
        </Form.Group>

        <Form
          className="mb-0"
          onSubmit={(event) => {
            event.preventDefault();
            update(setClientName)(clientNameDraft.trim());
          }}
        >
          <Form.Group controlId="officerClientName" className="mb-0">
            <Form.Label className="small text-muted mb-1">Фамилия клиента</Form.Label>
            <div className="d-flex gap-2">
              <Form.Control
                value={clientNameDraft}
                onChange={(event) => setClientNameDraft(event.target.value)}
                placeholder="Иванов"
              />
              <Button type="submit" variant="outline-primary">
                Найти
              </Button>
            </div>
          </Form.Group>
        </Form>
      </div>

      <p className="form-hint">
        {totalElements > 0 ? `Найдено заявок: ${totalElements}.` : "Заявок не найдено."}
      </p>

      {applications.isPending ? <LoadingBlock label="Загружаем заявки…" /> : null}

      {applications.error && problem ? (
        <ErrorPanel problem={problem} onRetry={() => void applications.refetch()} />
      ) : null}

      {applications.data && applications.data.content.length === 0 ? (
        <EmptyState
          title={scope === "exceptions" ? "Очередь пуста" : "Заявок нет"}
          description={
            scope === "exceptions"
              ? "Правила провели все заявки сами или фильтры ничего не нашли. Загляните в полный реестр."
              : "В реестре нет заявок под выбранные фильтры."
          }
        />
      ) : null}

      {applications.data && applications.data.content.length > 0 ? (
        <>
          <div className="table-responsive">
            <Table hover className="applications-table align-middle">
              <thead>
                <tr>
                  {sortableHeader("number", "Номер")}
                  <th>Клиент</th>
                  {sortableHeader("amount", "Сумма")}
                  <th>Срок</th>
                  {sortableHeader("status", "Статус")}
                  {sortableHeader("score", "Балл")}
                  {sortableHeader("pdn", "ПДН")}
                  {sortableHeader("createdAt", "Создана")}
                </tr>
              </thead>
              <tbody>
                {applications.data.content.map((application) => (
                  <tr
                    key={application.id}
                    role="link"
                    style={{ cursor: "pointer" }}
                    onClick={() => navigate(`/officer/applications/${application.id}`)}
                  >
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
                    <td>
                      {application.pdn === undefined ? "—" : `${application.pdn.toFixed(2)} %`}
                    </td>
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
