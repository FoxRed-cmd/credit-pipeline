import {
  ApplicationsApi,
  Configuration,
  MeApi,
  type ApplicationCardDto,
  type ApplicationStatus,
  type ApplicationsListApplications200Response,
  type ClientProfileDto,
  type CreateApplicationRequest,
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
const applicationsApi = new ApplicationsApi(configuration);

export function fetchMe(): Promise<MeDto> {
  return meApi.meGetMe();
}

export function saveProfile(profile: ClientProfileDto): Promise<ClientProfileDto> {
  return meApi.meUpdateMyProfile({ clientProfileDto: profile });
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
