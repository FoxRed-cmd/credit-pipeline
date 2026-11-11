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
token_for() {
  curl -fsS -d grant_type=password \
    -d client_id=credit-pipeline-cli \
    -d username="$1" \
    -d password=demo1234 \
    "$REALM/protocol/openid-connect/token"
}
TOKEN_JSON=$(token_for client1)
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
python_check 'import json,sys; d=json.load(sys.stdin); assert d["email"]=="client1@example.com"; assert d["role"]=="CLIENT"; assert d["id"] > 0' <<<"$ME"
echo "ok"

check "PUT /api/v1/me/profile (client1)"
PROFILE=$(curl -fsS -X PUT -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"lastName":"Блинов","firstName":"Кирилл","middleName":"Дмитриевич","birthDate":"1998-04-12","phone":"+79001234567","passportSeries":"1234","passportNumber":"123456"}' \
  "$API/api/v1/me/profile")
python_check 'import json,sys; d=json.load(sys.stdin); assert d["lastName"]=="Блинов"; assert d["phone"]=="+79001234567"' <<<"$PROFILE"
echo "ok"

check "GET /api/v1/me возвращает профиль"
ME=$(curl -fsS -H "Authorization: Bearer $TOKEN" "$API/api/v1/me")
python_check 'import json,sys; d=json.load(sys.stdin); assert d["clientProfile"]["lastName"]=="Блинов"' <<<"$ME"
echo "ok"

check "PUT /api/v1/me/profile офицером — 403"
OFFICER_TOKEN_JSON=$(token_for officer1)
OFFICER_TOKEN=$(python_check 'import json,sys; print(json.load(sys.stdin)["access_token"])' <<<"$OFFICER_TOKEN_JSON")
STATUS=$(curl -s -o /dev/null -w '%{http_code}' -X PUT -H "Authorization: Bearer $OFFICER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"lastName":"Тест","firstName":"Тест","birthDate":"1998-04-12","phone":"+79001234567","passportSeries":"0000","passportNumber":"000000"}' \
  "$API/api/v1/me/profile")
[ "$STATUS" = "403" ]
echo "ok"

check "GET /api/v1/me без токена — 401"
STATUS=$(curl -s -o /dev/null -w '%{http_code}' "$API/api/v1/me")
[ "$STATUS" = "401" ]
echo "ok"

check "Redirect URI с query (?action=sign)"
VALID=$(
  curl -s -w '\n%{http_code}' -G "$REALM/protocol/openid-connect/auth" \
    --data-urlencode "client_id=credit-pipeline-frontend" \
    --data-urlencode "response_type=code" \
    --data-urlencode "scope=openid" \
    --data-urlencode "redirect_uri=http://localhost:5173/auth/callback?action=sign" \
    --data-urlencode "code_challenge=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa" \
    --data-urlencode "code_challenge_method=S256" \
    --data-urlencode "state=smoke"
)
VALID_CODE=${VALID##*$'\n'}
if [ "$VALID_CODE" != "200" ] || grep -qi 'invalid_redirect_uri\|Invalid parameter: redirect_uri' <<<"$VALID"; then
  echo "redirect_uri отклонён (HTTP $VALID_CODE)"
  exit 1
fi

INVALID=$(
  curl -s -w '\n%{http_code}' -G "$REALM/protocol/openid-connect/auth" \
    --data-urlencode "client_id=credit-pipeline-frontend" \
    --data-urlencode "response_type=code" \
    --data-urlencode "scope=openid" \
    --data-urlencode "redirect_uri=http://evil.example/auth/callback" \
    --data-urlencode "code_challenge=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa" \
    --data-urlencode "code_challenge_method=S256" \
    --data-urlencode "state=smoke"
)
if ! grep -qi 'invalid_redirect_uri\|Invalid parameter: redirect_uri' <<<"$INVALID"; then
  echo "негативная проверка redirect_uri не сработала"
  exit 1
fi
echo "ok"

check "Swagger UI"
curl -fsS -o /dev/null -L "$API/swagger-ui.html"
echo "ok"

check "openapi.yaml отдаётся"
[ "$(curl -fsS "$API/openapi.yaml" | sed -n '1p')" = "openapi: 3.0.0" ]
echo "ok"

check "MinIO health"
curl -fsS -o /dev/null "http://localhost:9000/minio/health/live"
echo "ok"

check "MinIO console"
curl -fsS -o /dev/null "http://localhost:9001/"
echo "ok"

check "Бакет documents существует (403 = закрыт)"
[ "$(curl -s -o /dev/null -w '%{http_code}' http://localhost:9000/documents/)" = "403" ]
echo "ok"

check "Mailpit API"
curl -fsS -o /dev/null "http://localhost:8025/api/v1/info"
echo "ok"

check "Frontend"
curl -fsS -o /dev/null "http://localhost:5173/"
echo "ok"

echo "Дымовая проверка пройдена."
