import type { ReactNode } from "react";
import { Navigate, useLocation } from "react-router-dom";
import { currentRole, isAuthenticated, type AppRole } from "../auth/keycloak";

interface RequireRoleProps {
  roles: AppRole[];
  children: ReactNode;
}

/**
 * Проверяет роль из токена. Чужая роль уходит на экран «Нет доступа»,
 * неаутентифицированный пользователь — на вход с сохранением адреса возврата.
 */
export function RequireRole({ roles, children }: RequireRoleProps) {
  const location = useLocation();

  if (!isAuthenticated()) {
    return (
      <Navigate to="/login" replace state={{ from: `${location.pathname}${location.search}` }} />
    );
  }

  const role = currentRole();
  if (role === null || !roles.includes(role)) {
    return <Navigate to="/403" replace />;
  }

  return <>{children}</>;
}
