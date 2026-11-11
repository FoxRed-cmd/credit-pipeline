const services = [
  {
    title: "Swagger UI",
    description: "Контракт API из TypeSpec: 28 методов, 7 групп.",
    href: "http://localhost:8080/swagger-ui.html",
  },
  {
    title: "Keycloak",
    description: "Realm credit-pipeline, роли CLIENT / OFFICER / ADMIN.",
    href: "http://localhost:8081/admin/",
  },
  {
    title: "MinIO",
    description: "Бакет documents для файлов заявок.",
    href: "http://localhost:9001/",
  },
  {
    title: "Mailpit",
    description: "Письма outbox: договор готов, документы запрошены.",
    href: "http://localhost:8025/",
  },
];

export default function App() {
  return (
    <main className="page">
      <header className="hero">
        <p className="eyebrow">ВИВТ · курсовая работа</p>
        <h1>Кредитный конвейер</h1>
        <p className="lead">
          Стенд поднят: PostgreSQL, Keycloak, MinIO, Mailpit, backend на Spring Boot и фронтенд на
          React. Контракт API собран из TypeSpec, Java-интерфейсы и TypeScript-клиент сгенерированы
          из <code>openapi.yaml</code>.
        </p>
      </header>

      <section className="status" aria-label="Состояние стенда">
        <span className="dot" aria-hidden="true" />
        <div>
          <strong>Инфраструктура готова</strong>
          <p>
            Вход, профиль клиента и экраны появятся в следующих задачах. Пока откройте Swagger UI,
            чтобы увидеть контракт.
          </p>
        </div>
      </section>

      <section className="services" aria-label="Сервисы стенда">
        {services.map((service) => (
          <a className="card" key={service.title} href={service.href}>
            <h2>{service.title}</h2>
            <p>{service.description}</p>
            <span className="arrow" aria-hidden="true">
              →
            </span>
          </a>
        ))}
      </section>

      <footer>
        <p>
          Backend: <code>:8080</code> · Frontend: <code>:5173</code> · Keycloak: <code>:8081</code>{" "}
          · PostgreSQL: <code>:5432</code> · MinIO: <code>:9000/9001</code> · Mailpit:{" "}
          <code>:8025</code>
        </p>
      </footer>
    </main>
  );
}
