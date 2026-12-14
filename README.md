
<p align="center">
  <img src="./assets/banner.png"
       alt="SecureFindings API - Plataforma de gestión de hallazgos de seguridad"
       width="100%">
</p>

<h3 align="center">
  Plataforma de gestión de hallazgos de seguridad
</h3>

<p align="center">
  Java · Spring Boot · Application Security · Secure by Design
</p>

<p align="center">
  <strong>En desarrollo activo</strong>
</p>

<p align="center">
  <a href="#arquitectura-general">Arquitectura</a> ·
  <a href="./docs/features.md">Funcionalidades</a> ·
  <a href="#stack-tecnológico">Tecnologías</a> ·
  <a href="./docs/api-reference.md">API REST</a> ·
  <a href="./docs/local-setup.md">Instalación</a> ·
  <a href="./docs/development.md#ejecución-de-pruebas">Testing</a> ·
  <a href="#seguridad-y-owasp">OWASP</a> ·
  <a href="./SECURITY.md">Seguridad</a>
</p>

---

## Sobre SecureFindings

**SecureFindings** es una API REST para la gestión de hallazgos de seguridad, inventario de activos y organizaciones, desarrollada con Java y Spring Boot.

El proyecto integra principios de ingeniería de software y Application Security, prestando especial atención a la autorización, el aislamiento de datos, la auditoría, la trazabilidad y la protección frente al abuso de la API.

Su objetivo es aplicar de forma práctica controles de seguridad durante todo el ciclo de vida del software.

## Características principales

<table>
  <tr>
    <td align="center" width="33%">
      <h3>🛡️</h3>
      <strong>Gestión de hallazgos</strong>
      <p>Registro, clasificación, seguimiento y resolución de hallazgos de seguridad.</p>
    </td>
    <td align="center" width="33%">
      <h3>🖥️</h3>
      <strong>Inventario de activos</strong>
      <p>Gestión, clasificación y seguimiento de activos por organización.</p>
    </td>
    <td align="center" width="33%">
      <h3>🏢</h3>
      <strong>Multi-tenancy</strong>
      <p>Aislamiento de información entre organizaciones.</p>
    </td>
  </tr>
  <tr>
    <td align="center">
      <h3>🔐</h3>
      <strong>Identity & Access</strong>
      <p>Autenticación JWT y autorización basada en roles.</p>
    </td>
    <td align="center">
      <h3>📋</h3>
      <strong>Auditoría</strong>
      <p>Registro de operaciones, historial y trazabilidad.</p>
    </td>
    <td align="center">
      <h3>📊</h3>
      <strong>Observabilidad</strong>
      <p>Monitorización mediante métricas y logs.</p>
    </td>
  </tr>
</table>


## Arquitectura general

SecureFindings utiliza una arquitectura modular basada en Java y Spring Boot, separando las responsabilidades de seguridad, lógica de negocio, persistencia y observabilidad.

```mermaid
flowchart TD
    CLIENT["Clientes API"]
    KEYCLOAK["Keycloak - OAuth 2.0 / OIDC"]

    subgraph API["SecureFindings API - Java 21 / Spring Boot"]
        CORRELATION["Request Correlation"]
        AUTH["Autenticación JWT"]
        RATE["Rate Limiting"]
        RBAC["Autorización RBAC"]
        LIMIT["Request Body Limit"]
        CONTROLLERS["REST Controllers"]
        SERVICES["Application Services"]
        DOMAIN["Dominio"]
        REPOSITORIES["Repositorios JPA"]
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

    subgraph DATA["Persistencia e infraestructura"]
        POSTGRES[("PostgreSQL")]
        REDIS[("Redis")]
        FLYWAY["Flyway"]
    end

    subgraph OBS["Observabilidad local"]
        PROMETHEUS["Prometheus"]
        GRAFANA["Grafana"]
        ALERTMANAGER["Alertmanager"]
        MAILPIT["Mailpit"]
    end

    CLIENT -->|"OAuth 2.0 / OIDC"| KEYCLOAK
    CLIENT -->|"REST / Bearer JWT"| CORRELATION

    AUTH -.->|"Validación JWT / JWKS"| KEYCLOAK
    RATE -->|"Control de cuotas"| REDIS

    REPOSITORIES -->|"JPA / Hibernate"| POSTGRES
    FLYWAY -->|"Migraciones"| POSTGRES

    PROMETHEUS -->|"OAuth 2.0"| KEYCLOAK
    PROMETHEUS -->|"Scraping protegido"| METRICS
    GRAFANA -->|"Consultas de métricas"| PROMETHEUS

    PROMETHEUS -->|"Alertas"| ALERTMANAGER
    ALERTMANAGER -->|"SMTP local"| MAILPIT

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

*Representación simplificada de la arquitectura lógica y del entorno local de SecureFindings.*

### Componentes de la arquitectura

| Componente | Responsabilidad |
| :--- | :--- |
| Spring Boot | Ejecución y configuración de la aplicación. |
| Spring Security | Autenticación JWT y autorización de operaciones. |
| Keycloak | Gestión de identidades y emisión de tokens. |
| Request Correlation | Correlación de peticiones mediante X-Request-ID. |
| Rate Limiting | Protección frente al abuso de solicitudes. |
| Request Body Limit | Limitación del tamaño de los cuerpos JSON. |
| REST Controllers | Exposición de los endpoints de la API. |
| Application Services | Coordinación de operaciones y reglas de aplicación. |
| Dominio | Entidades y reglas de negocio. |
| JPA / Hibernate | Acceso y persistencia de datos. |
| PostgreSQL | Almacenamiento relacional. |
| Redis | Almacenamiento de cuotas del rate limiter distribuido. |
| Flyway | Gestión de migraciones de base de datos. |
| Actuator / Micrometer | Health checks, probes y exposición de métricas. |
| Prometheus | Recopilación de métricas y evaluación de reglas. |
| Grafana | Visualización de métricas y monitorización. |
| Alertmanager | Agrupación y envío de notificaciones de alertas. |
| Mailpit | Recepción de notificaciones por correo en el entorno local. |

### Principios arquitectónicos

- Separación de responsabilidades.
- Organización modular por funcionalidades.
- Autenticación sin estado mediante JWT.
- Autorización basada en roles (RBAC).
- Aislamiento de datos entre organizaciones.
- Validación de entradas y reglas de negocio.
- Auditoría y trazabilidad de operaciones.
- Protección frente al abuso de recursos.
- Observabilidad y monitorización de la aplicación.
- Integración de controles de seguridad durante el ciclo de desarrollo.

---

## Stack tecnológico

| Área | Tecnologías |
| :--- | :--- |
| Backend | Java 21, Spring Boot |
| Seguridad | Spring Security, Keycloak, OAuth 2.0, OpenID Connect, JWT |
| Persistencia | Spring Data JPA, Hibernate, PostgreSQL |
| Migraciones | Flyway |
| Rate limiting | Redis |
| Infraestructura | Docker, Docker Compose |
| Testing | JUnit, Mockito |
| Integración continua | GitHub Actions |
| Observabilidad | Micrometer, Prometheus, Grafana |
| Documentación | OpenAPI |


## Seguridad y OWASP

SecureFindings integra controles de seguridad durante el diseño y desarrollo de la aplicación, tomando como referencia OWASP Top 10:2025 y OWASP API Security Top 10:2023.

| Control de seguridad | Referencia OWASP |
| :--- | :--- |
| Autenticación JWT y Keycloak | A07:2025 / API2:2023 |
| Autorización basada en roles | A01:2025 / API5:2023 |
| Aislamiento entre organizaciones | A01:2025 / API1:2023 |
| Validación de entradas y prevención de inyección | A05:2025 |
| Rate limiting y límites de recursos | API4:2023 |
| Configuración segura | A02:2025 / API8:2023 |
| Auditoría y trazabilidad | A09:2025 |
| Monitorización y alertas | A09:2025 |
| Gestión segura de errores | A10:2025 |
| Modelo de amenazas y diseño seguro | A06:2025 |

### Security by Design

Los controles de seguridad se incorporan como parte de las decisiones de arquitectura, implementación y verificación del software.

El proyecto contempla:

- Autenticación y autorización.
- Principio de mínimo privilegio.
- Aislamiento de datos.
- Validación de entradas.
- Protección frente al abuso de recursos.
- Auditoría y trazabilidad.
- Testing de controles de seguridad.
- Análisis estático mediante CodeQL.

**[Consultar la matriz de controles de seguridad y OWASP](./docs/security-controls.md)**

**[Consultar la política de seguridad y el modelo de amenazas](./SECURITY.md)**

> [!IMPORTANT]
> La relación con las categorías OWASP identifica los riesgos abordados mediante controles existentes. No implica certificación, cumplimiento integral ni ausencia de vulnerabilidades.

---

## Estado del proyecto

> [!NOTE]
> SecureFindings se encuentra en desarrollo activo. El MVP está orientado al desarrollo local y al aprendizaje, y todavía no se considera preparado para producción.

Consulta el alcance, los criterios de aceptación y las tareas pendientes en [Alcance del MVP](./docs/mvp.md).

Consulta también la [política de seguridad](./SECURITY.md).

---

## Documentación

La documentación de SecureFindings se organiza por áreas para facilitar la instalación, el desarrollo, la integración y la revisión de sus controles de seguridad.

| Documento | Contenido |
| :--- | :--- |
| [Funcionalidades](./docs/features.md) | Hallazgos, activos, auditoría, comentarios, reglas de negocio y aislamiento entre organizaciones. |
| [Referencia de la API REST](./docs/api-reference.md) | Endpoints, parámetros, respuestas HTTP, autenticación y autorización. |
| [Instalación y configuración local](./docs/local-setup.md) | Requisitos, Docker Compose, Keycloak, Redis y ejecución de la aplicación. |
| [Guía de desarrollo](./docs/development.md) | Tecnologías, estructura, pruebas, integración continua y flujo de trabajo Git. |
| [Controles de seguridad](./docs/security-controls.md) | Matriz de controles y relación con OWASP Top 10 y OWASP API Security Top 10. |
| [Alcance del MVP](./docs/mvp.md) | Funcionalidades implementadas, criterios de aceptación y tareas pendientes. |
| [Política de seguridad](./SECURITY.md) | Modelo de amenazas, decisiones de seguridad y comunicación de vulnerabilidades. |

---

## Seguridad

Las decisiones de seguridad y el modelo de amenazas se documentan en:

```text
SECURITY.md
```

## Próximos pasos

El proyecto continúa en desarrollo. Algunas líneas futuras son:

- Ampliar las operaciones de administración de organizaciones.
- Añadir más reglas de autorización.
- Validar en el entorno desplegado la recopilación y entrega de alertas, y ajustar los umbrales para producción
- Mejorar la configuración de producción.
- Automatizar la configuración de Keycloak.
- Ampliar las pruebas de seguridad.
- Añadir despliegue automatizado.
