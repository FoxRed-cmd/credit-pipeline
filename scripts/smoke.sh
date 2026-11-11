#!/usr/bin/env bash
# Дымовая проверка поднятого стенда: Keycloak, JWT, /me, Swagger, MinIO и Mailpit.
set -euo pipefail

API="http://localhost:8080"
KEYCLOAK="http://localhost:8081"
REALM="$KEYCLOAK/realms/credit-pipeline"

check() {
  printf '  %-38s ' "$1"
}

python_check() {
  python3 -c "$1" "${@:2}"
}

check "Keycloak realm"
curl -fsS "$REALM" >/dev/null
echo "ok"

check "Токен client1 (password grant)"
TOKEN_JSON=$(
  curl -fsS -d grant_type=password \
    -d client_id=credit-pipeline-frontend \
    -d username=client1 \
    -d password=demo1234 \
    "$REALM/protocol/openid-connect/token"
)
TOKEN=$(python_check 'import json,sys; print(json.load(sys.stdin)["access_token"])' <<<"$TOKEN_JSON")
python_check '
import base64, json, sys
payload = sys.argv[1].split(".")[1]
payload += "=" * (-len(payload) % 4)
claims = json.loads(base64.urlsafe_b64decode(payload))
assert claims["iss"] == "http://localhost:8081/realms/credit-pipeline", claims
assert claims["email"] == "client1@example.com", claims
assert claims["realm_access"]["roles"] == ["CLIENT"], claims
' "$TOKEN"
echo "ok"

check "GET /api/v1/me с токеном"
ME=$(curl -fsS -H "Authorization: Bearer $TOKEN" "$API/api/v1/me")
python_check 'import json,sys; d=json.load(sys.stdin); assert d["email"]=="client1@example.com"; assert d["role"]=="CLIENT"' <<<"$ME"
echo "ok"

check "GET /api/v1/me без токена — 401"
STATUS=$(curl -s -o /dev/null -w '%{http_code}' "$API/api/v1/me")
[ "$STATUS" = "401" ]
echo "ok"

check "Redirect URI с query (?action=sign)"
LOCATION=$(
  curl -s -o /dev/null -D - \
    "$REALM/protocol/openid-connect/auth?client_id=credit-pipeline-frontend&response_type=code&scope=openid&redirect_uri=http%3A%2F%2Flocalhost%3A5173%2Fauth%2Fcallback%3Faction%3Dsign&code_challenge=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa&code_challenge_method=S256&state=smoke" |
    tr -d '\r' | awk 'tolower($1)=="location:" {print $2}'
)
if grep -qi 'invalid_redirect_uri' <<<"$LOCATION"; then
  echo "redirect_uri отклонён"
  exit 1
fi
echo "ok"

check "Swagger UI"
curl -fsS -o /dev/null -L "$API/swagger-ui.html"
echo "ok"

check "openapi.yaml отдаётся"
curl -fsS "$API/openapi.yaml" | grep -q '^openapi: 3.0.0'
echo "ok"

check "MinIO health"
curl -fsS -o /dev/null "http://localhost:9000/minio/health/live"
echo "ok"

check "MinIO console"
curl -fsS -o /dev/null "http://localhost:9001/"
echo "ok"

check "Mailpit API"
curl -fsS -o /dev/null "http://localhost:8025/api/v1/info"
echo "ok"

check "Frontend"
curl -fsS -o /dev/null "http://localhost:5173/"
echo "ok"

echo "Дымовая проверка пройдена."
