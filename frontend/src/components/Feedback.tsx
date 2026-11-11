import { Alert, Button } from "react-bootstrap";
import { Link } from "react-router-dom";
import { type ApiProblem } from "../api/errors";
import { login } from "../auth/keycloak";

interface ErrorPanelProps {
  problem: ApiProblem;
  onRetry?: () => void;
}

export function ErrorPanel({ problem, onRetry }: ErrorPanelProps) {
  if (problem.status === 401) {
    return (
      <Alert variant="warning" className="my-3">
        <Alert.Heading>Сессия истекла</Alert.Heading>
        <p className="mb-3">{problem.detail ?? "Войдите снова, чтобы продолжить."}</p>
        <Button variant="primary" onClick={() => void login()}>
          Войти снова
        </Button>
      </Alert>
    );
  }

  return (
    <Alert variant="danger" className="my-3">
      <Alert.Heading>{problem.title}</Alert.Heading>
      {problem.detail ? <p className="mb-3">{problem.detail}</p> : null}
      <div className="d-flex gap-2">
        {onRetry && problem.status >= 500 ? (
          <Button variant="outline-danger" onClick={onRetry}>
            Повторить
          </Button>
        ) : null}
        <Link className="btn btn-outline-secondary" to="/">
          На главную
        </Link>
      </div>
    </Alert>
  );
}

export function LoadingBlock({ label = "Загружаем данные…" }: { label?: string }) {
  return (
    <div className="loading-block" role="status" aria-label={label}>
      <span className="skeleton-line skeleton-line--short" />
      <span className="skeleton-line" />
      <span className="skeleton-line skeleton-line--medium" />
      <span className="visually-hidden">{label}</span>
    </div>
  );
}
