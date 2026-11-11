#!/usr/bin/env bash
# Полный набор проверок: контракт, стиль Java, линтеры фронтенда, тесты и границы модулей.
set -euo pipefail

cd "$(dirname "$0")/.."

echo "==> Линтеры и форматирование"
npm run lint

echo "==> Контракт TypeSpec"
npm --prefix api run spec:check

echo "==> Java: Spotless, тесты, ArchUnit и Spring Modulith"
./backend/mvnw -B -f backend/pom.xml verify

echo "Все проверки пройдены."
