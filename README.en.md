<p align="center">
  <img src="./assets/banner.png"
       alt="SecureFindings API - Security findings management platform"
       width="100%">
</p>

<p align="center">
  <a href="./README.md">Español</a> |
  <strong>English</strong>
</p>

<h3 align="center">
  Security findings management platform
</h3>

<p align="center">
  Java · Spring Boot · Application Security · Secure by Design
</p>

<p align="center">
  <strong>Under active development</strong>
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> ·
  <a href="#architecture-overview">Architecture</a> ·
  <a href="./docs/features.md">Features</a> ·
  <a href="#technology-stack">Technology stack</a> ·
  <a href="./docs/api-reference.md">REST API</a> ·
  <a href="./docs/local-setup.md">Installation</a> ·
  <a href="./docs/development.md#ejecución-de-pruebas">Testing</a> ·
  <a href="#security-and-owasp">OWASP</a> ·
  <a href="./SECURITY.md">Security</a>
</p>

---

## About SecureFindings

**SecureFindings** is a REST API for managing security findings, asset inventories and organizations, built with Java and Spring Boot.

The project combines software engineering and application security principles, with particular emphasis on authorization, data isolation, auditing, traceability and protection against API abuse.

Its goal is to put security controls into practice throughout the software development lifecycle.

## Key features

<table>
  <tr>
    <td align="center" width="33%">
      <h3>🛡️</h3>
      <strong>Findings management</strong>
      <p>Recording, classification, tracking and resolution of security findings.</p>
    </td>
    <td align="center" width="33%">
      <h3>🖥️</h3>
      <strong>Asset inventory</strong>
      <p>Asset management, classification and tracking by organization.</p>
    </td>
    <td align="center" width="33%">
      <h3>🏢</h3>
      <strong>Multi-tenancy</strong>
      <p>Data isolation between organizations.</p>
    </td>
  </tr>
  <tr>
    <td align="center">
      <h3>🔐</h3>
      <strong>Identity &amp; Access</strong>
      <p>JWT authentication and role-based authorization.</p>
    </td>
    <td align="center">
      <h3>📋</h3>
      <strong>Auditing</strong>
      <p>Operation logging, history and traceability.</p>
    </td>
    <td align="center">
      <h3>📊</h3>
      <strong>Observability</strong>
      <p>Monitoring through metrics and logs.</p>
    </td>
  </tr>
</table>

## Architecture overview

SecureFindings uses a modular architecture based on Java and Spring Boot, separating security, business logic, persistence and observability concerns.

```mermaid
flowchart TD
    CLIENT["API Clients"]
    KEYCLOAK["Keycloak - OAuth 2.0 / OIDC"]

    subgraph API["SecureFindings API - Java 21 / Spring Boot"]
        CORRELATION["Request Correlation"]
        AUTH["JWT Authentication"]
        RATE["Rate Limiting"]
        RBAC["RBAC Authorization"]
        LIMIT["Request Body Limit"]
        CONTROLLERS["REST Controllers"]
        SERVICES["Application Services"]
        DOMAIN["Domain"]
        REPOSITORIES["JPA Repositories"]
        METRICS["Actuator / Micrometer"]

        CORRELATION --> AUTH
        AUTH --> RATE
        RATE --> RBAC
        RBAC --> LIMIT
        LIMIT --> CONTROLLERS
        CONTROLLERS --> SERVICES
        SERVICES --> DOMAIN
        SERVICES --> REPOSITORIES
    end

    subgraph DATA["Persistence and infrastructure"]
        POSTGRES[("PostgreSQL")]
        REDIS[("Redis")]
        FLYWAY["Flyway"]
    end

    subgraph OBS["Local observability"]
        PROMETHEUS["Prometheus"]
        GRAFANA["Grafana"]
        ALERTMANAGER["Alertmanager"]
        MAILPIT["Mailpit"]
    end

    CLIENT -->|"OAuth 2.0 / OIDC"| KEYCLOAK
    CLIENT -->|"REST / Bearer JWT"| CORRELATION

    AUTH -.->|"JWT validation / JWKS"| KEYCLOAK
    RATE -->|"Quota enforcement"| REDIS

    REPOSITORIES -->|"JPA / Hibernate"| POSTGRES
    FLYWAY -->|"Migrations"| POSTGRES

    PROMETHEUS -->|"OAuth 2.0"| KEYCLOAK
    PROMETHEUS -->|"Authenticated scraping"| METRICS
    GRAFANA -->|"Metrics queries"| PROMETHEUS

    PROMETHEUS -->|"Alerts"| ALERTMANAGER
    ALERTMANAGER -->|"Local SMTP"| MAILPIT

    classDef client fill:#1e293b,stroke:#64748b,color:#ffffff
    classDef security fill:#164e63,stroke:#22d3ee,color:#ffffff
    classDef backend fill:#14532d,stroke:#4ade80,color:#ffffff
    classDef database fill:#1e3a8a,stroke:#60a5fa,color:#ffffff
    classDef redis fill:#7f1d1d,stroke:#f87171,color:#ffffff
    classDef monitoring fill:#7c2d12,stroke:#fb923c,color:#ffffff

    class CLIENT client
    class KEYCLOAK,CORRELATION,AUTH,RATE,RBAC,LIMIT security
    class CONTROLLERS,SERVICES,DOMAIN,REPOSITORIES,METRICS backend
    class POSTGRES,FLYWAY database
    class REDIS redis
    class PROMETHEUS,GRAFANA,ALERTMANAGER,MAILPIT monitoring
```

*Simplified representation of the logical architecture and local SecureFindings environment.*

### Architecture components

| Component | Responsibility |
| :--- | :--- |
| Spring Boot | Application runtime and configuration. |
| Spring Security | JWT authentication and operation authorization. |
| Keycloak | Identity management and token issuance. |
| Request Correlation | Request correlation through X-Request-ID. |
| Rate Limiting | Protection against request abuse. |
| Request Body Limit | Enforcement of JSON request body size limits. |
| REST Controllers | Exposure of API endpoints. |
| Application Services | Coordination of operations and application rules. |
| Domain | Entities and business rules. |
| JPA / Hibernate | Data access and persistence. |
| PostgreSQL | Relational data storage. |
| Redis | Quota storage for distributed rate limiting. |
| Flyway | Database migration management. |
| Actuator / Micrometer | Health checks, probes and metrics exposure. |
| Prometheus | Metrics collection and rule evaluation. |
| Grafana | Metrics visualization and monitoring. |
| Alertmanager | Alert grouping and notification delivery. |
| Mailpit | Reception of email notifications in the local environment. |

### Architectural principles

- Separation of concerns.
- Feature-based modular organization.
- Stateless JWT authentication.
- Role-based access control (RBAC).
- Data isolation between organizations.
- Input validation and enforcement of business rules.
- Operation auditing and traceability.
- Protection against resource abuse.
- Application observability and monitoring.
- Integration of security controls throughout the development lifecycle.

---

## Technology stack

| Area | Technologies |
| :--- | :--- |
| Backend | Java 21, Spring Boot |
| Security | Spring Security, Keycloak, OAuth 2.0, OpenID Connect, JWT |
| Persistence | Spring Data JPA, Hibernate, PostgreSQL |
| Migrations | Flyway |
| Rate limiting | Redis |
| Infrastructure | Docker, Docker Compose |
| Testing | JUnit, Mockito |
| Continuous integration | GitHub Actions |
| Observability | Micrometer, Prometheus, Grafana |
| Documentation | OpenAPI |

## Security and OWASP

SecureFindings incorporates security controls into application design and development, using the OWASP Top 10:2025 and OWASP API Security Top 10:2023 as references.

| Security control | OWASP reference |
| :--- | :--- |
| JWT authentication and Keycloak | A07:2025 / API2:2023 |
| Role-based authorization | A01:2025 / API5:2023 |
| Isolation between organizations | A01:2025 / API1:2023 |
| Input validation and injection prevention | A05:2025 |
| Rate limiting and resource limits | API4:2023 |
| Secure configuration | A02:2025 / API8:2023 |
| Auditing and traceability | A09:2025 |
| Monitoring and alerting | A09:2025 |
| Secure error handling | A10:2025 |
| Threat modeling and secure design | A06:2025 |

### Security by Design

Security controls are incorporated into architectural, implementation and software verification decisions.

The project includes:

- Authentication and authorization.
- Principle of least privilege.
- Data isolation.
- Input validation.
- Protection against resource abuse.
- Auditing and traceability.
- Security control testing.
- Static analysis with CodeQL.

**[View the security controls and OWASP mapping](./docs/security-controls.md)** (Spanish)

**[View the security policy and threat model](./SECURITY.md)** (Spanish)

> [!IMPORTANT]
> The mapping to OWASP categories identifies risks addressed by existing controls. It does not imply certification, full compliance or the absence of vulnerabilities.

---

## Project status

> [!NOTE]
> SecureFindings is under active development. The MVP is intended for local development and learning and is not yet considered production-ready.

See the scope, acceptance criteria and outstanding tasks in the [MVP scope](./docs/mvp.md) (Spanish).

See also the [security policy](./SECURITY.md) (Spanish).

---

## Quick start

This guide explains how to run SecureFindings locally and perform the first operations against the REST API.

### Requirements

- Java 21.
- Git.
- Docker with Docker Compose.
- PowerShell 7 or later.
- A web browser for authentication through Keycloak.

A global Maven installation is not required because the project includes the Maven Wrapper.

### 1. Clone the repository

```powershell
git clone https://github.com/lubineitor/securefindings-api.git
cd securefindings-api
```

### 2. Configure the environment

Create the local configuration file:

```powershell
Copy-Item .env.example .env
```

Edit `.env` and replace the example values with your own local credentials:

| Variable | Description |
| :--- | :--- |
| POSTGRES_DB | Database name. |
| POSTGRES_USER | PostgreSQL user. |
| POSTGRES_PASSWORD | PostgreSQL password. |
| KEYCLOAK_ADMIN_USERNAME | Keycloak administrator username. |
| KEYCLOAK_ADMIN_PASSWORD | Administrator password. |
| PROMETHEUS_CLIENT_SECRET | Monitoring client secret. |
| GRAFANA_ADMIN_PASSWORD | Grafana administrator password. |

Keep the default local JWT issuer and audience values.

> [!IMPORTANT]
> The `.env` file contains sensitive information and must never be committed to version control.

### 3. Start the infrastructure

Start PostgreSQL, Redis and Keycloak:

```powershell
docker compose up -d
```

Check the status of the services:

```powershell
docker compose ps
```

| Service | Local address |
| :--- | :--- |
| PostgreSQL | localhost:5432 |
| Redis | localhost:6379 |
| Keycloak | http://localhost:8081 |

Wait until PostgreSQL, Redis and Keycloak are available.

The core infrastructure does not require Prometheus, Grafana,
Alertmanager or Mailpit to be running.

To configure the optional observability environment, see the
[local installation and configuration guide](./docs/local-setup.md#observabilidad-opcional) (Spanish).

### 4. Configure a test user

Open the Keycloak administration console:

http://localhost:8081/admin/

The `securefindings` realm is imported automatically on the first startup. After starting Keycloak, configure the protected `organization_id` user profile by running:

```powershell
.\scripts\configure-keycloak-user-profile.ps1
```

The script prompts for Keycloak administrator credentials and verifies that only administrators can view or edit `organization_id`.

#### Configure web dashboard sign-in

Configure the `securefindings-web` OIDC client in Keycloak:

```powershell
.\scripts\configure-keycloak-web-client.ps1
```

The client uses Authorization Code with PKCE and redirects to `http://localhost:8080/`. Then create the test user and assign the required `organization_id` and roles.

Within the `securefindings` realm:

1. Create a test user.
2. Set a password.
3. Assign the `ANALYST` or `ADMIN` role.
4. Set the `organization_id` attribute to the local organization UUID:

```text
00000000-0000-0000-0000-000000000001
```

Administrative operations require the `ADMIN` role.

### 5. Run SecureFindings

From the repository root:

```powershell
.\mvnw.cmd spring-boot:run
```

Flyway runs the required database migrations during startup.

The API will be available at:

http://localhost:8080

### 6. Check availability

Open another PowerShell terminal and run:

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/v1/health"
```

Also check the availability of the dependencies:

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/readyz"
```

Expected readiness response:

```json
{
  "status": "UP"
}
```

### 7. Obtain an access token

Run the authentication script included in the project:

```powershell
.\scripts\obtener-token.ps1

$token = (Get-Clipboard -Raw).Trim()

$headers = @{
    Authorization = "Bearer $token"
}
```

Run the entire block to obtain the token and immediately store it in a PowerShell variable.

> [!IMPORTANT]
> The script copies the access token to the clipboard. Copying anything else
> before retrieving the token will overwrite it.
>
> Access tokens have a limited lifetime. If the token expires,
> run this block again to renew authentication.

The script:

- Opens Keycloak in the browser.
- Uses the Authorization Code flow with PKCE S256.
- Exchanges the authorization code for an access token.
- Checks the token audience.
- Copies the access token to the clipboard.

Sign in with the test user configured earlier.

### 8. Make the first authenticated request

Retrieve the current organization:

```powershell
Invoke-RestMethod `
    -Uri "http://localhost:8080/api/v1/organizations/current" `
    -Headers $headers
```

Retrieve the findings:

```powershell
Invoke-RestMethod `
    -Uri "http://localhost:8080/api/v1/findings" `
    -Headers $headers
```

On a fresh installation, the list of findings may be empty.

### 9. Create a test finding

```powershell
$body = @{
    title = "Test finding"
    description = "Finding created during the quick start."
    severity = "HIGH"
} | ConvertTo-Json

Invoke-RestMethod `
    -Uri "http://localhost:8080/api/v1/findings" `
    -Method Post `
    -Headers $headers `
    -ContentType "application/json" `
    -Body $body
```

Retrieve the list again to verify that the finding has been recorded successfully.

### 10. Explore the API

| Resource | Address |
| :--- | :--- |
| REST API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI | http://localhost:8080/v3/api-docs |
| Health check | http://localhost:8080/api/v1/health |
| Liveness | http://localhost:8080/livez |
| Readiness | http://localhost:8080/readyz |
| Web dashboard | http://localhost:8080/ |

Protected operations require a valid access token.

### 11. Verify authentication

The repository includes a smoke test to check the behavior of protected endpoints.

With the application running, execute both commands together:

```powershell
.\scripts\obtener-token.ps1
.\scripts\verificar-autenticacion.ps1
```

Expected output (the script messages are in Spanish):

```text
OK: sin token, la API devuelve HTTP 401.
OK: con token válido, la API devuelve HTTP 200.
```

The API must return HTTP 401 without a token and HTTP 200 with a valid token.

Do not copy anything else to the clipboard between obtaining the token and running the verification script.

### 12. Stop the environment

Stop the Spring Boot application by pressing `Ctrl+C`.

If only the core infrastructure is running:

```powershell
docker compose down
```

If the observability environment is also running:

```powershell
docker compose -f docker-compose.yml -f docker-compose.observability.yml --profile observability down
```

Persistent volumes are retained.

> [!WARNING]
> Do not use the `-v` option if you want to retain the data
> stored in Docker volumes.

### Additional information

- [Local installation and configuration](./docs/local-setup.md) (Spanish)
- [REST API reference](./docs/api-reference.md) (Spanish)
- [Development and testing guide](./docs/development.md) (Spanish)
- [Security controls](./docs/security-controls.md) (Spanish)

> [!NOTE]
> This quick start is intended exclusively for local development. Production configuration requires additional security and hardening measures.

---

## Documentation

SecureFindings documentation is organized by subject to simplify installation, development, integration and review of its security controls.

The detailed documentation is currently available in Spanish.

| Document | Contents |
| :--- | :--- |
| [Features](./docs/features.md) | Findings, assets, auditing, comments, business rules and isolation between organizations. |
| [REST API reference](./docs/api-reference.md) | Endpoints, parameters, HTTP responses, authentication and authorization. |
| [Local installation and configuration](./docs/local-setup.md) | Requirements, Docker Compose, Keycloak, Redis and running the application. |
| [Development guide](./docs/development.md) | Technologies, structure, testing, continuous integration and Git workflow. |
| [Security controls](./docs/security-controls.md) | Security control matrix and mapping to the OWASP Top 10 and OWASP API Security Top 10. |
| [MVP scope](./docs/mvp.md) | Implemented features, acceptance criteria and outstanding tasks. |
| [Security policy](./SECURITY.md) | Threat model, security decisions and vulnerability reporting. |

---

## Security

Security decisions and the threat model are documented in:

```text
SECURITY.md
```

## Next steps

The project remains under active development. Planned areas of work include:

- Expand organization administration operations.
- Add more authorization rules.
- Validate metrics collection and alert delivery in the deployed environment, and tune thresholds for production.
- Improve production configuration.
- Automate Keycloak configuration.
- Expand security testing.
- Add automated deployment.
