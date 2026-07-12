#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

command -v curl >/dev/null || { echo "curl is required" >&2; exit 1; }
command -v jq >/dev/null || { echo "jq is required" >&2; exit 1; }
command -v docker >/dev/null || { echo "docker is required" >&2; exit 1; }

export POSTGRES_PASSWORD="${POSTGRES_PASSWORD:-workflow-dev}"
export KEYCLOAK_ADMIN_USERNAME="${KEYCLOAK_ADMIN_USERNAME:-admin}"
export KEYCLOAK_ADMIN_PASSWORD="${KEYCLOAK_ADMIN_PASSWORD:-admin-dev}"
export KEYCLOAK_REALM="${KEYCLOAK_REALM:-workflow}"
export KEYCLOAK_CLIENT_ID="${KEYCLOAK_CLIENT_ID:-workflow-api}"
export KEYCLOAK_TEST_USER="${KEYCLOAK_TEST_USER:-demo-user}"
export KEYCLOAK_TEST_PASSWORD="${KEYCLOAK_TEST_PASSWORD:-demo-password}"
export APP_URL="${APP_URL:-http://localhost:8080}"
export KEYCLOAK_URL="${KEYCLOAK_URL:-http://localhost:8180}"

docker compose up --build -d

wait_for_url() {
  local url="$1"
  local label="$2"

  for _ in $(seq 1 90); do
    if curl -fsS "$url" >/dev/null; then
      return 0
    fi
    sleep 2
  done

  echo "Timed out waiting for $label at $url" >&2
  exit 1
}

wait_for_url "$APP_URL/q/health" "Quarkus health"
wait_for_url "$KEYCLOAK_URL/realms/$KEYCLOAK_REALM/.well-known/openid-configuration" "Keycloak realm"

ADMIN_TOKEN="$(
  curl -fsS -X POST "$KEYCLOAK_URL/realms/master/protocol/openid-connect/token" \
    -H 'Content-Type: application/x-www-form-urlencoded' \
    --data-urlencode 'grant_type=password' \
    --data-urlencode 'client_id=admin-cli' \
    --data-urlencode "username=$KEYCLOAK_ADMIN_USERNAME" \
    --data-urlencode "password=$KEYCLOAK_ADMIN_PASSWORD" \
  | jq -r '.access_token'
)"

USER_ID="$(
  curl -fsS "$KEYCLOAK_URL/admin/realms/$KEYCLOAK_REALM/users?username=$KEYCLOAK_TEST_USER&exact=true" \
    -H "Authorization: Bearer $ADMIN_TOKEN" \
  | jq -r '.[0].id // empty'
)"

if [[ -z "$USER_ID" ]]; then
  curl -fsS -X POST "$KEYCLOAK_URL/admin/realms/$KEYCLOAK_REALM/users" \
    -H "Authorization: Bearer $ADMIN_TOKEN" \
    -H 'Content-Type: application/json' \
    -d "$(jq -n --arg username "$KEYCLOAK_TEST_USER" '{username: $username, enabled: true}')" >/dev/null

  USER_ID="$(
    curl -fsS "$KEYCLOAK_URL/admin/realms/$KEYCLOAK_REALM/users?username=$KEYCLOAK_TEST_USER&exact=true" \
      -H "Authorization: Bearer $ADMIN_TOKEN" \
    | jq -r '.[0].id'
  )"
fi

curl -fsS -X PUT "$KEYCLOAK_URL/admin/realms/$KEYCLOAK_REALM/users/$USER_ID/reset-password" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H 'Content-Type: application/json' \
  -d "$(jq -n --arg value "$KEYCLOAK_TEST_PASSWORD" '{type: "password", value: $value, temporary: false}')" >/dev/null

ACCESS_TOKEN="$(
  curl -fsS -X POST "$KEYCLOAK_URL/realms/$KEYCLOAK_REALM/protocol/openid-connect/token" \
    -H 'Content-Type: application/x-www-form-urlencoded' \
    --data-urlencode 'grant_type=password' \
    --data-urlencode "client_id=$KEYCLOAK_CLIENT_ID" \
    --data-urlencode "username=$KEYCLOAK_TEST_USER" \
    --data-urlencode "password=$KEYCLOAK_TEST_PASSWORD" \
  | jq -r '.access_token'
)"

curl -i -X POST "$APP_URL/api/process/start" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
    "businessKey": "order-demo-4711",
    "requestReference": "req-demo-2026-0001",
    "payload": {
      "customerId": "c-123",
      "amount": 42.5,
      "currency": "EUR"
    }
  }'
