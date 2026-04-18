# Quarkus CIB Seven Starter

Minimaler Starter fuer einen stateless Java-21-REST-Service mit Quarkus, Keycloak-JWT-Validierung, PostgreSQL und eingebetteter CIB-Seven-Workflow-Engine.

Die API nimmt JSON-Daten entgegen, startet eine BPMN-Prozessinstanz asynchron und gibt direkt eine technische Antwort zurueck. Die Demo ist bewusst klein gehalten und als Vorlage fuer weitere prozessgetriebene Services gedacht.

## Architektur

- Quarkus REST API mit JSON.
- Stateless Security ueber Bearer JWTs aus Keycloak.
- Embedded CIB Seven Engine im selben JVM-Prozess wie die API.
- PostgreSQL als Persistenzbasis fuer die Engine.
- BPMN-Deployment beim Engine-Startup ueber `RepositoryService`.
- Prozessstart via `RuntimeService` mit Business-Key und einfachen Prozessvariablen.
- Demo-Prozess mit async Start Event, Service Task und End Event.
- Business-Logik im MVP als CDI-basierter embedded Delegate.

Die lokale PostgreSQL-Instanz nutzt eine Datenbank `workflow`. Die Engine-Tabellen liegen im Schema `cibseven`, das beim Containerstart erzeugt wird. Falls spaeter Anwendungstabellen ergaenzt werden, sollten diese in einem eigenen Schema wie `app` liegen.

Hinweis: Die CIB-Seven-Quarkus-Extension 2.1.0 nutzt fuer Engine-Einstellungen weiterhin den kompatiblen Konfigurationsprefix `quarkus.camunda.*`. Die Maven-Artefakte und Java-Packages sind dennoch `org.cibseven.*`.

## Versionen

- Java 21
- Quarkus 3.27.2
- CIB Seven Quarkus Extension 2.1.0
- Keycloak 26.6.1
- PostgreSQL 17

CIB Seven 2.1.x ist laut CIB-Seven-Dokumentation fuer Quarkus 3.27.x vorgesehen.

## Build

Mit lokal installiertem Gradle:

```bash
gradle clean build
```

Ohne lokales Gradle kann die App ueber Docker Compose gebaut werden:

```bash
export POSTGRES_PASSWORD='<local-db-password>'
export KEYCLOAK_ADMIN_PASSWORD='<local-keycloak-admin-password>'
docker compose build app
```

Die Platzhalter sind lokale Entwicklungswerte und sollten nicht committed werden.

## Lokaler Start

```bash
export POSTGRES_PASSWORD='<local-db-password>'
export KEYCLOAK_ADMIN_PASSWORD='<local-keycloak-admin-password>'
docker compose up --build
```

Danach:

- App: `http://localhost:8080`
- Health: `http://localhost:8080/q/health`
- Public Ping: `http://localhost:8080/public/ping`
- Keycloak Admin Console: `http://localhost:8180`
- PostgreSQL: `localhost:5432`

Stoppen:

```bash
docker compose down
```

Volumes loeschen:

```bash
docker compose down -v
```

## Environment Variables

| Variable | Zweck | Default im Projekt |
| --- | --- | --- |
| `POSTGRES_DB` | PostgreSQL-Datenbank | `workflow` |
| `POSTGRES_USER` | PostgreSQL-User | `workflow` |
| `POSTGRES_PASSWORD` | PostgreSQL-Passwort | erforderlich |
| `POSTGRES_PORT` | Host-Port fuer PostgreSQL | `5432` |
| `KEYCLOAK_ADMIN_USERNAME` | lokaler Keycloak-Admin | `admin` |
| `KEYCLOAK_ADMIN_PASSWORD` | lokales Keycloak-Admin-Passwort | erforderlich |
| `KEYCLOAK_REALM` | erwarteter Realm | `workflow` |
| `KEYCLOAK_CLIENT_ID` | erwarteter OIDC Client | `workflow-api` |
| `KEYCLOAK_PORT` | Host-Port fuer Keycloak | `8180` |
| `APP_PORT` | Host-Port fuer die App | `8080` |
| `DB_JDBC_URL` | JDBC URL fuer die App | lokal oder Compose-intern |
| `DB_USERNAME` | DB-User der App | `workflow` |
| `DB_PASSWORD` | DB-Passwort der App | aus `POSTGRES_PASSWORD` |
| `OIDC_AUTH_SERVER_URL` | URL zur OIDC Discovery/JWKS-Abfrage | `http://localhost:8180/realms/workflow` lokal |
| `OIDC_TOKEN_ISSUER` | erwarteter `iss` Claim im JWT | `http://localhost:8180/realms/workflow` |
| `OIDC_CLIENT_ID` | erwartete Audience/Client-Konfiguration | `workflow-api` |
| `CIBSEVEN_DATABASE_SCHEMA_UPDATE` | Engine-Schema automatisch aktualisieren | `true` |
| `CIBSEVEN_HISTORY_LEVEL` | History-Level der Engine | `full` |

Es werden keine produktiven Secrets im Repository abgelegt. Fuer produktive Setups sollten Secrets aus einer Secret-Management-Loesung, Kubernetes Secrets oder vergleichbaren Mechanismen kommen.

## Keycloak-Konfiguration

Die Compose-Datei importiert fuer lokale Entwicklung einen Realm ohne User und ohne Secrets aus `src/main/docker/keycloak/realm/workflow-realm.json`.

Importiert werden:

- Realm: `workflow`
- Client: `workflow-api`
- Client-Typ: Public Client
- Direct Access Grants: aktiv, nur fuer lokale Tests gedacht
- Token-Issuer: `http://localhost:8180/realms/workflow`

Ein Test-User wird bewusst nicht importiert, weil dabei ein Passwort in der Beispielkonfiguration landen wuerde. Lege den User fuer lokale Tests in der Admin Console an oder nutze deinen eigenen Realm-Import ausserhalb des Repositories.

In produktionsnahen Umgebungen sollten Direct Access Grants deaktiviert, HTTPS erzwungen, Redirect URIs eng begrenzt und Rollen/Scopes fachlich modelliert werden.

## Geschuetzter Endpoint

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

Response bei gueltigem Token:

```json
{
  "processInstanceId": "generated-engine-id",
  "processDefinitionKey": "demo-process",
  "businessKey": "order-4711",
  "requestReference": "req-2026-0001",
  "status": "ACCEPTED"
}
```

Die API antwortet mit `202 Accepted`. Der BPMN-Prozess laeuft danach ueber den CIB-Seven-Job-Executor weiter, weil das Start Event `camunda:asyncBefore="true"` gesetzt hat.

## Token-basierter Aufruf

Token fuer einen lokalen Test-User holen:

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

Prozess starten:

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

Ohne oder mit ungueltigem Bearer Token antwortet Quarkus auf `/api/*` mit `401 Unauthorized` oder `403 Forbidden`.

## BPMN und Prozessvariablen

Die Demo-Prozessdefinition liegt unter `src/main/resources/processes/demo-process.bpmn`. Sie setzt `camunda:historyTimeToLive="30"`, weil CIB Seven bei aktivierter History eine TTL fuer History Cleanup erwartet.

Beim Start werden diese Variablen gesetzt:

- `requestReference`
- `businessKey`
- `payloadJson`
- `submittedAt`
- `submittedBy`

Das Payload wird im MVP als JSON-String gespeichert. Das ist robust, vermeidet Java-Objekt-Serialisierung im ersten Schritt und bleibt fuer spaetere DTO-/Schema-Validierung offen.

## MVP-Grenzen

Bewusst minimal:

- Kein automatischer Keycloak-Realm-Import.
- Keine fachlichen Rollen oder Scopes.
- Keine Anwendungstabellen neben den Engine-Tabellen.
- Keine External Tasks oder Worker.
- Keine produktionsreife Keycloak-/PostgreSQL-Hardening-Konfiguration.
- Keine Migrationsverwaltung fuer eigene Anwendungstabellen.

## Sinnvolle naechste Schritte

- Gradle Wrapper ins Repository aufnehmen.
- Keycloak-Realm-Import fuer lokale Tests ergaenzen.
- Rollen/Scopes auf `/api/process/start` anwenden.
- Validierung des Request-Payloads mit JSON Schema oder Bean Validation ausbauen.
- Weitere BPMN-Prozesse unter `src/main/resources/processes` deployen.
- Eigenes App-Schema und Flyway/Liquibase fuer Anwendungstabellen einfuehren.
- External-Task-/Worker-Muster fuer laenger laufende oder externe Integrationen ergaenzen.
- Observability mit Metriken, strukturierter Korrelation und Trace IDs ausbauen.

## Quellen fuer Versionsentscheidungen

- CIB Seven Quarkus Integration: https://docs.cibseven.org/manual/latest/user-guide/quarkus-integration/
- CIB Seven Quarkus Version Compatibility: https://docs.cibseven.org/manual/2.1/user-guide/quarkus-integration/version-compatibility/
- Keycloak Docker Getting Started: https://www.keycloak.org/getting-started/getting-started-docker
