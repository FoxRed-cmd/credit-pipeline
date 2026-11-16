import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useHomePath } from "../auth/home";
import { consumeReturnTo } from "../auth/keycloak";
import { LoadingBlock } from "../components/Feedback";

export function CallbackPage() {
  const navigate = useNavigate();
  // Глубокую ссылку читаем один раз: StrictMode в dev дважды запускает эффект.
  const [returnTo] = useState(() => consumeReturnTo());
  const home = useHomePath();

  useEffect(() => {
    const target = returnTo ?? home;
    if (target) {
      navigate(target, { replace: true });
    }
  }, [navigate, returnTo, home]);

  return <LoadingBlock label="Завершаем вход…" />;
}
