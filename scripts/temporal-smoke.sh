#!/usr/bin/env bash
# Смоук спайка 21 на реальном стенде: старт воркфлоу из REST-потока, сигнал, завершение и
# выживание после рестарта backend-контейнера. Требует поднятый `./run.sh up` (в compose
# включён APP_PIPELINE_SMOKE_ENABLED=true) и демо-пользователей Keycloak.
set -euo pipefail

cd "$(dirname "$0")/.."

API="${API:-http://localhost:8080}"
REALM="${KEYCLOAK_URL:-http://localhost:8081}/realms/credit-pipeline"

token_for() {
  curl -fsS -d grant_type=password \
    -d client_id=credit-pipeline-cli \
    -d username="$1" \
    -d password=demo1234 \
    "$REALM/protocol/openid-connect/token"
}

TOKEN=$(token_for client1 | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')
AUTH=(-H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json")

expect_state() {
  local expected="$1" allowed_outcome="${2:-}"
  python3 -c '
import json, sys
data = json.load(sys.stdin)
assert data["status"] == sys.argv[1], data
if sys.argv[2]:
    assert data["outcome"] == sys.argv[2], data
' "$expected" "$allowed_outcome"
}

start() {
  curl -fsS -X POST "${AUTH[@]}" "$API/api/v1/pipeline-smoke/$1" >/dev/null
}

sign() {
  curl -fsS -X POST -o /dev/null "${AUTH[@]}" "$API/api/v1/pipeline-smoke/$1/sign"
}

state() {
  curl -fsS "${AUTH[@]}" "$API/api/v1/pipeline-smoke/$1"
}

wait_backend() {
  for _ in $(seq 1 60); do
    if curl -fsS -o /dev/null "$API/actuator/health" 2>/dev/null; then
      return 0
    fi
    sleep 2
  done
  echo "backend не поднялся после рестарта" >&2
  return 1
}

BASE=$((900000 + $$ % 1000))
FIRST=$BASE
RESTARTED=$((BASE + 1))
WITH_START=$((BASE + 2))

echo "==> Старт application-$FIRST и сигнал"
start "$FIRST"
state "$FIRST" | expect_state RUNNING
sign "$FIRST"
state "$FIRST" | expect_state COMPLETED SIGNED

echo "==> Старт application-$RESTARTED, рестарт backend и сигнал"
start "$RESTARTED"
state "$RESTARTED" | expect_state RUNNING
./run.sh restart backend >/dev/null
wait_backend
state "$RESTARTED" | expect_state RUNNING
sign "$RESTARTED"
state "$RESTARTED" | expect_state COMPLETED SIGNED

echo "==> signal-with-start на отсутствующем application-$WITH_START"
curl -fsS -X POST "${AUTH[@]}" "$API/api/v1/pipeline-smoke/$WITH_START/signal-with-start" >/dev/null
state "$WITH_START" | expect_state COMPLETED SIGNED

echo "Смоук Temporal пройден."
