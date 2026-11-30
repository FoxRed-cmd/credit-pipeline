#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

PROJECT_NAME="${COMPOSE_PROJECT_NAME:-credit-pipeline}"

detect_compose() {
  if command -v docker >/dev/null 2>&1 && docker compose version >/dev/null 2>&1; then
    COMPOSE=(docker compose)
  elif command -v podman-compose >/dev/null 2>&1; then
    COMPOSE=(podman-compose)
  elif command -v podman >/dev/null 2>&1 && podman compose version >/dev/null 2>&1; then
    COMPOSE=(podman compose)
  else
    echo "Не найден docker compose или podman-compose." >&2
    exit 1
  fi
  COMPOSE+=(-p "$PROJECT_NAME")

  # Том Keycloak удаляем напрямую: podman-compose не умеет `rm` контейнера.
  case "${COMPOSE[0]}" in
    docker) RUNTIME=docker ;;
    *) RUNTIME=podman ;;
  esac
}

detect_compose

# Compose подставляет значения из .env; при первом запуске создаём его из шаблона.
ensure_env() {
  if [ ! -f .env ]; then
    cp .env.example .env
    chmod 600 .env
    echo "Создан .env из .env.example с демонстрационными значениями."
    echo "Перед публикацией стенда замените в нём пароли."
  fi
}

ensure_env

wait_http() {
  local name="$1" url="$2" attempts="${3:-150}"
  printf '  %-22s ' "$name"
  for ((i = 1; i <= attempts; i++)); do
    if curl -fsS --max-time 3 -o /dev/null "$url" 2>/dev/null; then
      echo "готово"
      return 0
    fi
    sleep 2
  done
  echo "не дождались ($url)"
  return 1
}

wait_tcp() {
  local name="$1" host="$2" port="$3" attempts="${4:-150}"
  printf '  %-22s ' "$name"
  for ((i = 1; i <= attempts; i++)); do
    if (exec 3<>"/dev/tcp/$host/$port") 2>/dev/null; then
      echo "готово"
      return 0
    fi
    sleep 2
  done
  echo "не дождались ($host:$port)"
  return 1
}

wait_temporal() {
  local attempts="${1:-150}"
  printf '  %-22s ' "Temporal Server"
  for ((i = 1; i <= attempts; i++)); do
    # TCP-порта мало: на старте сервер уже слушает, но кластер ещё не готов принимать
    # воркфлоу. Поэтому спрашиваем health у самого сервера через его CLI в контейнере.
    if "${COMPOSE[@]}" exec -T temporal temporal operator cluster health \
      --address 127.0.0.1:7233 >/dev/null 2>&1; then
      echo "готово"
      return 0
    fi
    sleep 2
  done
  echo "не дождались (cluster health)"
  return 1
}

up() {
  echo "Собираю и поднимаю стенд…"
  "${COMPOSE[@]}" up -d --build

  echo "Жду готовности сервисов:"
  wait_tcp "PostgreSQL" 127.0.0.1 5432
  wait_temporal
  wait_http "Temporal UI" "http://localhost:8082/"
  wait_http "Keycloak" "http://localhost:8081/realms/credit-pipeline"
  wait_http "MinIO" "http://localhost:9000/minio/health/live"
  wait_http "Mailpit" "http://localhost:8025/api/v1/info"
  wait_http "Backend" "http://localhost:8080/actuator/health"
  wait_http "Frontend" "http://localhost:5173/"

  cat <<'EOF'

Стенд готов:
  Frontend          http://localhost:5173
  Swagger UI        http://localhost:8080/swagger-ui.html
  Temporal UI       http://localhost:8082
  Temporal gRPC     localhost:7233
  Keycloak          http://localhost:8081/admin  (логин/пароль — в .env)
  MinIO Console     http://localhost:9001       (логин/пароль — в .env)
  Mailpit           http://localhost:8025

Демо-пользователи (пароль demo1234):
  admin@example.com     ADMIN
  officer1@example.com  OFFICER
  officer2@example.com  OFFICER
  client1@example.com   CLIENT
  client2@example.com   CLIENT
  client3@example.com   CLIENT

Остановить: ./run.sh down        Логи: ./run.sh logs
Сбросить Keycloak: ./run.sh reset-keycloak
EOF
}

# Возвращает Keycloak к seed-состоянию из realm-export.json. Том с данными удаляется,
# поэтому зарегистрированные пользователи и смены почты пропадут.
reset_keycloak() {
  echo "Сбрасываю Keycloak: realm будет импортирован заново, локальные пользователи Keycloak"
  echo "и смены почты пропадут. Профили и заявки в PostgreSQL останутся."
  "${COMPOSE[@]}" down
  "${RUNTIME}" volume rm -f "${PROJECT_NAME}_keycloak-data" >/dev/null 2>&1 || true
  up
}

down() {
  "${COMPOSE[@]}" down "$@"
}

logs() {
  "${COMPOSE[@]}" logs -f --tail=200 "$@"
}

status() {
  "${COMPOSE[@]}" ps
}

restart() {
  "${COMPOSE[@]}" restart "$@"
}

case "${1:-up}" in
  up) up ;;
  reset-keycloak) reset_keycloak ;;
  down) shift; down "$@" ;;
  restart) shift; restart "$@" ;;
  logs) shift; logs "$@" ;;
  ps | status) status ;;
  *)
    echo "Использование: ./run.sh [up|down|restart|logs|ps|reset-keycloak]" >&2
    exit 2
    ;;
esac
