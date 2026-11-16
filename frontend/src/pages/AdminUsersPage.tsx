import { useMemo, useState } from "react";
import { updateAdminUser } from "../api/client";
import { readProblem, type ApiProblem } from "../api/errors";
import type { UserListItemDto } from "../api/generated";
import { useAdminUsers } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { keycloak, ROLE_LABEL, type AppRole } from "../auth/keycloak";
import { Dialog } from "../components/Dialog";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { Field } from "../components/Field";
import { Icon } from "../components/Icon";
import { Notice } from "../components/Notice";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { Pagination } from "../components/Pagination";
import { formatDateTime, formatInitials, formatPlural } from "../format";
import { useDebouncedValue } from "../useDebouncedValue";

const ROLES: AppRole[] = ["CLIENT", "OFFICER", "ADMIN"];

const ROLE_ORDER: Record<AppRole, number> = { ADMIN: 0, OFFICER: 1, CLIENT: 2 };

/** Тона бейджей ролей — как в прототипе: админ акцентный, специалист синий, клиент нейтральный. */
const ROLE_TONE: Record<AppRole, string> = {
  ADMIN: "accent",
  OFFICER: "info",
  CLIENT: "neutral",
};

const USER_PLURAL = ["пользователь", "пользователя", "пользователей"] as const;

/** Keycloak отдаёт ФИО в порядке «Имя Фамилия»: для сортировки берём последнее слово. */
function lastNameOf(user: UserListItemDto): string {
  const parts = (user.fullName ?? "").trim().split(/\s+/).filter(Boolean);
  return parts.length > 1 ? parts[parts.length - 1] : (user.fullName ?? user.email);
}

/** Ошибка изменения учётной записи показывается в строке, которую не удалось изменить. */
interface RowError {
  id: number;
  message: string;
}

/**
 * Справочник учётных записей. Роль и признак «включён» живут в Keycloak, поэтому каждое
 * изменение — PATCH через Admin API; при его недоступности ошибка показывается в строке,
 * а страница продолжает работать (тикет 12).
 */
export function AdminUsersPage() {
  const [searchDraft, setSearchDraft] = useState("");
  const [page, setPage] = useState(0);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [successNotice, setSuccessNotice] = useState<string | null>(null);
  const [rowError, setRowError] = useState<RowError | null>(null);
  const [roleUser, setRoleUser] = useState<UserListItemDto | null>(null);
  const [roleDraft, setRoleDraft] = useState<AppRole>("CLIENT");
  const [roleError, setRoleError] = useState<string | null>(null);

  const search = useDebouncedValue(searchDraft, 300).trim();
  const users = useAdminUsers({ page, search });
  const problem = useProblem(users.error);
  const totalPages = users.data?.totalPages ?? 0;
  const selfEmail = keycloak.tokenParsed?.email ?? "";

  const sorted = useMemo(() => {
    const content = [...(users.data?.content ?? [])];
    return content.sort(
      (left, right) =>
        ROLE_ORDER[left.role] - ROLE_ORDER[right.role] ||
        lastNameOf(left).localeCompare(lastNameOf(right), "ru"),
    );
  }, [users.data]);

  const changeAccess = async (user: UserListItemDto, enabled: boolean) => {
    setRowError(null);
    setSuccessNotice(null);
    if (user.email === selfEmail) {
      setRowError({ id: user.id, message: "Нельзя отключить собственную учётную запись." });
      return;
    }
    setBusyId(user.id);
    try {
      await updateAdminUser(user.id, { enabled });
      await users.refetch();
      setSuccessNotice(enabled ? "Доступ включён" : "Доступ отключён");
    } catch (error) {
      const failure: ApiProblem = await readProblem(error);
      setRowError({
        id: user.id,
        message: failure.detail ? `${failure.title} — ${failure.detail}` : failure.title,
      });
    } finally {
      setBusyId(null);
    }
  };

  const openRoleDialog = (user: UserListItemDto) => {
    setRowError(null);
    setSuccessNotice(null);
    setRoleUser(user);
    setRoleDraft(user.role);
    setRoleError(null);
  };

  const closeRoleDialog = () => {
    if (busyId !== null) {
      return;
    }
    setRoleUser(null);
    setRoleError(null);
  };

  const saveRole = async () => {
    if (!roleUser) {
      return;
    }
    if (roleDraft === roleUser.role) {
      setRoleUser(null);
      return;
    }
    setBusyId(roleUser.id);
    setRoleError(null);
    setRowError(null);
    setSuccessNotice(null);
    try {
      await updateAdminUser(roleUser.id, { role: roleDraft });
      await users.refetch();
      setSuccessNotice(`Роль обновлена: ${roleUser.email} — ${ROLE_LABEL[roleDraft]}.`);
      setRoleUser(null);
    } catch (error) {
      const failure: ApiProblem = await readProblem(error);
      const message = failure.detail ? `${failure.title} — ${failure.detail}` : failure.title;
      setRoleError(message);
      setRowError({ id: roleUser.id, message });
    } finally {
      setBusyId(null);
    }
  };

  const totalElements = users.data?.totalElements ?? 0;

  return (
    <>
      <PageHeader
        title="Пользователи"
        description="Справочник учётных записей и ролей. Роли синхронизируются с Keycloak в продуктивной системе."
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
            placeholder="Поиск по email или ФИО"
            aria-label="Поиск пользователей"
          />
        </div>
        <span className="meta" style={{ marginLeft: "auto" }}>
          {totalElements} {formatPlural(totalElements, USER_PLURAL)}
        </span>
      </div>

      {successNotice ? (
        <div style={{ marginBottom: "var(--space-4)" }}>
          <Notice variant="ok" title={successNotice} />
        </div>
      ) : null}

      {users.isPending && !users.data ? (
        <LoadingBlock label="Загружаем пользователей из Keycloak…" />
      ) : null}

      {users.error && problem ? (
        <ErrorPanel problem={problem} onRetry={() => void users.refetch()} />
      ) : null}

      {users.data ? (
        <div className="panel panel--flush">
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th scope="col">Пользователь</th>
                  <th scope="col">Роль</th>
                  <th scope="col">Создан</th>
                  <th scope="col">Доступ</th>
                  <th scope="col" />
                </tr>
              </thead>
              <tbody>
                {sorted.length === 0 ? (
                  <tr>
                    <td colSpan={5}>
                      <EmptyState
                        icon={<Icon name="users" size="lg" />}
                        title="Ничего не найдено"
                        description={
                          search
                            ? "Измените поисковый запрос."
                            : "В Keycloak ещё нет учётных записей."
                        }
                      />
                    </td>
                  </tr>
                ) : null}
                {sorted.map((user) => (
                  <tr key={user.id}>
                    <td>
                      <div className="ds-row">
                        <span className="avatar avatar--light" aria-hidden="true">
                          {formatInitials(user.fullName ?? user.email)}
                        </span>
                        <div>
                          <span className="cell-main">{user.fullName ?? user.email}</span>
                          <span className="cell-sub">{user.email}</span>
                        </div>
                      </div>
                    </td>
                    <td>
                      <span className={`badge badge--${ROLE_TONE[user.role]}`}>
                        <span className="badge__dot" aria-hidden="true" />
                        {ROLE_LABEL[user.role]}
                      </span>
                    </td>
                    <td>{formatDateTime(user.createdAt)}</td>
                    <td>
                      <div className="ds-row" style={{ gap: "var(--space-2)" }}>
                        <label className="switch">
                          <input
                            type="checkbox"
                            checked={user.enabled}
                            disabled={busyId === user.id}
                            aria-label={`Доступ пользователя ${user.email}`}
                            onChange={(event) => void changeAccess(user, event.target.checked)}
                          />
                          <span className="switch__track" />
                        </label>
                        <span className="meta">{user.enabled ? "включён" : "отключён"}</span>
                      </div>
                    </td>
                    <td style={{ textAlign: "right" }}>
                      <button
                        type="button"
                        className="btn btn--ghost btn--sm"
                        disabled={user.email === selfEmail}
                        onClick={() => openRoleDialog(user)}
                      >
                        Изменить роль
                      </button>
                      {rowError?.id === user.id ? (
                        <div
                          className="row-error"
                          role="alert"
                          style={{ marginTop: 4, marginLeft: "auto", maxWidth: "16rem" }}
                        >
                          {rowError.message}
                        </div>
                      ) : null}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {totalPages > 1 ? (
            <Pagination
              page={page}
              pageSize={users.data.size}
              totalPages={totalPages}
              totalElements={totalElements}
              visibleCount={sorted.length}
              onPageChange={setPage}
            />
          ) : null}
        </div>
      ) : null}

      <p className="meta" style={{ marginTop: "var(--space-3)" }}>
        Отключение доступа блокирует вход, но не удаляет историю заявок и аудита.
      </p>

      <Dialog
        open={roleUser !== null}
        title="Изменить роль"
        subtitle={roleUser ? `${roleUser.fullName ?? roleUser.email} · ${roleUser.email}` : ""}
        onClose={closeRoleDialog}
        footer={
          <>
            <button
              type="button"
              className="btn btn--secondary"
              onClick={closeRoleDialog}
              disabled={busyId !== null}
            >
              Отмена
            </button>
            <button
              type="button"
              className="btn btn--primary"
              onClick={() => void saveRole()}
              disabled={busyId !== null}
            >
              {busyId !== null ? "Сохраняем…" : "Сохранить"}
            </button>
          </>
        }
      >
        <Field id="roleSelect" label="Роль">
          <select
            id="roleSelect"
            className="select"
            value={roleDraft}
            onChange={(event) => setRoleDraft(event.target.value as AppRole)}
          >
            {ROLES.map((role) => (
              <option key={role} value={role}>
                {ROLE_LABEL[role]}
              </option>
            ))}
          </select>
        </Field>
        <div style={{ marginTop: "var(--space-4)" }}>
          <Notice>
            Роль определяет доступные разделы. Изменение фиксируется в журнале аудита.
          </Notice>
        </div>
        {roleError ? (
          <div style={{ marginTop: "var(--space-4)" }}>
            <Notice variant="danger" title="Не удалось изменить роль">
              <p>{roleError}</p>
            </Notice>
          </div>
        ) : null}
      </Dialog>
    </>
  );
}
