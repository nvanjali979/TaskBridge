# TaskBridge

A home services booking platform for the Netherlands that **matches and assigns** the most suitable available professional to each job, based on skills, availability, distance, rating and workload.

Supported services: boiler maintenance, plumbing, electrical repairs, house cleaning, garden cleaning, painting, appliance repair, pest control and furniture assembly.

See [docs/architecture.md](docs/architecture.md) for the architecture, data model, assignment engine and roadmap.

## Tech stack

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA, Flyway, Maven |
| Database | PostgreSQL 17 |
| Frontend | React 19, TypeScript, Vite, MUI, React Router, TanStack Query, React Hook Form + Zod |
| Testing | JUnit 5, Testcontainers, Vitest, React Testing Library |
| CI | GitHub Actions |

## Project structure

```
backend/    Spring Boot REST API (package-by-feature: identity, worker, shared, …)
frontend/   React single-page app (customer, worker and admin areas)
docs/       Architecture and decisions
```

## Prerequisites

- JDK 21
- Node.js 24
- Docker Desktop (for PostgreSQL and the integration tests)

## Running locally

**1. Start the database**

```bash
docker compose up -d
```

**2. Start the backend** (http://localhost:8080)

```bash
cd backend
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

`spring-boot:run` uses the `local` profile, which provides a development JWT secret and creates an admin account:

| Email | Password |
|---|---|
| `admin@taskbridge.local` | `Admin12345!` |

API documentation: http://localhost:8080/swagger-ui.html

> Alternative without docker-compose: `./mvnw spring-boot:test-run` starts the backend with a throwaway PostgreSQL container.

**3. Start the frontend** (http://localhost:5173)

```bash
cd frontend
npm install
npm run dev
```

The Vite dev server forwards `/api` requests to the backend.

## Tests

```bash
cd backend && ./mvnw verify          # unit + integration tests (Docker must be running)
cd frontend && npm test              # unit and component tests
cd frontend && npm run lint && npm run typecheck
```

## Configuration

| Variable | Purpose | Default |
|---|---|---|
| `DB_URL` | JDBC URL | `jdbc:postgresql://localhost:5432/taskbridge` |
| `DB_USERNAME` / `DB_PASSWORD` | Database credentials | `taskbridge` / `taskbridge` |
| `JWT_SECRET` | Base64-encoded HMAC key, at least 32 bytes | required outside the `local` profile |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | Optional bootstrap admin account | none |
| `SERVER_PORT` | Backend HTTP port | `8080` |
| `API_PROXY_TARGET` | Where the Vite dev server forwards `/api` (set this if you change `SERVER_PORT`) | `http://localhost:8080` |

For example, if port 8080 is already in use:

```powershell
$env:SERVER_PORT = "8081"; ./mvnw spring-boot:run                    # in backend/
$env:API_PROXY_TARGET = "http://localhost:8081"; npm run dev        # in frontend/
```

### Troubleshooting: `PKIX path building failed`

If your network or antivirus inspects HTTPS traffic, Java may not trust its certificate.

- **Maven downloads fail:** tell Maven to use the Windows certificate store:

  ```powershell
  $env:MAVEN_OPTS = "-Djavax.net.ssl.trustStoreType=Windows-ROOT"
  ```

- **Address lookup returns "Address lookup unavailable" (503):** on Windows, `./mvnw spring-boot:run` already starts the app with the Windows certificate store (Maven profile `windows-trust-store`). If you start the app another way, for example from your IDE, add the JVM option `-Djavax.net.ssl.trustStoreType=Windows-ROOT`.

## External services

| Service | Used for | Notes |
|---|---|---|
| [PDOK Locatieserver](https://api.pdok.nl/bzk/locatieserver/search/v3_1/ui/) | Verifying Dutch addresses and getting coordinates | Free Dutch government service, no API key. Tests use a mock instead. |
