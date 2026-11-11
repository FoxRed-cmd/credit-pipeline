import { Card } from "react-bootstrap";
import { Link } from "react-router-dom";
import { currentRole, ROLE_HOME } from "../auth/keycloak";

interface AccessPageProps {
  code: string;
  title: string;
  description: string;
}

function AccessPage({ code, title, description }: AccessPageProps) {
  const role = currentRole();
  return (
    <div className="centered-page">
      <Card className="centered-card">
        <Card.Body>
          <p className="access-code">{code}</p>
          <h1>{title}</h1>
          <p className="lead">{description}</p>
          <Link className="btn btn-primary" to={role ? ROLE_HOME[role] : "/login"}>
            {role ? "В свой раздел" : "На страницу входа"}
          </Link>
        </Card.Body>
      </Card>
    </div>
  );
}

export function ForbiddenPage() {
  return (
    <AccessPage
      code="403"
      title="Нет доступа"
      description="Эта страница доступна другой роли. Вернитесь в свой раздел — там только то, что разрешено."
    />
  );
}

export function NotFoundPage() {
  return (
    <AccessPage
      code="404"
      title="Страница не найдена"
      description="Адрес набран с ошибкой или страница ещё не появилась в этой версии стенда."
    />
  );
}
