import { Button, Card } from "react-bootstrap";
import { Navigate, useLocation } from "react-router-dom";
import { currentRole, isAuthenticated, login, ROLE_HOME } from "../auth/keycloak";

export function LoginPage() {
  const location = useLocation();
  const role = currentRole();
  const from = (location.state as { from?: string } | null)?.from;

  if (isAuthenticated() && role) {
    return <Navigate to={ROLE_HOME[role]} replace />;
  }
  if (isAuthenticated()) {
    return <Navigate to="/403" replace />;
  }

  return (
    <div className="auth-page">
      <Card className="auth-card">
        <Card.Body>
          <p className="eyebrow">ВИВТ · курсовая работа</p>
          <h1>Кредитный конвейер</h1>
          <p className="lead">
            Заявки на потребительский кредит: от заполнения профиля до подписания договора.
          </p>
          <Button size="lg" className="w-100 mt-3" onClick={() => void login(from)}>
            Войти через Keycloak
          </Button>
        </Card.Body>
      </Card>
    </div>
  );
}
