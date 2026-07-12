# Secured Workflow API Reference Architecture

Reference architecture for BPMN-backed REST services with Quarkus, Keycloak, PostgreSQL and the embedded CIB Seven workflow engine.

The project shows how a stateless Java service can accept authenticated JSON requests, turn them into durable BPMN process instances, and keep the local developer setup reproducible.

## Why this project

Many process-driven services start as plain REST APIs and later need workflow state, retries, auditability and clear handover points to background processing. This repository demonstrates the first production-shaped slice of that pattern:

- A protected REST endpoint receives business input.
- Keycloak validates the caller via Bearer JWT.
- The API starts a BPMN process with a business key and request reference.
- CIB Seven persists runtime and history state in PostgreSQL.
- The local stack can be started, tested and demonstrated without manual infrastructure setup.

## Architecture at a glance

```mermaid
flowchart LR
    Client["Client or script"] -->|Bearer JWT + JSON| API["Quarkus REST API"]
    API -->|Validate token| Keycloak["Keycloak realm"]
    API -->|Start process by key| Engine["Embedded CIB Seven engine"]
    Engine -->|Runtime and history tables| Postgres["PostgreSQL schema cibseven"]
    Engine -->|Execute service task| Delegate["CDI JavaDelegate"]
    API -->|202 Accepted| Client
```

## What I built

- Quarkus 3 / Java 21 REST API with a focused `POST /api/process/start` endpoint.
- Stateless endpoint protection with Keycloak/OIDC.
- Embedded CIB Seven engine deployment for `src/main/resources/processes/demo-process.bpmn`.
- Process start with business key, request reference and serialized payload variables.
- PostgreSQL-backed engine persistence with a dedicated `cibseven` schema.
- Local Keycloak realm import for repeatable authentication setup.
- Unit and Quarkus integration tests covering authorization, validation and process start behavior.
- GitHub Actions build running the Gradle test suite.
- A local demo script that starts the stack, creates a test user, gets a token and calls the API.

## Tradeoffs and MVP limits

- The API intentionally has no UI and no generic CRUD layer.
- The local Keycloak client allows Direct Access Grants only to keep the demo script simple.
- The demo process contains one service task; it proves the integration path rather than a full domain workflow.
- Application-specific tables and schema migrations are not included yet.
- The payload is persisted as a JSON string process variable. That keeps the first version robust and leaves room for later JSON Schema or Bean Validation.

## Run the demo in 3 steps

Prerequisites: Docker, curl and jq.

```bash
./scripts/demo.sh
```

The script starts Docker Compose, creates or updates a local Keycloak user, requests a token and sends a process-start request. A successful call returns `202 Accepted` with a generated `processInstanceId`.

To stop the local stack:

```bash
docker compose down
```

To remove local database state:

```bash
docker compose down -v
```

## Build and test

```bash
./gradlew clean test
```

The test suite covers:

- `401 Unauthorized` for protected API access without a token.
- `400 Bad Request` when the required `payload` field is missing.
- Successful authenticated process start through the Quarkus endpoint.
- Service-level mapping of business key, request reference, payload and caller identity into CIB Seven variables.

## Local services

```bash
export POSTGRES_PASSWORD='<local-db-password>'
export KEYCLOAK_ADMIN_PASSWORD='<local-keycloak-admin-password>'
docker compose up --build
```

Service URLs:

- App: `http://localhost:8080`
- Health: `http://localhost:8080/q/health`
- Public ping: `http://localhost:8080/public/ping`
- Keycloak Admin Console: `http://localhost:8180`
- PostgreSQL: `localhost:5432`

## Protected endpoint

`POST /api/process/start`

Request:

```json
{
  "businessKey": "order-4711",
  "requestReference": "req-2026-0001",
  "payload": {
    "customerId": "c-123",
    "amount": 42.5,
    "currency": "EUR"
  }
}
```

Response:

```json
{
  "processInstanceId": "generated-engine-id",
  "processDefinitionKey": "demo-process",
  "businessKey": "order-4711",
  "requestReference": "req-2026-0001",
  "status": "ACCEPTED"
}
```

The API responds with `202 Accepted`. The BPMN process then continues through the CIB Seven job executor because the start event is configured with `camunda:asyncBefore="true"`.

## Manual token-based call

If you do not use `scripts/demo.sh`, create a test user in the local Keycloak realm and request a token:

```bash
export KEYCLOAK_URL='http://localhost:8180'
export KEYCLOAK_REALM='workflow'
export KEYCLOAK_CLIENT_ID='workflow-api'
export KEYCLOAK_TEST_USER='<test-user>'
export KEYCLOAK_TEST_PASSWORD='<test-user-password>'

export ACCESS_TOKEN="$(
  curl -fsS -X POST "$KEYCLOAK_URL/realms/$KEYCLOAK_REALM/protocol/openid-connect/token" \
    -H 'Content-Type: application/x-www-form-urlencoded' \
    --data-urlencode 'grant_type=password' \
    --data-urlencode "client_id=$KEYCLOAK_CLIENT_ID" \
    --data-urlencode "username=$KEYCLOAK_TEST_USER" \
    --data-urlencode "password=$KEYCLOAK_TEST_PASSWORD" \
  | jq -r '.access_token'
)"
```

Start a process:

```bash
curl -i -X POST 'http://localhost:8080/api/process/start' \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
    "businessKey": "order-4711",
    "requestReference": "req-2026-0001",
    "payload": {
      "customerId": "c-123",
      "amount": 42.5,
      "currency": "EUR"
    }
  }'
```

Without a valid Bearer token, Quarkus rejects `/api/*` with `401 Unauthorized` or `403 Forbidden`.

## Configuration

| Variable | Purpose | Default |
| --- | --- | --- |
| `POSTGRES_DB` | PostgreSQL database | `workflow` |
| `POSTGRES_USER` | PostgreSQL user | `workflow` |
| `POSTGRES_PASSWORD` | PostgreSQL password | required |
| `POSTGRES_PORT` | Host port for PostgreSQL | `5432` |
| `KEYCLOAK_ADMIN_USERNAME` | Local Keycloak admin | `admin` |
| `KEYCLOAK_ADMIN_PASSWORD` | Local Keycloak admin password | required |
| `KEYCLOAK_REALM` | Expected realm | `workflow` |
| `KEYCLOAK_CLIENT_ID` | Expected OIDC client | `workflow-api` |
| `KEYCLOAK_PORT` | Host port for Keycloak | `8180` |
| `APP_PORT` | Host port for the app | `8080` |
| `DB_JDBC_URL` | JDBC URL for the app | local or Compose-internal |
| `DB_USERNAME` | Database user for the app | `workflow` |
| `DB_PASSWORD` | Database password for the app | from `POSTGRES_PASSWORD` |
| `OIDC_AUTH_SERVER_URL` | OIDC discovery/JWKS URL | `http://localhost:8180/realms/workflow` locally |
| `OIDC_TOKEN_ISSUER` | Expected `iss` claim | `http://localhost:8180/realms/workflow` |
| `OIDC_CLIENT_ID` | Expected audience/client config | `workflow-api` |
| `CIBSEVEN_DATABASE_SCHEMA_UPDATE` | Auto-update engine schema | `true` |
| `CIBSEVEN_HISTORY_LEVEL` | Engine history level | `full` |

No production secrets are stored in this repository. Production deployments should load secrets from a secret-management system, Kubernetes Secrets or an equivalent platform mechanism.

## Keycloak setup

Docker Compose imports `src/main/docker/keycloak/realm/workflow-realm.json`.

Imported configuration:

- Realm: `workflow`
- Client: `workflow-api`
- Client type: public client
- Direct Access Grants: enabled for local tests
- Token issuer: `http://localhost:8180/realms/workflow`

The committed realm does not contain a user password. `scripts/demo.sh` creates or updates a local test user at runtime.

In production-shaped environments, Direct Access Grants should be disabled, HTTPS should be enforced, redirect URIs should be narrowed and roles/scopes should be modeled explicitly.

## BPMN and process variables

The process definition is stored in `src/main/resources/processes/demo-process.bpmn`. It sets `camunda:historyTimeToLive="30"` because CIB Seven expects a history TTL when history cleanup is active.

Variables set at process start:

- `requestReference`
- `businessKey`
- `payloadJson`
- `submittedAt`
- `submittedBy`

## Versions

- Java 21
- Quarkus 3.27.2
- CIB Seven Quarkus Extension 2.1.0
- Keycloak 26.6.1
- PostgreSQL 17

CIB Seven 2.1.x is intended for Quarkus 3.27.x according to the CIB Seven version compatibility documentation.

## Next improvements

- Add role or scope checks to `/api/process/start`.
- Add JSON Schema or Bean Validation for the business payload.
- Add Flyway or Liquibase once application-owned tables exist.
- Add observability with structured correlation IDs, metrics and traces.
- Add an end-to-end GIF or screenshot for the README.

## References

- CIB Seven Quarkus Integration: https://docs.cibseven.org/manual/latest/user-guide/quarkus-integration/
- CIB Seven Quarkus Version Compatibility: https://docs.cibseven.org/manual/2.1/user-guide/quarkus-integration/version-compatibility/
- Keycloak Docker Getting Started: https://www.keycloak.org/getting-started/getting-started-docker
