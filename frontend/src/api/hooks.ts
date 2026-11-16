import { keepPreviousData, useQuery } from "@tanstack/react-query";
import type { ApplicationStatus, DecisionMode, DeliveryStatus } from "./generated";
import {
  confirmEmailChange,
  fetchApplication,
  fetchDashboardSummary,
  fetchMe,
  listAdminDeliveries,
  listAdminUsers,
  listApplications,
  listAuditLog,
  listMyDocuments,
  listNotifications,
  type AuditLogQuery,
} from "./client";

/** `enabled: false` нужен экранам входа: сотруднику профиль клиента не требуется. */
export function useMe(options?: { enabled?: boolean }) {
  return useQuery({
    queryKey: ["me"],
    queryFn: fetchMe,
    staleTime: 60_000,
    enabled: options?.enabled ?? true,
  });
}

/**
 * Подтверждение новой почты по ссылке из письма. Токен одноразовый, поэтому повторных
 * попыток нет: ошибка «ссылка использована» повтором не лечится. Ожидающий адрес после
 * успеха приходит из {@code /me} — страница инвалидирует {@code ["me"]}.
 */
export function useEmailConfirmation(token: string | null) {
  return useQuery({
    queryKey: ["email-confirmation", token],
    queryFn: () => confirmEmailChange(token ?? ""),
    enabled: Boolean(token),
    retry: false,
    staleTime: Infinity,
  });
}

/** Документы профиля клиента: нужны и в профиле, и на шаге документов заявки. */
export function useProfileDocuments() {
  return useQuery({
    queryKey: ["profile-documents"],
    queryFn: listMyDocuments,
    staleTime: 30_000,
  });
}

export function useApplications() {
  return useQuery({
    queryKey: ["applications"],
    // В курсовом демо заявок единицы; берём максимум страницы, чтобы старые не терялись.
    queryFn: () => listApplications({ size: 100 }),
  });
}

export interface OfficerApplicationsFilter {
  page: number;
  scope: "exceptions" | "all";
  statuses: ApplicationStatus[];
  createdFrom?: Date;
  createdTo?: Date;
  clientName?: string;
  mode?: DecisionMode;
  sort: string;
  /** Размер страницы; 100 нужен сводке статусов для чипов фильтра. */
  size?: number;
}

/** Очередь исключений и полный реестр специалиста: фильтры и пагинация на сервере. */
export function useOfficerApplications(filter: OfficerApplicationsFilter) {
  return useQuery({
    queryKey: ["officer-applications", filter],
    queryFn: () =>
      listApplications({
        page: filter.page,
        size: filter.size ?? 20,
        scope: filter.scope,
        status: filter.statuses.length > 0 ? filter.statuses : undefined,
        createdFrom: filter.createdFrom,
        createdTo: filter.createdTo,
        clientName: filter.clientName || undefined,
        mode: filter.mode,
        sort: filter.sort,
      }),
    placeholderData: keepPreviousData,
  });
}

export function useApplication(id: number) {
  return useQuery({
    queryKey: ["application", id],
    queryFn: () => fetchApplication(id),
    enabled: Number.isFinite(id),
  });
}

export function useNotifications() {
  return useQuery({
    queryKey: ["notifications"],
    queryFn: () => listNotifications(0, 100),
    staleTime: 30_000,
  });
}

export function useDashboardSummary() {
  return useQuery({
    queryKey: ["dashboard", "summary"],
    queryFn: fetchDashboardSummary,
    staleTime: 30_000,
  });
}

export interface AdminUsersFilter {
  page: number;
  search: string;
}

/** Пользователи админки: страница и поиск считаются в Keycloak. */
export function useAdminUsers(filter: AdminUsersFilter) {
  return useQuery({
    queryKey: ["admin-users", filter],
    queryFn: () =>
      listAdminUsers({ page: filter.page, size: 20, search: filter.search || undefined }),
    placeholderData: keepPreviousData,
  });
}

/** Журнал аудита: фильтры по дате, пользователю и действию. */
export function useAuditLog(filter: AuditLogQuery) {
  return useQuery({
    queryKey: ["admin-audit", filter],
    queryFn: () => listAuditLog({ ...filter, size: filter.size ?? 20 }),
    placeholderData: keepPreviousData,
  });
}

export interface AdminDeliveriesFilter {
  page: number;
  status?: DeliveryStatus;
  /** Размер страницы; 100 нужен сводке для счётчиков статусов. */
  size?: number;
}

/** Очередь писем админки: статус и страница считаются на сервере. */
export function useAdminDeliveries(filter: AdminDeliveriesFilter) {
  return useQuery({
    queryKey: ["admin-deliveries", filter],
    queryFn: () =>
      listAdminDeliveries({
        page: filter.page,
        size: filter.size ?? 20,
        status: filter.status,
      }),
    placeholderData: keepPreviousData,
  });
}
