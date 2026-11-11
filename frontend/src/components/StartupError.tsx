export function StartupError({ message }: { message: string }) {
  return (
    <div className="centered-page">
      <div className="centered-card card">
        <div className="card-body">
          <p className="access-code">Keycloak</p>
          <h1>Не удалось подключиться</h1>
          <p className="lead">
            Сервер входа недоступен. Проверьте, что стенд поднят, и повторите попытку.
          </p>
          <p className="text-muted small">{message}</p>
          <button className="btn btn-primary" onClick={() => window.location.reload()}>
            Повторить
          </button>
        </div>
      </div>
    </div>
  );
}
