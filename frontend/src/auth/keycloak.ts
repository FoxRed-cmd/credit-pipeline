import Keycloak from "keycloak-js";

const url = import.meta.env.VITE_KEYCLOAK_URL ?? "http://localhost:8081";
const realm = import.meta.env.VITE_KEYCLOAK_REALM ?? "credit-pipeline";
const clientId = import.meta.env.VITE_KEYCLOAK_CLIENT_ID ?? "credit-pipeline-frontend";

export const keycloak = new Keycloak({ url, realm, clientId });

const RETURN_TO_KEY = "credit-pipeline.returnTo";

/**
 * Значение запоминается на время жизни страницы: StrictMode в dev дважды запускает
 * эффект возврата с Keycloak, и повторное чтение sessionStorage потеряло бы deep link.
 */
let cachedReturnTo: string | null | undefined;

export type AppRole = "CLIENT" | "OFFICER" | "ADMIN";

/** Порядок совпадает с backend `Roles.PRIORITY`: старшая роль определяет экран. */
const ROLE_PRIORITY: AppRole[] = ["ADMIN", "OFFICER", "CLIENT"];

export const ALL_ROLES: AppRole[] = ["CLIENT", "OFFICER", "ADMIN"];

export const ROLE_HOME: Record<AppRole, string> = {
  CLIENT: "/my/applications",
  OFFICER: "/officer/applications",
  ADMIN: "/admin/users",
};

export const ROLE_LABEL: Record<AppRole, string> = {
  CLIENT: "Клиент",
  OFFICER: "Кредитный специалист",
  ADMIN: "Администратор",
};

/**
 * Инициализация обязана завершиться до первого рендера: иначе первый запрос
 * уйдёт без токена. `check-sso` подхватывает и возврат с кодом авторизации.
 */
export async function initKeycloak(): Promise<boolean> {
  return keycloak.init({
    onLoad: "check-sso",
    pkceMethod: "S256",
    checkLoginIframe: false,
  });
}

export function currentRole(): AppRole | null {
  const roles =
    (keycloak.tokenParsed as { realm_access?: { roles?: string[] } } | undefined)?.realm_access
      ?.roles ?? [];
  return ROLE_PRIORITY.find((role) => roles.includes(role)) ?? null;
}

export function login(returnTo?: string): Promise<void> {
  cachedReturnTo = undefined;
  const target = returnTo ?? `${window.location.pathname}${window.location.search}`;
  if (target && target !== "/login" && target !== "/auth/callback") {
    sessionStorage.setItem(RETURN_TO_KEY, target);
  }
  return keycloak.login({
    redirectUri: `${window.location.origin}/auth/callback`,
  });
}

/**
 * Step-up перед подтверждением личности: Keycloak заново спрашивает пароль, поэтому
 * {@code auth_time} становится свежим. Возврат — на ту же карточку с {@code action=sign}.
 */
export function stepUp(returnTo?: string): Promise<void> {
  cachedReturnTo = undefined;
  const target = returnTo ?? `${window.location.pathname}${window.location.search}`;
  sessionStorage.setItem(RETURN_TO_KEY, target);
  return keycloak.login({
    redirectUri: `${window.location.origin}/auth/callback`,
    prompt: "login",
  });
}

/** Бэкенд принимает {@code auth_time} не старше 5 минут на шаге {@code start}. */
export function needsStepUp(maxAgeSeconds = 300): boolean {
  const authTime = (keycloak.tokenParsed as { auth_time?: number } | undefined)?.auth_time;
  return typeof authTime !== "number" || Date.now() / 1000 - authTime > maxAgeSeconds;
}

export function consumeReturnTo(): string | null {
  if (cachedReturnTo !== undefined) {
    return cachedReturnTo;
  }
  cachedReturnTo = sessionStorage.getItem(RETURN_TO_KEY);
  sessionStorage.removeItem(RETURN_TO_KEY);
  return cachedReturnTo;
}

/**
 * Тихая досрочная ротация access-токена. Если refresh-сессия закончилась,
 * токен очищается, и следующий запрос уйдёт без заголовка — backend ответит 401.
 */
export async function accessToken(): Promise<string | undefined> {
  try {
    await keycloak.updateToken(30);
  } catch {
    keycloak.clearToken();
    return undefined;
  }
  return keycloak.token;
}

export function logout(): Promise<void> {
  cachedReturnTo = undefined;
  sessionStorage.removeItem(RETURN_TO_KEY);
  return keycloak.logout({ redirectUri: `${window.location.origin}/login` });
}

export function isAuthenticated(): boolean {
  return keycloak.authenticated === true;
}
