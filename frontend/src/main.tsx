import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import "bootstrap/dist/css/bootstrap.min.css";
// Токены подключены ссылкой в index.html: скелетон первого рендера
// должен получить палитру до загрузки этого бандла.
import "./styles/design-system.css";
import "./styles/app.css";
import "./styles/bridge.css";
import App from "./App";
import { StartupError } from "./components/StartupError";
import { initKeycloak } from "./auth/keycloak";

const root = createRoot(document.getElementById("root")!);

async function bootstrap() {
  try {
    await initKeycloak();
    root.render(
      <StrictMode>
        <App />
      </StrictMode>,
    );
  } catch (error) {
    root.render(
      <StrictMode>
        <StartupError message={error instanceof Error ? error.message : "Неизвестная ошибка"} />
      </StrictMode>,
    );
  }
}

void bootstrap();
