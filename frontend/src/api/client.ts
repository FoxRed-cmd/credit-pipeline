import {
  ApplicationsApi,
  ClientProfileApi,
  Configuration,
  ContractApi,
  DocumentsApi,
  MeApi,
  NotificationsApi,
  type ApplicationCardDto,
  type ApplicationDto,
  type ApplicationStatus,
  type ApplicationsListApplications200Response,
  type ClientProfileDto,
  type CreateApplicationRequest,
  type ContractDto,
  type DeclineApplicationRequest,
  type DocumentDto,
  type DocumentType,
  type IdentityChallengeDto,
  type IdentityVerificationDto,
  type MeDto,
  type NotificationsListNotifications200Response,
  type UpdateApplicationRequest,
  type UpsertBorrowerProfileRequest,
} from "./generated";
import { accessToken } from "../auth/keycloak";

const configuration = new Configuration({
  basePath: import.meta.env.VITE_API_BASE ?? "",
  accessToken: async () => (await accessToken()) ?? "",
});

const meApi = new MeApi(configuration);
const clientProfileApi = new ClientProfileApi(configuration);
const applicationsApi = new ApplicationsApi(configuration);
const documentsApi = new DocumentsApi(configuration);
const contractApi = new ContractApi(configuration);
const notificationsApi = new NotificationsApi(configuration);

export function fetchMe(): Promise<MeDto> {
  return meApi.meGetMe();
}

export function saveProfile(profile: ClientProfileDto): Promise<ClientProfileDto> {
  return clientProfileApi.clientProfileUpdateMyProfile({ clientProfileDto: profile });
}

export function createApplication(request: CreateApplicationRequest) {
  return applicationsApi.applicationsCreateApplication({ createApplicationRequest: request });
}

export interface ApplicationListQuery {
  page?: number;
  size?: number;
  sort?: string;
  scope?: "exceptions" | "all";
  status?: ApplicationStatus;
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
