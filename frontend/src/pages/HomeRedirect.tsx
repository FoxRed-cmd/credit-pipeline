import { Navigate } from "react-router-dom";
import { currentRole, isAuthenticated, ROLE_HOME } from "../auth/keycloak";

export function HomeRedirect() {
  if (!isAuthenticated()) {
    return <Navigate to="/login" replace />;
  }
  const role = currentRole();
  return <Navigate to={role ? ROLE_HOME[role] : "/403"} replace />;
}
