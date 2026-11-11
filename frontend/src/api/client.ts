import {
  ApplicationsApi,
  ClientProfileApi,
  Configuration,
  DocumentsApi,
  MeApi,
  type ApplicationCardDto,
  type ApplicationStatus,
  type ApplicationsListApplications200Response,
  type ClientProfileDto,
  type CreateApplicationRequest,
  type DocumentDto,
  type DocumentType,
  type MeDto,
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
