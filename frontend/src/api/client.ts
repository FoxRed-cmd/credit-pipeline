import {
  AdminAuditApi,
  AdminDeliveriesApi,
  AdminUsersApi,
  ApplicationsApi,
  ClientProfileApi,
  Configuration,
  ContractApi,
  DashboardApi,
  DocumentsApi,
  EmailConfirmationApi,
  MeApi,
  NotificationsApi,
  type ApplicationCardDto,
  type ApplicationDto,
  type ApplicationStatus,
  type ApplicationsListApplications200Response,
  type AdminAuditListAudit200Response,
  type AdminDeliveriesListDeliveries200Response,
  type AdminUsersListUsers200Response,
  type AuditEntryDto,
  type DeliveryDto,
  type DeliveryStatus,
  type Role,
  type UpdateUserRequest,
  type ClientProfileDto,
  type CreateApplicationRequest,
  type ContractDto,
  type DashboardSummaryDto,
  type DecisionDto,
  type DecisionMode,
  type DecisionRequest,
  type DeclineApplicationRequest,
  type DocumentDto,
  type DocumentType,
  type EmailChangeConfirmationDto,
  type IdentityChallengeDto,
  type IdentityVerificationDto,
  type MeDto,
  type NotificationsListNotifications200Response,
  type PendingEmailDto,
  type PassportRecognitionDto,
  type RequestDocumentsRequest,
  type ScoringResultDto,
  type UpdateApplicationRequest,
  type UpsertBorrowerProfileRequest,
  type UserListItemDto,
} from "./generated";
import { accessToken } from "../auth/keycloak";

const configuration = new Configuration({
  basePath: import.meta.env.VITE_API_BASE ?? "",
  accessToken: async () => (await accessToken()) ?? "",
});

const meApi = new MeApi(configuration);
const clientProfileApi = new ClientProfileApi(configuration);
const emailConfirmationApi = new EmailConfirmationApi(configuration);
const applicationsApi = new ApplicationsApi(configuration);
const documentsApi = new DocumentsApi(configuration);
const contractApi = new ContractApi(configuration);
const notificationsApi = new NotificationsApi(configuration);
const dashboardApi = new DashboardApi(configuration);
const adminUsersApi = new AdminUsersApi(configuration);
const adminAuditApi = new AdminAuditApi(configuration);
const adminDeliveriesApi = new AdminDeliveriesApi(configuration);

export function fetchMe(): Promise<MeDto> {
  return meApi.meGetMe();
}

export function saveProfile(profile: ClientProfileDto): Promise<ClientProfileDto> {
  return clientProfileApi.clientProfileUpdateMyProfile({ clientProfileDto: profile });
}

/**
 * Запрос смены почты: бэкенд требует свежего входа, а адрес меняется только после
 * перехода по ссылке из письма (ADR 0023).
 */
export function requestEmailChange(newEmail: string): Promise<PendingEmailDto> {
  return meApi.meRequestEmailChange({ requestEmailChangeRequest: { newEmail } });
}

/** Отмена ожидающей смены почты; действующий адрес при этом не меняется. */
export function cancelEmailChange(): Promise<void> {
  return meApi.meCancelEmailChange();
}

/** Публичное подтверждение адреса по ссылке из письма: работает без входа. */
export function confirmEmailChange(token: string): Promise<EmailChangeConfirmationDto> {
  return emailConfirmationApi.emailConfirmationConfirmEmail({ confirmEmailRequest: { token } });
}

export function createApplication(request: CreateApplicationRequest) {
  return applicationsApi.applicationsCreateApplication({ createApplicationRequest: request });
}

export interface ApplicationListQuery {
  page?: number;
  size?: number;
  sort?: string;
  scope?: "exceptions" | "all";
  status?: ApplicationStatus[];
  createdFrom?: Date;
  createdTo?: Date;
  clientName?: string;
  mode?: DecisionMode;
}

export function listApplications(
  query: ApplicationListQuery = {},
): Promise<ApplicationsListApplications200Response> {
  return applicationsApi.applicationsListApplications(query);
}

export function fetchApplication(id: number): Promise<ApplicationCardDto> {
  return applicationsApi.applicationsGetApplication({ id });
}

export function updateApplication(id: number, request: UpdateApplicationRequest) {
  return applicationsApi.applicationsUpdateApplication({ id, updateApplicationRequest: request });
}

export function saveBorrowerProfile(id: number, request: UpsertBorrowerProfileRequest) {
  return applicationsApi.applicationsUpsertBorrowerProfile({
    id,
    upsertBorrowerProfileRequest: request,
  });
}

export function submitApplication(id: number) {
  return applicationsApi.applicationsSubmitApplication({ id });
}

/** Запрос документов специалистом: только в UNDER_REVIEW. */
export function requestDocuments(
  id: number,
  request: RequestDocumentsRequest,
): Promise<ApplicationDto> {
  return applicationsApi.applicationsRequestDocuments({ id, requestDocumentsRequest: request });
}

/** Пересчёт скоринга специалистом: только в UNDER_REVIEW. */
export function rerunScoring(id: number): Promise<ScoringResultDto> {
  return applicationsApi.applicationsRerunScoring({ id });
}

/** Ручное кредитное решение специалиста: только в UNDER_REVIEW. */
export function makeDecision(id: number, request: DecisionRequest): Promise<DecisionDto> {
  return applicationsApi.applicationsMakeDecision({ id, decisionRequest: request });
}

export function issueApplication(id: number): Promise<ApplicationDto> {
  return applicationsApi.applicationsIssueApplication({ id });
}

export function startIdentityVerification(id: number): Promise<IdentityChallengeDto> {
  return applicationsApi.applicationsStartIdentityVerification({ id });
}

export function confirmIdentityVerification(
  id: number,
  code: string,
): Promise<IdentityVerificationDto> {
  return applicationsApi.applicationsConfirmIdentityVerification({
    id,
    confirmIdentityRequest: { code },
  });
}

export function signContract(id: number): Promise<ContractDto> {
  return applicationsApi.applicationsSignContract({ id });
}

export function declineApplication(
  id: number,
  request: DeclineApplicationRequest,
): Promise<ApplicationDto> {
  return applicationsApi.applicationsDeclineApplication({ id, declineApplicationRequest: request });
}

/** PDF приходит с Bearer-токеном, поэтому скачивание идёт через API-клиент, а не <a href>. */
export async function downloadContract(id: number): Promise<Blob> {
  return contractApi.contractGetContractPdf({ id });
}

export function uploadDocument(
  id: number,
  file: File,
  docType: DocumentType,
): Promise<DocumentDto> {
  return documentsApi.documentsUploadDocument({ id, file, docType });
}

/** Личная библиотека клиента: файлы загружаются один раз и переиспользуются. */
export function listMyDocuments(): Promise<DocumentDto[]> {
  return documentsApi.documentsListMyDocuments();
}

export function uploadMyDocument(file: File, docType: DocumentType): Promise<DocumentDto> {
  return documentsApi.documentsUploadMyDocument({ file, docType });
}

export function deleteMyDocument(docId: number): Promise<void> {
  return documentsApi.documentsDeleteMyDocument({ docId });
}

/**
 * Распознавание паспорта из личной библиотеки: файл читается на бэкенде и наружу
 * не передаётся, скан остаётся документом профиля.
 */
export function recognizePassport(docId: number): Promise<PassportRecognitionDto> {
  return documentsApi.documentsRecognizePassport({ docId });
}

/** Копирует выбранные документы профиля в заявку; повторный выбор не создаёт дубликатов. */
export function attachProfileDocuments(id: number, documentIds: number[]): Promise<DocumentDto[]> {
  return documentsApi.documentsAttachProfileDocuments({
    id,
    attachProfileDocumentsRequest: { documentIds },
  });
}

export function deleteDocument(id: number, docId: number): Promise<void> {
  return documentsApi.documentsDeleteDocument({ id, docId });
}

export function listNotifications(
  page = 0,
  size = 100,
): Promise<NotificationsListNotifications200Response> {
  return notificationsApi.notificationsListNotifications({ page, size });
}

export function markNotificationRead(id: number): Promise<void> {
  return notificationsApi.notificationsMarkNotificationRead({ id });
}

export function fetchDashboardSummary(): Promise<DashboardSummaryDto> {
  return dashboardApi.dashboardGetDashboardSummary();
}

export interface AdminUsersQuery {
  page?: number;
  size?: number;
  search?: string;
}

export function listAdminUsers(
  query: AdminUsersQuery = {},
): Promise<AdminUsersListUsers200Response> {
  return adminUsersApi.adminUsersListUsers(query);
}

export function updateAdminUser(
  userId: number,
  request: UpdateUserRequest,
): Promise<UserListItemDto> {
  return adminUsersApi.adminUsersUpdateUser({ userId, updateUserRequest: request });
}

export interface AuditLogQuery {
  page?: number;
  size?: number;
  createdFrom?: Date;
  createdTo?: Date;
  actorEmail?: string;
  action?: string;
}

export function listAuditLog(query: AuditLogQuery = {}): Promise<AdminAuditListAudit200Response> {
  return adminAuditApi.adminAuditListAudit(query);
}

export interface DeliveryListQuery {
  page?: number;
  size?: number;
  status?: DeliveryStatus;
}

/** Очередь писем: фильтр по статусу и пагинация считаются на сервере. */
export function listAdminDeliveries(
  query: DeliveryListQuery = {},
): Promise<AdminDeliveriesListDeliveries200Response> {
  return adminDeliveriesApi.adminDeliveriesListDeliveries(query);
}

/** Ручной повтор: сбрасывает счётчик попыток, письмо снова ждёт отправки. */
export function retryAdminDelivery(id: number): Promise<DeliveryDto> {
  return adminDeliveriesApi.adminDeliveriesRetryDelivery({ id });
}

export type { AuditEntryDto, DeliveryDto, DeliveryStatus, Role, UserListItemDto };
