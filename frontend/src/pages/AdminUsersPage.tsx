import { useState } from "react";
import { Alert, Button, Form, Table } from "react-bootstrap";
import { updateAdminUser } from "../api/client";
import { readProblem, type ApiProblem } from "../api/errors";
import type { UserListItemDto } from "../api/generated";
import { useAdminUsers } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { ROLE_LABEL, type AppRole } from "../auth/keycloak";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { formatDateTime } from "../format";

const ROLES: AppRole[] = ["CLIENT", "OFFICER", "ADMIN"];

/**
 * Справочник учётных записей. Роль и признак «включён» живут в Keycloak, поэтому каждое
 * изменение — PATCH через Admin API; при его недоступности ошибка показывается в строке,
 * а страница продолжает работать (тикет 12).
 */
export function AdminUsersPage() {
  const [searchDraft, setSearchDraft] = useState("");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [rowError, setRowError] = useState<{ id: number; problem: ApiProblem } | null>(null);

  const users = useAdminUsers({ page, search });
  const problem = useProblem(users.error);
  const totalPages = users.data?.totalPages ?? 0;

  const change = async (user: UserListItemDto, request: { enabled?: boolean; role?: AppRole }) => {
    if (user.id == null) {
      return;
    }
    setBusyId(user.id);
    setRowError(null);
    try {
      await updateAdminUser(user.id, request);
      await users.refetch();
    } catch (error) {
      setRowError({ id: user.id, problem: await readProblem(error) });
    } finally {
      setBusyId(null);
    }
  };

  if (users.isPending) {
    return <LoadingBlock label="Загружаем пользователей из Keycloak…" />;
  }

  if (users.error || !users.data) {
    return problem ? (
      <ErrorPanel problem={problem} onRetry={() => void users.refetch()} />
    ) : (
      <LoadingBlock label="Загружаем пользователей из Keycloak…" />
    );
  }

  const content = users.data.content;

  return (
    <>
      <PageHeader
        eyebrow="Администрирование"
        title="Пользователи"
        description="Роли и блокировка меняются в Keycloak и действуют не позже срока жизни access-токена (15 минут)."
      />

      <Form
        className="d-flex flex-wrap gap-2 align-items-end mb-3"
        onSubmit={(event) => {
          event.preventDefault();
          setPage(0);
          setSearch(searchDraft.trim());
        }}
      >
        <Form.Group controlId="adminUserSearch" className="mb-0">
          <Form.Label className="small text-muted mb-1">Поиск по email или имени</Form.Label>
          <Form.Control
            type="search"
            value={searchDraft}
            placeholder="client@example.com"
            onChange={(event) => setSearchDraft(event.target.value)}
          />
        </Form.Group>
        <Button type="submit" variant="primary">
          Найти
        </Button>
        {search ? (
          <Button
            variant="outline-secondary"
            onClick={() => {
              setSearchDraft("");
              setSearch("");
              setPage(0);
            }}
          >
            Сбросить
          </Button>
        ) : null}
      </Form>

      {content.length === 0 ? (
        <EmptyState
          title="Пользователей не найдено"
          description={search ? "Измените запрос поиска." : "В Keycloak ещё нет учётных записей."}
        />
      ) : (
        <>
          <Table className="applications-table" hover responsive>
            <thead>
              <tr>
                <th>Email</th>
                <th>ФИО</th>
                <th>Роль</th>
                <th>Включён</th>
                <th>Создан</th>
              </tr>
            </thead>
            <tbody>
              {content.map((user) => (
                <tr key={user.id}>
                  <td>{user.email}</td>
                  <td>{user.fullName ?? "—"}</td>
                  <td>
                    <Form.Select
                      size="sm"
                      aria-label={`Роль ${user.email}`}
                      value={user.role}
                      disabled={busyId === user.id}
                      onChange={(event) =>
                        void change(user, { role: event.target.value as AppRole })
                      }
                    >
                      {ROLES.map((role) => (
                        <option key={role} value={role}>
                          {ROLE_LABEL[role]}
                        </option>
                      ))}
                    </Form.Select>
                    {rowError?.id === user.id ? (
                      <div className="text-danger small mt-1" role="alert">
                        {rowError.problem.title}
                        {rowError.problem.detail ? ` — ${rowError.problem.detail}` : ""}
                      </div>
                    ) : null}
                  </td>
                  <td>
                    <Form.Check
                      type="switch"
                      id={`user-enabled-${user.id}`}
                      className="mb-0"
                      checked={user.enabled}
                      disabled={busyId === user.id}
                      aria-label={`Включён ${user.email}`}
                      onChange={(event) => void change(user, { enabled: event.target.checked })}
                    />
                  </td>
                  <td>{formatDateTime(user.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </Table>

          <div className="d-flex justify-content-between align-items-center">
            <span className="text-muted small">
              Всего: {users.data.totalElements}; страница {users.data.page + 1} из{" "}
              {Math.max(totalPages, 1)}
            </span>
            <div className="d-flex gap-2">
              <Button
                size="sm"
                variant="outline-secondary"
                disabled={page === 0}
                onClick={() => setPage((current) => Math.max(0, current - 1))}
              >
                Назад
              </Button>
              <Button
                size="sm"
                variant="outline-secondary"
                disabled={page + 1 >= totalPages}
                onClick={() => setPage((current) => current + 1)}
              >
                Вперёд
              </Button>
            </div>
          </div>
        </>
      )}

      {rowError ? (
        <Alert variant="warning" className="mt-3" dismissible onClose={() => setRowError(null)}>
          Keycloak не применил изменение: {rowError.problem.title}. Остальные строки доступны.
        </Alert>
      ) : null}
    </>
  );
}
