#!/usr/bin/env bash
# Полный набор проверок: контракт, стиль Java, линтеры фронтенда, тесты и границы модулей.
set -euo pipefail

cd "$(dirname "$0")/.."

echo "==> Контракт TypeSpec"
npm --prefix api run lint
npm --prefix api run spec:check

echo "==> Java: Spotless, тесты, ArchUnit и Spring Modulith"
./backend/mvnw -B -f backend/pom.xml verify

echo "==> Frontend: ESLint и Prettier"
npm --prefix frontend run lint
npm --prefix frontend run format:check

echo "==> Общий Prettier"
npm run format:check

echo "Все проверки пройдены."
