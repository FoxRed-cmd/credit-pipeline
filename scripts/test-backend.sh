#!/usr/bin/env bash
# Запуск backend-сборки с Testcontainers.
# В CI и при установленном Docker ничего настраивать не нужно; для rootless Podman
# скрипт сам подставляет сокет, если он уже поднят (systemctl --user start podman.socket).
set -euo pipefail

cd "$(dirname "$0")/.."

if [ -z "${DOCKER_HOST:-}" ] && ! command -v docker >/dev/null 2>&1; then
  PODMAN_SOCKET="${XDG_RUNTIME_DIR:-/run/user/$(id -u)}/podman/podman.sock"
  if [ -S "$PODMAN_SOCKET" ]; then
    export DOCKER_HOST="unix://$PODMAN_SOCKET"
    export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE="$PODMAN_SOCKET"
    export TESTCONTAINERS_RYUK_DISABLED=true
  else
    echo "Docker не найден, сокет Podman не поднят." >&2
    echo "Запустите: systemctl --user start podman.socket" >&2
  fi
fi

exec ./backend/mvnw -B -f backend/pom.xml "$@"
