# Patient Management Platform

Microservices healthcare demo with a Spring Boot patient REST API and a gRPC billing service.

```
Client (HTTP)
    │
    ▼
patient-service :4000  ──gRPC──►  billing-service :9001
    │
    ▼
PostgreSQL :5000  (optional — H2 in-memory used by default locally)
```

| Service | Port | Role |
|---------|------|------|
| **patient-service** | `4000` (HTTP) | Patient CRUD REST API |
| **billing-service** | `9001` (gRPC), `4002` (HTTP) | Creates billing accounts |
| **patient-service-db** | `5000` → `5432` | PostgreSQL (Docker) |

---

## Prerequisites

- **Java 21** (Docker images and billing-service use 21; patient-service targets 17+ and runs on 21)
- **Maven 3.9+** (or use the included `./mvnw` wrappers)
- **Docker Desktop** (or Docker Engine + Compose v2) — required for the full Docker stack / PostgreSQL

Check versions:

```bash
java -version
docker --version
docker compose version
```

---

## Quick start (Docker — recommended)

From the repository root:

```bash
docker compose up --build
```

This starts:

1. PostgreSQL (`patient-service-db`)
2. Billing service (gRPC on `9001`)
3. Patient service (HTTP on `4000`), wired to Postgres and billing over the `internal` network

Verify:

```bash
curl http://localhost:4000/patients
```

Swagger UI: [http://localhost:4000/swagger-ui](http://localhost:4000/swagger-ui)

Stop:

```bash
docker compose down
```

Reset the database volume as well:

```bash
docker compose down -v
```

---

## Local development (IDE / Maven)

Use this when you want hot-reload and debugging. You can mix Docker (DB / billing) with apps run from the IDE.

### Option A — H2 in-memory (simplest)

1. **Start billing-service** (required for create-patient, which calls gRPC):

```bash
cd billing-service
./mvnw spring-boot:run
```

Billing gRPC listens on `localhost:9001`.

2. **Start patient-service** (defaults to H2 — no Postgres needed):

```bash
cd patient-service
./mvnw spring-boot:run
```

Patient API: `http://localhost:4000`  
H2 console: `http://localhost:4000/h2-console`  
- JDBC URL: `jdbc:h2:mem:testdb`  
- User: `admin_viewer`  
- Password: `password`

### Option B — PostgreSQL via Docker + apps on host

1. Start only the database:

```bash
docker compose up -d patient-service-db
```

Postgres is available at `localhost:5000`.

2. Start billing-service:

```bash
cd billing-service
./mvnw spring-boot:run
```

3. Start patient-service with Postgres env vars:

```bash
cd patient-service
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5000/db \
SPRING_DATASOURCE_USERNAME=admin_user \
SPRING_DATASOURCE_PASSWORD=password \
SPRING_SQL_INIT_DATA_LOCATIONS=classpath:data-postgresql.sql \
./mvnw spring-boot:run
```

Or set the same properties in your IntelliJ/VS Code run configuration.

### Option C — Billing in Docker, patient in IDE

```bash
docker compose up -d patient-service-db billing-service
cd patient-service
./mvnw spring-boot:run
```

Patient connects to billing at `localhost:9001` by default (`billing.service.address` / `billing.service.grpc.port`).

---

## API reference

Base URL: `http://localhost:4000`

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/patients` | List all patients |
| `POST` | `/patients/create` | Create patient (+ gRPC billing account) |
| `PUT` | `/patients/{id}` | Update patient |
| `DELETE` | `/patients/{id}` | Delete patient |

### Create patient example

```bash
curl -X POST http://localhost:4000/patients/create \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Alice Johnson",
    "email": "alice.johnson@example.com",
    "address": "100 Market Street, San Francisco, CA",
    "dateOfBirth": "1995-06-12",
    "registeredDate": "2026-07-14"
  }'
```

On success, patient-service calls `CreateBillingAccount` on billing-service over gRPC.

### List patients

```bash
curl http://localhost:4000/patients
```

HTTP request samples also live under:

- `api-requests/patient-service/`
- `grpc-requests/billing-service/`

---

## Configuration

### patient-service (`application.properties`)

| Property | Default | Notes |
|----------|---------|--------|
| `server.port` | `4000` | HTTP |
| `spring.datasource.url` | `jdbc:h2:mem:testdb` | Overridden in Docker/Compose |
| `billing.service.address` | `localhost` | Env: `BILLING_SERVICE_ADDRESS` |
| `billing.service.grpc.port` | `9001` | Env: `BILLING_SERVICE_GRPC_PORT` |

### billing-service (`application.properties`)

| Property | Default |
|----------|---------|
| `server.port` | `4002` |
| `grpc.server.port` | `9001` |

### Postgres (Compose)

| Setting | Value |
|---------|--------|
| Host (from host machine) | `localhost:5000` |
| Host (from other containers) | `patient-service-db:5432` |
| Database | `db` |
| User | `admin_user` |
| Password | `password` |

---

## Project structure

```
patient-management/
├── docker-compose.yml          # DB + billing + patient
├── patient-service/            # Spring Boot REST + gRPC client
│   ├── Dockerfile
│   ├── src/proto/              # Shared billing proto (client stubs)
│   └── src/main/java/...
├── billing-service/            # gRPC server
│   ├── Dockerfile
│   └── src/main/proto/
├── api-requests/               # Sample HTTP calls
└── grpc-requests/              # Sample gRPC-related requests
```

---

## Useful commands

```bash
# Full stack
docker compose up --build

# Database only
docker compose up -d patient-service-db

# Rebuild a single service
docker compose up --build patient-service

# Logs
docker compose logs -f patient-service
docker compose logs -f billing-service

# Run unit tests
cd patient-service && ./mvnw test
cd billing-service && ./mvnw test
```

---

## Troubleshooting

**Create patient fails / gRPC connection errors**  
Billing must be running on port `9001` before you create a patient. Start `billing-service` first (Compose or `./mvnw spring-boot:run`).

**Port already in use**  
Free `4000`, `4002`, `5000`, or `9001`, or change the ports in `application.properties` / `docker-compose.yml`.

**Duplicate email (HTTP 409)**  
Emails must be unique. Seed data already includes John Doe, Jane Smith, and others — use a new email.

**PostgreSQL seed / duplicate key**  
Compose uses `data-postgresql.sql` (`ON CONFLICT DO NOTHING`). If you previously used a dirty volume, reset with `docker compose down -v`.

**Patient in Docker cannot reach billing on the host**  
Use Compose for both services (they share the `internal` network), or set `BILLING_SERVICE_ADDRESS=host.docker.internal` when the patient container talks to a host-run billing process.

**Maven / proto generation fails**  
Ensure Java 21 is on `PATH`, then rebuild:

```bash
cd billing-service && ./mvnw clean package -DskipTests
cd ../patient-service && ./mvnw clean package -DskipTests
```
