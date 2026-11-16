import { Navigate } from "react-router-dom";
import { useHomePath } from "../auth/home";
import { LoadingBlock } from "../components/Feedback";

export function HomeRedirect() {
  const home = useHomePath();
  if (home === null) {
    return <LoadingBlock label="Открываем профиль…" />;
  }
  return <Navigate to={home} replace />;
}
