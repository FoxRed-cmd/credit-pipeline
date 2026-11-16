import { useMe } from "../api/hooks";
import { currentRole, isAuthenticated, ROLE_HOME } from "./keycloak";

/**
 * Домашний маршрут текущего пользователя. Клиенту без профиля сначала нужен
 * `/profile`, поэтому до ответа `/me` маршрут неизвестен (`null`) — экран держит
 * блок загрузки и не мигает чужой страницей. Сотрудники и администраторы
 * `/me` не ждут: им профиль клиента не нужен.
 */
export function useHomePath(): string | null {
  const authenticated = isAuthenticated();
  const role = authenticated ? currentRole() : null;
  const needsProfile = role === "CLIENT";
  const { data: me, isPending, isError } = useMe({ enabled: needsProfile });

  if (!authenticated) {
    return "/login";
  }
  if (!role) {
    return "/403";
  }
  if (!needsProfile) {
    return ROLE_HOME[role];
  }
  if (isPending) {
    return null;
  }
  if (isError) {
    // Профиль не прочитался — ведём на прежний экран клиента, он сам покажет ошибку.
    return ROLE_HOME.CLIENT;
  }
  return me?.clientProfile ? ROLE_HOME.CLIENT : "/profile";
}
