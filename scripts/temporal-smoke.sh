#!/usr/bin/env bash
# Смоук конвейера на реальном стенде (тикет 23): submit → 202, воркфлоу проверяет пакет и
# ждёт документы, backend перезапускается, загрузка документов будит воркфлоу сигналом
# documentsUploaded, авторешение завершает процесс. Требует `./run.sh up` и демо-клиента
# Keycloak. Приложение создаётся с нагрузкой, которую политика отклоняет автоматически,
# поэтому воркфлоу доходит до терминального REJECTED, а не остаётся в UNDER_REVIEW.
set -euo pipefail

cd "$(dirname "$0")/.."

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
}

detect_compose

API="${API:-http://localhost:8080}"
REALM="${KEYCLOAK_URL:-http://localhost:8081}/realms/credit-pipeline"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

token_for() {
  curl -fsS -d grant_type=password \
    -d client_id=credit-pipeline-cli \
    -d username="$1" \
    -d password=demo1234 \
    "$REALM/protocol/openid-connect/token"
}

TOKEN=$(token_for client1 | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')
AUTH=(-H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json")
AUTH_ONLY=(-H "Authorization: Bearer $TOKEN")

json_field() {
  python3 -c 'import json,sys; print(json.load(sys.stdin)[sys.argv[1]])' "$1"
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

app_status() {
  curl -fsS "${AUTH[@]}" "$API/api/v1/applications/$1" | json_field status
}

wait_app_status() {
  local id="$1" expected="$2"
  for _ in $(seq 1 120); do
    if [ "$(app_status "$id")" = "$expected" ]; then
      return 0
    fi
    sleep 1
  done
  echo "заявка $id не дошла до $expected, сейчас $(app_status "$id")" >&2
  return 1
}

workflow_status() {
  "${COMPOSE[@]}" exec -T temporal temporal workflow describe \
    --address 127.0.0.1:7233 \
    --namespace default \
    --workflow-id "application-$1" \
    --output json 2>/dev/null \
    | python3 -c 'import json,sys; status = json.load(sys.stdin)["workflowExecutionInfo"]["status"]; print(status.rsplit("_", 1)[-1].lower())' \
    || true
}

wait_workflow_status() {
  local id="$1" expected="$2"
  for _ in $(seq 1 120); do
    if [ "$(workflow_status "$id")" = "$expected" ]; then
      return 0
    fi
    sleep 1
  done
  echo "воркфлоу application-$id не дошёл до $expected" >&2
  return 1
}

upload() {
  curl -fsS -o /dev/null -X POST "${AUTH_ONLY[@]}" \
    -F "docType=$1" \
    -F "file=@$TMP/$2;type=application/pdf" \
    "$API/api/v1/applications/$ID/documents"
}

printf '%%PDF-1.7\nсмоук %s\n' "passport" >"$TMP/passport.pdf"
printf '%%PDF-1.7\nсмоук %s\n' "income" >"$TMP/income.pdf"
printf '%%PDF-1.7\nсмоук %s\n' "employment" >"$TMP/employment.pdf"

echo "==> Профиль клиента и заявка"
PASSPORT=$(printf '%06d' $((RANDOM % 1000000)))
curl -fsS -o /dev/null -X PUT "${AUTH[@]}" "$API/api/v1/me/profile" -d "{
  \"lastName\": \"Блинов\",
  \"firstName\": \"Кирилл\",
  \"middleName\": \"Дмитриевич\",
  \"birthDate\": \"1998-04-12\",
  \"phone\": \"+79001234567\",
  \"passportSeries\": \"1234\",
  \"passportNumber\": \"$PASSPORT\"
}"

ID=$(curl -fsS -X POST "${AUTH[@]}" "$API/api/v1/applications" -d '{
  "amount": 5000000.00,
  "termMonths": 84,
  "purpose": "Смоук Temporal"
}' | json_field id)
echo "    application-$ID"

curl -fsS -o /dev/null -X PUT "${AUTH[@]}" "$API/api/v1/applications/$ID/profile" -d '{
  "monthlyIncome": 10000.00,
  "incomeConfirmation": "DECLARED",
  "employmentType": "SELF_EMPLOYED",
  "employmentStartDate": "2024-01-01",
  "existingMonthlyPayments": 0
}'

echo "==> submit отвечает 202, воркфлоу проверяет пакет и ждёт документы"
SUBMIT_STATUS=$(curl -fsS -o "$TMP/submit.json" -w '%{http_code}' -X POST "${AUTH[@]}" \
  "$API/api/v1/applications/$ID/submit")
[ "$SUBMIT_STATUS" = "202" ]
[ "$(json_field status <"$TMP/submit.json")" = "SUBMITTED" ]
wait_app_status "$ID" NEEDS_DOCUMENTS
wait_workflow_status "$ID" running
echo "    $ID: NEEDS_DOCUMENTS, воркфлоу Running"

echo "==> Рестарт backend: воркфлоу переживает потерю воркера"
./run.sh restart backend >/dev/null
wait_backend
wait_app_status "$ID" NEEDS_DOCUMENTS
wait_workflow_status "$ID" running
echo "    после рестарта: NEEDS_DOCUMENTS, воркфлоу Running"

echo "==> Загрузка документов будит воркфлоу сигналом documentsUploaded"
upload PASSPORT passport.pdf
upload INCOME_PROOF income.pdf
upload EMPLOYMENT_PROOF employment.pdf

wait_app_status "$ID" REJECTED
wait_workflow_status "$ID" completed
echo "    $ID: REJECTED, воркфлоу Completed"

echo "Смоук конвейера на Temporal пройден."
