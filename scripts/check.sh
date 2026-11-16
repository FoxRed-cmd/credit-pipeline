#!/usr/bin/env bash
# Полный набор проверок: контракт, стиль Java, линтеры фронтенда, тесты и границы модулей.
set -euo pipefail

cd "$(dirname "$0")/.."

echo "==> Линтеры и форматирование"
npm run lint

echo "==> Контракт TypeSpec"
npm --prefix api run spec:check

echo "==> Тесты фронтенда"
npm --prefix frontend run test

echo "==> Java: Spotless, тесты и ArchUnit (Testcontainers)"
./scripts/test-backend.sh -B verify

echo "Все проверки пройдены."
