import { useEffect } from "react";
import { useNavigate } from "react-router-dom";
import { LoadingBlock } from "../components/Feedback";
import { consumeReturnTo, currentRole, isAuthenticated, ROLE_HOME } from "../auth/keycloak";

export function CallbackPage() {
  const navigate = useNavigate();

  useEffect(() => {
    if (!isAuthenticated()) {
      navigate("/login", { replace: true });
      return;
    }
    const role = currentRole();
    const returnTo = consumeReturnTo();
    navigate(returnTo ?? (role ? ROLE_HOME[role] : "/403"), { replace: true });
  }, [navigate]);

  return <LoadingBlock label="Завершаем вход…" />;
}
