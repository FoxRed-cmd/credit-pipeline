import {
  ApplicationsApi,
  Configuration,
  MeApi,
  type ClientProfileDto,
  type CreateApplicationRequest,
  type MeDto,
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
