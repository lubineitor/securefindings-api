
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
  <a href="#funcionalidades-implementadas">Funcionalidades</a> ·
  <a href="#tecnologías">Tecnologías</a> ·
  <a href="#ejecución-de-la-aplicación">Ejecución</a> ·
  <a href="#ejecución-de-pruebas">Testing</a> ·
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

## Funcionalidades implementadas

### Gestión de hallazgos

La API permite:

- Crear hallazgos.
- Consultar un hallazgo por identificador.
- Listar hallazgos de forma paginada.
- Actualizar título, descripción y severidad.
- Actualizar el estado.
- Eliminar hallazgos.
- Mantener los eventos de auditoría después de una eliminación.

Cada hallazgo contiene:

- Identificador único.
- Título.
- Descripción.
- Severidad.
- Estado.
- Fecha de creación.
- Fecha de actualización.
- Activo asociado, si se ha indicado.

#### Fecha límite

Las peticiones de creación y actualización aceptan el campo opcional `dueAt`
como fecha ISO-8601. La respuesta del hallazgo incluye ese valor y la exportación
CSV lo presenta en la columna `dueAt`. En una petición `PUT`, enviar `dueAt: null`
o no incluir el campo elimina la fecha límite.

```json
{
  "title": "SQL Injection",
  "description": "Entrada de usuario sin validar",
  "severity": "HIGH",
  "assetId": null,
  "dueAt": "2026-12-01T09:00:00Z"
}
```

### Inventario de activos

La API permite administrar un inventario de activos por organización. Cada activo
tiene nombre, identificador, tipo, entorno, criticidad y estado (`ACTIVE` o
`ARCHIVED`). El identificador es único dentro de la organización, sin distinguir
mayúsculas.

Los activos archivados se conservan para mantener el contexto de los hallazgos,
pero no se pueden asociar a hallazgos nuevos. Solo se pueden eliminar si no
tienen hallazgos asociados.

La API permite asociar activos al crear hallazgos, filtrar el listado y la
exportación por `assetId`, y vincular o desvincular activos posteriormente.
El CSV incluye la columna `assetId`; queda vacía cuando el hallazgo no tiene un
activo asociado. Estas operaciones respetan la organización actual y no permiten
asociar activos archivados.

Las operaciones de alta, actualización, archivado, reactivación y eliminación
generan eventos de auditoría con acción, actor, organización, fecha y el
`X-Request-ID` cuando está disponible. Los eventos permanecen almacenados
aunque se elimine el activo.

### Ciclo de vida de los hallazgos

Los estados disponibles son:

- `OPEN`
- `IN_PROGRESS`
- `RESOLVED`
- `FALSE_POSITIVE`

Las transiciones se validan dentro del dominio:

| Estado actual | Estados permitidos |
|---|---|
| `OPEN` | `OPEN`, `IN_PROGRESS`, `RESOLVED`, `FALSE_POSITIVE` |
| `IN_PROGRESS` | `OPEN`, `IN_PROGRESS`, `RESOLVED`, `FALSE_POSITIVE` |
| `RESOLVED` | `RESOLVED`, `OPEN` |
| `FALSE_POSITIVE` | `FALSE_POSITIVE`, `OPEN` |

Los estados `RESOLVED` y `FALSE_POSITIVE` pueden reabrirse utilizando `OPEN`, pero no pueden cambiar directamente entre sí.

Una transición no permitida devuelve:

```http
409 Conflict
```

con el código:

```text
INVALID_STATUS_TRANSITION
```

La validación se realiza antes de guardar el hallazgo y antes de registrar el evento de auditoría.

### Búsqueda y filtros

El listado permite combinar:

- Búsqueda textual en título y descripción mediante `q`.
- Filtro por severidad.
- Filtro por estado.
- Rango de fechas de creación mediante `createdFrom` y `createdTo`.
- Paginación.
- Ordenación ascendente o descendente.

Los límites de fecha son inclusivos y aceptan instantes en formato ISO-8601.
Si `createdFrom` es posterior a `createdTo`, la API responde `400 VALIDATION_ERROR`.

La búsqueda textual no distingue entre mayúsculas y minúsculas.

### Ordenación segura

La API utiliza una lista controlada de campos de ordenación:

- `createdAt`
- `updatedAt`
- `title`
- `severity`
- `status`

Las direcciones disponibles son:

- `ASC`
- `DESC`

La ordenación predeterminada es:

```text
createdAt DESC
id ASC
```

El identificador se utiliza como segundo criterio para garantizar resultados deterministas cuando varios hallazgos tienen el mismo valor principal.

Los valores de ordenación se validan mediante enums. No se aceptan nombres de propiedades JPA o SQL arbitrarios.

### Auditoría

Las operaciones importantes generan eventos de auditoría:

- `CREATED`
- `UPDATED`
- `STATUS_CHANGED`
- `DELETED`
- `COMMENTED`
- `COMMENT_EDITED`

Cada evento registra:

- Hallazgo afectado.
- Acción realizada.
- Usuario responsable.
- Fecha y hora de la operación.
- Organización asociada.
- Identificador de la petición HTTP (`requestId`), cuando existe.
- Estado anterior y estado nuevo cuando la acción es `STATUS_CHANGED`.

El usuario se obtiene del claim `preferred_username` del token JWT. En operaciones técnicas o pruebas sin autenticación se utiliza el actor `system`.

La auditoría puede consultarse de forma paginada y se conserva incluso cuando el hallazgo es eliminado.

Antes de registrar un evento, el servicio verifica que el hallazgo pertenece a la organización actual. Para conservar la trazabilidad de una eliminación, permite el evento `DELETED` únicamente cuando ya existe historial de ese hallazgo en la misma organización.

Las transiciones de estado no permitidas no generan eventos de auditoría.

El campo `requestId` se obtiene de la cabecera `X-Request-ID` y del contexto MDC. Se persiste en `finding_audit.request_id` y se devuelve al consultar el historial del hallazgo.

También se puede consultar el historial completo de la organización actual:

```text
GET /api/v1/organizations/current/audit
```

La auditoría global también puede descargarse en CSV:

```text
GET /api/v1/organizations/current/audit/export
```

Acepta los filtros `action`, `requestId`, `actor`, `occurredFrom` y
`occurredTo`. El archivo UTF-8 `securefindings-finding-audit.csv` incluye las
columnas `id`, `findingId`, `action`, `actor`, `occurredAt`, `requestId`,
`previousStatus` y `newStatus`.
Las celdas se escapan y neutralizan para evitar fórmulas en hojas de cálculo.
La respuesta incluye `Cache-Control: no-store`.

La exportación admite hasta 1.000 eventos. Si supera ese límite, responde `413`
con el código `AUDIT_EXPORT_LIMIT_EXCEEDED` y el límite en `errors.limit`.

#### Filtros de auditoría

El historial puede filtrarse por:

- Acción de auditoría.
- Identificador de petición.
- Actor.
- Combinaciones de estos filtros.

Ejemplo:

```text
GET /api/v1/findings/{findingId}/audit?occurredFrom=2026-10-01T00:00:00Z&occurredTo=2026-10-19T23:59:59Z
```

Los valores permitidos para `action` son:

```text
CREATED
UPDATED
STATUS_CHANGED
DELETED
COMMENTED
```

El parámetro `requestId` debe contener entre 1 y 64 caracteres alfanuméricos, puntos, guiones o guiones bajos.

Los filtros:

- Se aplican siempre dentro de la organización actual.
- Utilizan parámetros enlazados.
- No permiten nombres de campos arbitrarios.
- No permiten expresiones SQL.
- Mantienen la paginación y el orden cronológico.

Los parámetros `occurredFrom` y `occurredTo` filtran por fecha y hora en formato
ISO-8601. Ambos límites son inclusivos. Si se envían los dos, `occurredFrom` debe
ser anterior o igual a `occurredTo`; de lo contrario, la API responde
`400 VALIDATION_ERROR`.

### Comentarios

La API permite añadir comentarios a los hallazgos, consultarlos de forma
paginada y editar su contenido. El autor del comentario puede editarlo; los
usuarios con rol `ADMIN` también pueden hacerlo. Cada edición conserva la fecha
original de creación, actualiza `updatedAt` y registra un evento
`COMMENT_EDITED` en la auditoría.

Cada comentario está asociado a:

- Un hallazgo.
- Una organización.
- Un autor.
- Una fecha de creación.
- Una fecha de última edición, nula mientras no se haya editado.
- Un contenido validado.

La creación de un comentario genera un evento de auditoría `COMMENTED`.

### Aislamiento por organización

Los hallazgos, comentarios y eventos de auditoría pertenecen a una organización.

La organización se obtiene del claim:

```text
organization_id
```

del token JWT.

El identificador de organización:

- No se recibe como parámetro confiable desde el cliente.
- Se obtiene del contexto de seguridad.
- Se valida contra la tabla `organizations`.
- Se aplica en las consultas de persistencia.
- Impide consultar o modificar datos de otra organización.

Un usuario puede recibir una respuesta `404` al intentar acceder a un identificador perteneciente a otra organización, evitando revelar información sobre su existencia.

### Limitación de peticiones

La API incorpora un límite configurable para proteger los endpoints internos frente a un uso excesivo o automatizado.

El límite se aplica a los endpoints bajo:

```text
/api/v1/
```

El endpoint público de health check queda excluido:

```text
/api/v1/health
```

La clave utilizada para aplicar el límite es:

- JWT autenticado con `organization_id` UUID válido: organización, emisor (`iss`) y subject (`sub`).
- JWT sin organización válida y otras autenticaciones: nombre principal obtenido del contexto de seguridad.
- Petición no autenticada: dirección IP remota obtenida mediante `getRemoteAddr()`.

La combinación de `iss` y `sub` mantiene la identidad estable aunque cambie `preferred_username`, y evita que dos cuentas con el mismo nombre compartan cuota. Si falta el emisor o el subject en un token con organización válida, se usa el nombre principal dentro de esa organización. Si el claim de organización no contiene un UUID válido, se conserva la cuota por nombre principal.

Este fallback solo determina qué contador consume la petición; no concede acceso. El contexto de organización sigue rechazando los tokens sin un claim válido.

La aplicación no confía directamente en cabeceras como `X-Forwarded-For`, porque podrían ser manipuladas por el cliente si no existe un proxy de confianza correctamente configurado.

La configuración predeterminada es:

```properties
securefindings.rate-limit.max-requests=60
securefindings.rate-limit.window=60s
securefindings.rate-limit.max-tracked-clients=100000
```

También puede configurarse mediante variables de entorno:

```text
SECUREFINDINGS_RATE_LIMIT_MAX_REQUESTS=60
SECUREFINDINGS_RATE_LIMIT_WINDOW=60s
SECUREFINDINGS_RATE_LIMIT_MAX_TRACKED_CLIENTS=100000
```

`max-requests` define la capacidad del cubo de tokens. `window` indica cuánto tarda en reponerse por completo un cubo vacío. Los tokens se recuperan de forma continua: con los valores predeterminados se repone un token por segundo. Cada petición aceptada consume un token; el cliente puede realizar una ráfaga inicial hasta agotar la capacidad y después recibe tokens gradualmente, sin un reinicio brusco en el límite de un intervalo.

`max-tracked-clients` establece el máximo de identidades cuyas cuotas se mantienen a la vez; su valor predeterminado es `100000`. Al alcanzar ese máximo, las identidades nuevas reciben `429` hasta que se limpien cuotas vencidas. Este límite acota la memoria que puede consumir el rate limiter.

Cuando se supera el límite, la API devuelve:

```http
429 Too Many Requests
```

Incluyendo la cabecera:

```http
Retry-After: <segundos>
```

Las respuestas también incluyen:

- `X-RateLimit-Limit`: capacidad total del cubo.
- `X-RateLimit-Remaining`: tokens enteros disponibles tras la petición.
- `X-RateLimit-Reset`: instante Unix, en segundos, en que el cubo volverá a estar lleno.

En una respuesta `429`, `Retry-After` indica el tiempo hasta que se reponga el siguiente token; `X-RateLimit-Reset` señala cuándo se recuperará la capacidad completa.

Ejemplo de respuesta:

```json
{
  "code": "RATE_LIMIT_EXCEEDED",
  "message": "Se ha superado el límite de peticiones",
  "errors": {}
}
```

Además del rate limiting, los cuerpos JSON tienen un tamaño máximo configurable.
El valor predeterminado es `262144` bytes (256 KiB); el límite se puede ajustar
mediante `SECUREFINDINGS_REQUEST_BODY_LIMIT_MAX_BYTES`, hasta un máximo de
`1048576` bytes (1 MiB). Si se supera, la API devuelve `413` con el código
`REQUEST_BODY_TOO_LARGE`.

La importación CSV usa `multipart/form-data` y mantiene sus límites propios:
5 MiB por fichero y 6 MiB para la petición completa.

#### Métricas Prometheus

Las métricas están disponibles en `GET /actuator/prometheus`. El endpoint
requiere un JWT válido del issuer configurado, con la audiencia
`securefindings-api` y uno de estos roles:

- `ADMIN`
- `METRICS_READER`

Este endpoint no requiere el claim `organization_id`. El rol
`METRICS_READER` permite consultar métricas, pero no concede acceso a los
endpoints de negocio.

El rate limiter publica el contador
`securefindings_rate_limit_requests_total`, con la etiqueta `outcome`:

- `allowed`: petición permitida.
- `rate_limited`: petición rechazada por superar el límite.
- `unavailable`: petición rechazada porque Redis no estaba disponible.

Las métricas no incluyen nombres de usuario, organizaciones ni direcciones IP.

##### Monitorización local

El proyecto incluye Prometheus, Grafana y Alertmanager mediante el archivo
`docker-compose.observability.yml` y el perfil `observability`.

Antes de iniciar los servicios:

1. Configura `GRAFANA_ADMIN_PASSWORD` en el archivo local `.env`.
2. En Keycloak, asigna el rol `METRICS_READER` a la cuenta de servicio del
   cliente `securefindings-prometheus`.
3. Guarda el secreto del cliente en
   `.secrets/prometheus-client-secret.txt`. Este archivo contiene una credencial
   y no debe añadirse a Git.
4. Inicia la API en `http://localhost:8080`.

Inicia el stack de monitorización desde PowerShell:

`docker compose -f docker-compose.yml -f docker-compose.observability.yml --profile observability up -d prometheus grafana alertmanager mailpit`

Servicios locales:

| Servicio | URL |
|---|---|
| Prometheus | `http://localhost:9090` |
| Grafana | `http://localhost:3000` |
| Alertmanager | `http://localhost:9093` |
| Mailpit | `http://localhost:8025` |

Prometheus consulta `/actuator/prometheus` usando el flujo OAuth2
`client_credentials` de Keycloak. Alertmanager envía las notificaciones de
prueba a Mailpit, que permite revisarlas en su interfaz web.

### Trazabilidad de peticiones

La API asigna a cada petición un identificador de correlación mediante la cabecera:

```http
X-Request-ID
```

Comportamiento:

- Si el cliente envía un identificador válido, se conserva.
- Si no se envía, la aplicación genera un UUID.
- Si el valor recibido no cumple el formato permitido, se reemplaza.
- El identificador se devuelve en la respuesta HTTP.
- También está disponible en el contexto MDC de los logs.
- Se persiste en los eventos de auditoría generados durante la petición.

Los identificadores recibidos deben contener entre 1 y 64 caracteres alfanuméricos, puntos, guiones o guiones bajos.

Ejemplo:

```http
X-Request-ID: finding-request-123
```

La aplicación utiliza el siguiente patrón de logs:

```properties
logging.pattern.console=%d{yyyy-MM-dd HH:mm:ss.SSS} %-5level [%thread] [requestId=%X{requestId}] %logger{36} - %msg%n
```

Ejemplo:

```text
2026-09-17 10:15:23.421 INFO [http-nio-8080-exec-1] [requestId=finding-request-123] ...
```

El identificador sirve únicamente para correlacionar peticiones y logs. No sustituye la autenticación, la autorización ni la identidad del usuario.

## API REST

### Health check

```text
GET /api/v1/health
```

Este endpoint está disponible sin autenticación y no consume cuota del límite de peticiones.

### Probes de despliegue

Además de `GET /api/v1/health`, la aplicación ofrece pruebas para comprobar su disponibilidad:

| Método | Endpoint | Comprobación |
|---|---|---|
| `GET` | `/livez` | Estado interno de la aplicación. |
| `GET` | `/readyz` | Estado de la aplicación, PostgreSQL y Redis. |
| `GET` | `/actuator/health/liveness` | Equivalente a `/livez`. |
| `GET` | `/actuator/health/readiness` | Equivalente a `/readyz`. |

Las pruebas públicas devuelven únicamente el estado, sin mostrar componentes ni detalles. El endpoint global `/actuator/health` requiere autenticación.

### Hallazgos

| Método | Endpoint | Descripción | Rol |
|---|---|---|---|
| `GET` | `/api/v1/findings` | Lista hallazgos paginados | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/{id}` | Obtiene un hallazgo | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/summary` | Resume hallazgos por estado y severidad | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/export` | Exporta hallazgos filtrados a CSV | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/overdue` | Lista hallazgos vencidos abiertos o en curso | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/overdue/export` | Exporta los hallazgos vencidos a CSV | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/overdue/summary` | Resume hallazgos vencidos por estado y severidad | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/import/template` | Descarga la plantilla CSV de importación | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/trends` | Agrupa por severidad y periodo temporal | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/due-soon` | Lista hallazgos abiertos o en curso con vencimiento en los próximos 1 a 90 días, permite filtrar por severidad y activo | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/due-soon/summary` | Resume próximos vencimientos por estado y severidad | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/findings/due-soon/export` | Exporta próximos vencimientos a CSV, con límite de 1.000 filas | `ANALYST`, `ADMIN` |
| `POST` | `/api/v1/findings/import` | Importa hallazgos desde un CSV validado por fila | `ANALYST`, `ADMIN` |
| `POST` | `/api/v1/findings` | Crea un hallazgo; admite la fecha límite opcional `dueAt` | `ANALYST`, `ADMIN` |
| `PUT` | `/api/v1/findings/{id}` | Actualiza los datos y la fecha límite del hallazgo | `ANALYST`, `ADMIN` |
| `PATCH` | `/api/v1/findings/{id}/status` | Actualiza el estado | `ANALYST`, `ADMIN` |
| `PATCH` | `/api/v1/findings/due-at/bulk` | Actualiza de forma atómica la fecha límite de hasta 100 hallazgos | `ANALYST`, `ADMIN` |
| `DELETE` | `/api/v1/findings/{id}` | Elimina un hallazgo | `ADMIN` |

#### Tendencia temporal de hallazgos

`GET /api/v1/findings/trends` agrupa por severidad los hallazgos creados en
cada periodo UTC. Acepta `DAY`, `WEEK` o `MONTH` en `interval`; si se omite, se
usa `DAY`. Las semanas comienzan el lunes.

`from` es inclusivo y `to` exclusivo. Ambos son obligatorios y deben estar en
formato ISO-8601. El rango máximo es de 366 días. Los periodos vacíos se
devuelven con total y recuentos por severidad a cero. Se puede limitar la
consulta a un activo mediante `assetId`.

```text
GET /api/v1/findings/trends?from=2026-01-01T00:00:00Z&to=2026-02-01T00:00:00Z&interval=WEEK
```

#### Hallazgos vencidos

`GET /api/v1/findings/overdue` devuelve hallazgos de la organización actual cuya
fecha `dueAt` es anterior o igual a la hora actual. Solo incluye los estados
`OPEN` e `IN_PROGRESS`. Se ordena por `dueAt ASC` e `id ASC`.

Admite `page` desde `0` y `size` entre `1` y `100`.

```text
GET /api/v1/findings/overdue?page=0&size=20
```

`GET /api/v1/findings/overdue/summary` devuelve el total de hallazgos vencidos
y los recuentos agrupados por estado y severidad. Incluye `asOf`, la hora en UTC
en que se calculó el resumen. Los estados y severidades sin resultados aparecen
con recuento `0`.

`GET /api/v1/findings/overdue/export` descarga
`securefindings-overdue-findings.csv` en UTF-8. Incluye los hallazgos vencidos
`OPEN` e `IN_PROGRESS` de la organización actual, ordenados por fecha límite e
identificador. Las celdas se neutralizan frente a fórmulas en hojas de cálculo y
la respuesta incluye `Cache-Control: no-store`.

La exportación admite hasta 1.000 hallazgos. Si se supera el límite, responde
`413` con el código `EXPORT_LIMIT_EXCEEDED`.

#### Hallazgos próximos a vencer

`GET /api/v1/findings/due-soon` devuelve hallazgos `OPEN` e `IN_PROGRESS` de la
organización actual cuya fecha límite sea posterior a la hora actual y esté
dentro de la ventana solicitada. El resultado se ordena por `dueAt ASC` e `id
ASC`.

El parámetro `days` acepta valores entre `1` y `90`; su valor predeterminado es
`7`. La paginación admite `page` desde `0` y `size` entre `1` y `100`.

```text
GET /api/v1/findings/due-soon?days=7&page=0&size=20
```

`GET /api/v1/findings/due-soon/summary` devuelve el total de hallazgos
próximos a vencer y sus recuentos agrupados por estado y severidad. Incluye
`asOf` y `dueAtUntil`, que indican los límites de la ventana calculada.

```text
GET /api/v1/findings/due-soon/summary?days=7
```

`GET /api/v1/findings/due-soon/export` descarga
`securefindings-due-soon-findings.csv` en UTF-8. Incluye los hallazgos `OPEN` e
`IN_PROGRESS` de la organización actual dentro de la ventana indicada. El CSV
se ordena por fecha límite e identificador, neutraliza las celdas que pudieran
ejecutarse como fórmulas y responde con `Cache-Control: no-store`.

La exportación admite hasta 1.000 hallazgos. Si se supera el límite, responde
`413` con el código `EXPORT_LIMIT_EXCEEDED`.

```text
GET /api/v1/findings/due-soon/export?days=7
```

Admite los filtros opcionales `severity` y `assetId`. Se pueden combinar con
`days`, `page` y `size`. `severity` acepta los valores del enum de severidad y
`assetId` debe ser un UUID. La consulta mantiene el aislamiento por organización;
si el activo no pertenece a la organización actual, no se devuelven hallazgos
asociados a ese activo.

```text
GET /api/v1/findings/due-soon?days=14&severity=HIGH&assetId=00000000-0000-0000-0000-000000000101
```

### Activos

| Método | Endpoint | Descripción | Rol |
|---|---|---|---|
| `GET` | `/api/v1/assets` | Lista activos con paginación y filtros | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/{id}` | Consulta un activo | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/export` | Exporta activos filtrados a CSV | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/import/template` | Descarga la plantilla CSV de importación | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/{id}/audit` | Consulta el historial paginado del activo | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/summary` | Resume activos por estado, tipo, entorno y criticidad | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/risk-ranking` | Lista activos por hallazgos abiertos; admite filtros de entorno y criticidad | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/risk-ranking/export` | Exporta a CSV el ranking filtrado, con límite de 1.000 filas | `ANALYST`, `ADMIN` |
| `POST` | `/api/v1/assets` | Crea un activo | `ADMIN` |
| `POST` | `/api/v1/assets/import` | Importa activos desde un CSV validado por fila | `ADMIN` |
| `PATCH` | `/api/v1/assets/{id}` | Actualiza, archiva o reactiva un activo | `ADMIN` |
| `PATCH` | `/api/v1/assets/status/bulk` | Cambia el estado de hasta 100 activos de forma atómica | `ADMIN` |
| `DELETE` | `/api/v1/assets/{id}` | Elimina un activo sin hallazgos asociados | `ADMIN` |

#### Actualización masiva del estado

`PATCH /api/v1/assets/status/bulk` archiva o reactiva entre 1 y 100 activos
de la organización actual. La operación valida todos los identificadores antes
de guardar cambios. Si alguno no existe en esa organización, se devuelve `404`
y no se modifica ningún activo.

```json
{
  "assetIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ],
  "status": "ARCHIVED"
}
```

#### Resumen del inventario

`GET /api/v1/assets/summary` devuelve el total y los recuentos agrupados por
estado, tipo, entorno y criticidad para la organización actual. Cada grupo
incluye todos los valores posibles, también los que tienen recuento cero.

Acepta `createdFrom` y `createdTo` como fechas ISO-8601 inclusivas. Si se envían
ambas, la fecha inicial debe ser anterior o igual a la final.

```text
GET /api/v1/assets/summary?createdFrom=2026-10-01T00:00:00Z&createdTo=2026-10-31T23:59:59Z
```

#### Ranking de riesgo por activo

`GET /api/v1/assets/risk-ranking` devuelve los activos activos que tienen
hallazgos `OPEN` o `IN_PROGRESS` en la organización actual. La posición se
calcula sobre el ranking completo, también al consultar páginas posteriores.

El orden prioriza el número de hallazgos `CRITICAL`, luego `HIGH`, `MEDIUM` y
`LOW`. Los empates se resuelven por nombre e identificador del activo. La
respuesta incluye la criticidad del activo y los recuentos por severidad.

Admite `page` desde `0` y `size` entre `1` y `100`. También acepta estos filtros
opcionales:

| Parámetro | Valores | Descripción |
|---|---|---|
| `environment` | `PRODUCTION`, `STAGING`, `TEST`, `DEVELOPMENT`, `OTHER` | Entorno del activo. |
| `criticality` | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` | Criticidad del activo. |

Ejemplo:

```text
GET /api/v1/assets/risk-ranking?page=0&size=20&environment=PRODUCTION&criticality=CRITICAL
```

Ejemplo de respuesta:

```json
{
  "content": [
    {
      "position": 1,
      "assetId": "22222222-2222-2222-2222-222222222222",
      "assetName": "API de pagos",
      "assetIdentifier": "https://payments.example.test",
      "criticality": "CRITICAL",
      "openFindingCount": 4,
      "criticalFindingCount": 2,
      "highFindingCount": 1,
      "mediumFindingCount": 1,
      "lowFindingCount": 0
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

La descarga `GET /api/v1/assets/risk-ranking/export` aplica los mismos filtros
`environment` y `criticality` y devuelve un CSV UTF-8. La exportación está
limitada a 1.000 filas; si se supera el límite, responde `413` con el código
`ASSET_EXPORT_LIMIT_EXCEEDED`.

```text
GET /api/v1/assets/risk-ranking/export?environment=PRODUCTION&criticality=CRITICAL
```

#### Auditoría de activos

`GET /api/v1/assets/{id}/audit` devuelve el historial del activo dentro de la
organización asociada al token. El historial también está disponible después de
eliminar el activo.

| Parámetro | Descripción |
|---|---|
| `page` | Número de página, empezando en `0`. |
| `size` | Eventos por página, entre `1` y `100`. |
| `action` | Acción: `CREATED`, `UPDATED`, `ARCHIVED`, `RESTORED` o `DELETED`. |
| `requestId` | Filtra por el identificador de petición. |
| `actor` | Filtra por el usuario que realizó la operación. |
| `occurredFrom` | Fecha inicial inclusiva en formato ISO-8601. |
| `occurredTo` | Fecha final inclusiva en formato ISO-8601. |

La organización se obtiene del token. No se acepta `organizationId` como filtro
de autorización.

Ejemplo:

```text
GET /api/v1/assets/22222222-2222-2222-2222-222222222222/audit?page=0&size=20&action=ARCHIVED
```

#### Crear un activo

`POST /api/v1/assets` crea el activo en la organización del token.

```json
{
  "name": "API de pagos",
  "identifier": "https://payments.example.test",
  "type": "API",
  "environment": "PRODUCTION",
  "criticality": "HIGH"
}
```

#### Importación CSV de activos

`GET /api/v1/assets/import/template` descarga la plantilla UTF-8
`assets-import-template.csv`, con esta cabecera:

```text
name,identifier,type,environment,criticality
```

La importación utiliza `multipart/form-data` y el campo `file`. Solo los
usuarios con rol `ADMIN` pueden importar activos. La plantilla está disponible
para `ANALYST` y `ADMIN`.

```powershell
curl.exe --request POST "http://localhost:8080/api/v1/assets/import" `
  --header "Authorization: Bearer $env:TOKEN" `
  --form "file=@activos.csv;type=text/csv"
```

Ejemplo de CSV:

```csv
name,identifier,type,environment,criticality
"API de pagos","https://payments.example.test",API,PRODUCTION,HIGH
```

Las cinco columnas son obligatorias y deben aparecer en ese orden. `type`
acepta `APPLICATION`, `API`, `SERVER`, `DATABASE`, `REPOSITORY` u
`OTHER`. `environment` acepta `PRODUCTION`, `STAGING`, `TEST`,
`DEVELOPMENT` u `OTHER`. `criticality` acepta `LOW`, `MEDIUM`,
`HIGH` o `CRITICAL`. Los valores de enumeración no distinguen mayúsculas.

El fichero debe estar codificado en UTF-8; se acepta la marca BOM. Se permiten
campos entrecomillados, comas, comillas escapadas y saltos de línea dentro de
campos. El límite es de 5 MiB y 1.000 filas de datos.

Los identificadores deben ser únicos dentro de la organización y también dentro
del fichero, sin distinguir mayúsculas. La operación valida todas las filas
antes de crear activos. Si hay errores, no crea ninguno y devuelve `422` con
la fila, el campo y el motivo. Si la validación termina correctamente, devuelve
`201` con los IDs creados. Cada activo creado registra el evento de auditoría
`CREATED`.

Puedes validar el archivo sin guardar activos usando `dryRun=true`:

```powershell
curl.exe --request POST "http://localhost:8080/api/v1/assets/import?dryRun=true" `
  --header "Authorization: Bearer $env:TOKEN" `
  --form "file=@activos.csv;type=text/csv"
```

El modo de validación responde `200`, incluye el número de filas validadas y
devuelve `assetIds` vacío.

Ejemplo de respuesta `200`:

```json
{
  "importedCount": 0,
  "validatedCount": 1,
  "dryRun": true,
  "assetIds": [],
  "errors": []
}
```

#### Exportar activos a CSV

`GET /api/v1/assets/export` descarga `securefindings-assets.csv` con los activos
de la organización actual. Acepta filtros opcionales:

| Parámetro | Descripción |
|---|---|
| `q` | Busca por nombre o identificador; máximo 100 caracteres. |
| `type` | Tipo del activo. |
| `environment` | Entorno del activo. |
| `criticality` | Criticidad del activo. |
| `status` | Estado `ACTIVE` o `ARCHIVED`. |

El resultado se ordena por `name ASC` e `id ASC`. El archivo UTF-8 contiene las
columnas `id`, `name`, `identifier`, `type`, `environment`, `criticality`,
`status`, `createdAt` y `updatedAt`. Las celdas se escapan y neutralizan para
evitar la inyección de fórmulas en hojas de cálculo. La respuesta incluye
`Cache-Control: no-store`.

La exportación admite hasta 1.000 activos. Si hay más, responde `413`:

```json
{
  "code": "ASSET_EXPORT_LIMIT_EXCEEDED",
  "message": "La exportación supera el máximo de 1000 activos",
  "errors": {
    "limit": "1000"
  }
}
```

#### Resumen de hallazgos

`GET /api/v1/findings/summary` devuelve los recuentos de hallazgos agrupados por estado y severidad
para la organización del token. Admite filtros opcionales por fechas y por activo.
Los hallazgos de otras organizaciones no aparecen en el resultado.

| Parámetro | Descripción |
|---|---|
| `createdFrom` | Fecha de creación inicial inclusiva, en formato ISO-8601. |
| `createdTo` | Fecha de creación final inclusiva, en formato ISO-8601. |
| `assetId` | UUID del activo por el que filtrar. |

Ejemplo:

```text
GET /api/v1/findings/summary?assetId=22222222-2222-2222-2222-222222222222
```

#### Exportación CSV

`GET /api/v1/findings/export` descarga los hallazgos de la organización actual
como `securefindings.csv`. Acepta los filtros `q`, `severity`, `status`,
`createdFrom`, `createdTo` y `assetId`. El orden es `createdAt DESC` e `id ASC`.

El archivo incluye las columnas `id`, `title`, `description`, `severity`,
`status`, `createdAt`, `updatedAt`, `assetId` y `dueAt`. Las columnas `assetId`
y `dueAt` quedan vacías cuando el hallazgo no tiene esos valores.

Se descarga como `text/csv; charset=UTF-8`, con nombre `securefindings.csv` y la cabecera
`Cache-Control: no-store`.

La exportación admite hasta 1.000 filas. Si los filtros coinciden con más
resultados, la API devuelve `413` con el código `EXPORT_LIMIT_EXCEEDED` y el
límite en `errors.limit`:

```json
{
  "code": "EXPORT_LIMIT_EXCEEDED",
  "message": "La exportación supera el máximo de 1000 hallazgos",
  "errors": {
    "limit": "1000"
  }
}
```

#### Importación CSV

`GET /api/v1/findings/import/template` descarga la plantilla UTF-8
`findings-import-template.csv`, con esta cabecera:

```text
title,description,severity,assetId,dueAt
```

Envía el fichero mediante `multipart/form-data`, usando el campo `file`:

```powershell
curl.exe --request POST "http://localhost:8080/api/v1/findings/import" `
  --header "Authorization: Bearer $env:TOKEN" `
  --form "file=@hallazgos.csv;type=text/csv"
```

Ejemplo de CSV:

```csv
title,description,severity,assetId,dueAt
"SQL Injection","Entrada, sin validar",HIGH,,2026-12-01T09:00:00Z
```

Las columnas deben aparecer en el orden indicado. `severity` acepta `LOW`,
`MEDIUM`, `HIGH` o `CRITICAL`. `assetId` y `dueAt` son opcionales. La fecha
límite debe tener formato ISO-8601. El activo indicado debe pertenecer a la
organización actual y no estar archivado.

Se aceptan campos entrecomillados, comas, comillas escapadas y saltos de línea
en las descripciones. El fichero puede tener hasta 5 MiB y 1.000 filas.

La importación es atómica: si hay errores, no se crea ningún hallazgo. La
respuesta `422` informa de la fila, el campo y el motivo. Si todas las filas son
válidas, devuelve `201` con los identificadores creados. Cada hallazgo genera
el evento de auditoría `CREATED`.

La plantilla de importación es distinta del CSV de exportación: no incluye IDs,
estado ni fechas de auditoría.

Antes de importar, puedes validar el fichero sin guardar datos usando
`dryRun=true`:

```powershell
curl.exe --request POST "http://localhost:8080/api/v1/findings/import?dryRun=true" `
  --header "Authorization: Bearer $env:TOKEN" `
  --form "file=@hallazgos.csv;type=text/csv"
```

Ejemplo de respuesta `201`:

```json
{
  "importedCount": 1,
  "findingIds": [
    "55555555-5555-5555-5555-555555555555"
  ],
  "errors": []
}
```

Ejemplo de respuesta `422`:

```json
{
  "importedCount": 0,
  "findingIds": [],
  "errors": [
    {
      "rowNumber": 3,
      "field": "severity",
      "message": "La severidad debe ser uno de: LOW, MEDIUM, HIGH, CRITICAL"
    }
  ]
}
```

Ejemplo de respuesta `200` en modo de validación:

```json
{
  "importedCount": 0,
  "validatedCount": 1,
  "dryRun": true,
  "findingIds": [],
  "errors": []
}
```

Ejemplo de respuesta `201` al importar:

```json
{
  "importedCount": 1,
  "validatedCount": 1,
  "dryRun": false,
  "findingIds": [
    "66666666-6666-6666-6666-666666666666"
  ],
  "errors": []
}
```

### Organizaciones

| Método | Endpoint | Descripción | Rol |
|---|---|---|---|
| `GET` | `/api/v1/organizations` | Lista organizaciones de forma paginada | `ADMIN` |
| `GET` | `/api/v1/organizations/{id}` | Consulta una organización por identificador | `ADMIN` |
| `GET` | `/api/v1/organizations/current` | Consulta la organización asociada al token | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/organizations/current/dashboard` | Devuelve la organización, el inventario, los hallazgos, los vencidos y los próximos a vencer en 7 días | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/organizations/current/audit/assets` | Consulta la auditoría de activos de la organización actual | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/organizations/current/audit/assets/export` | Exporta la auditoría filtrada de activos a CSV | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/organizations/current/audit` | Consulta la auditoría de hallazgos de la organización actual | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/organizations/current/audit/export` | Exporta la auditoría de hallazgos filtrada a CSV | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/organizations/{id}/status-audit` | Consulta los cambios de estado con filtros y paginación | `ADMIN` |
| `GET` | `/api/v1/organizations/{id}/status-audit/export` | Exporta la auditoría de estado filtrada a CSV | `ADMIN` |
| `POST` | `/api/v1/organizations` | Crea una organización | `ADMIN` |
| `PATCH` | `/api/v1/organizations/{id}` | Actualiza el nombre visible de una organización | `ADMIN` |
| `PATCH` | `/api/v1/organizations/current` | Actualiza el nombre visible de la organización | `ADMIN` |
| `PATCH` | `/api/v1/organizations/{id}/status` | Suspende o reactiva una organización | `ADMIN` |
| `PATCH` | `/api/v1/findings/status/bulk` | Actualiza en una operación atómica el estado de hasta 100 hallazgos | `ANALYST`, `ADMIN` |
| `DELETE` | `/api/v1/organizations/{id}` | Elimina una organización vacía | `ADMIN` |

#### Listar organizaciones

`GET /api/v1/organizations` devuelve el directorio global de organizaciones y
solo está disponible para el rol `ADMIN`. La respuesta se pagina con orden
`name ASC` e `id ASC`.

| Parámetro | Valor predeterminado | Límites |
|---|---:|---|
| `page` | `0` | Mayor o igual que `0` |
| `size` | `20` | Entre `1` y `100` |
| `q` | Sin filtro | Hasta 100 caracteres; busca por nombre o slug sin distinguir mayúsculas |

##### Exportar la auditoría de estado

`GET /api/v1/organizations/{id}/status-audit/export` genera un CSV UTF-8 con los
mismos filtros de acción, actor, `requestId` y fechas. La exportación admite
hasta 1.000 eventos; si el resultado supera el límite, responde `413` con el
código `ORGANIZATION_STATUS_AUDIT_EXPORT_LIMIT_EXCEEDED`. La respuesta usa
`Cache-Control: no-store` y el nombre
`securefindings-organization-status-audit.csv`.

El CSV incluye las columnas `id`, `organizationId`, `action`, `actor`,
`occurredAt`, `requestId` y `reason`. El motivo aparece vacío en los eventos
históricos que no lo tenían registrado.

```text
GET /api/v1/organizations/00000000-0000-0000-0000-000000000001/status-audit/export?action=SUSPENDED&occurredFrom=2026-11-01T00:00:00Z&occurredTo=2026-11-30T23:59:59Z
```

#### Consultar una organización

`GET /api/v1/organizations/{id}` devuelve una organización por su UUID. Solo
está disponible para el rol `ADMIN`. Si el UUID no existe, la API responde
`404 ORGANIZATION_NOT_FOUND`.

#### Actualizar una organización

`PATCH /api/v1/organizations/{id}` actualiza el nombre visible de una
organización y requiere el rol `ADMIN`. El UUID, el slug y la fecha de creación
se mantienen. El cuerpo utiliza el mismo formato que la actualización de la
organización actual:

```json
{
  "name": "Acme Security Europe"
}
```

#### Crear una organización

`POST /api/v1/organizations` crea una organización y devuelve `201 Created`, el
recurso en el cuerpo y su URL en la cabecera `Location`. La operación requiere
el rol `ADMIN`.

```json
{
  "name": "Acme Security",
  "slug": "acme-security"
}
```

#### Eliminar una organización

`DELETE /api/v1/organizations/{id}` elimina una organización solo si no tiene
hallazgos, comentarios ni eventos de auditoría asociados. La operación requiere
`ADMIN` y devuelve `204 No Content` si se completa. Si conserva datos, devuelve
`409 ORGANIZATION_HAS_ASSOCIATED_DATA`; la API no elimina ni modifica esos datos.

El nombre es obligatorio y admite hasta 150 caracteres. El slug es obligatorio,
único y admite hasta 100 caracteres; solo puede contener letras minúsculas,
números y guiones simples entre segmentos. Si ya existe, la API devuelve
`409 ORGANIZATION_SLUG_ALREADY_EXISTS`.

#### Organización actual

El cuerpo de la petición PATCH contiene el nombre, con un máximo de 150 caracteres:

```json
{
  "name": "Secure Findings Europe"
}
```

#### Panel de la organización actual

`GET /api/v1/organizations/current/dashboard` devuelve en una sola respuesta
la organización del token, el resumen del inventario, el resumen de hallazgos,
el resumen de vencidos y el resumen de próximos vencimientos de los siguientes
siete días. Los recuentos se calculan dentro de la organización actual.

El endpoint está disponible para los roles `ANALYST` y `ADMIN`.

```text
GET /api/v1/organizations/current/dashboard
```

La respuesta contiene los mismos campos que los endpoints de resumen existentes:

```json
{
  "organization": {
    "id": "11111111-1111-1111-1111-111111111111",
    "name": "SecureFindings",
    "slug": "securefindings",
    "status": "ACTIVE"
  },
  "assets": {
    "total": 5,
    "byStatus": {
      "ACTIVE": 4,
      "ARCHIVED": 1
    }
  },
  "findings": {
    "total": 10,
    "byStatus": {
      "OPEN": 7
    },
    "bySeverity": {
      "HIGH": 5
    }
  },
  "overdueFindings": {
    "asOf": "2026-12-01T10:00:00Z",
    "total": 2,
    "byStatus": {
      "OPEN": 2
    },
    "bySeverity": {
      "CRITICAL": 2
    }
  }
  "dueSoonFindings": {
    "asOf": "2026-12-01T10:00:00Z",
    "dueAtUntil": "2026-12-08T10:00:00Z",
    "total": 3,
    "byStatus": {
      "OPEN": 2,
      "IN_PROGRESS": 1,
      "RESOLVED": 0,
      "FALSE_POSITIVE": 0
    },
    "bySeverity": {
      "LOW": 0,
      "MEDIUM": 1,
      "HIGH": 2,
      "CRITICAL": 0
    }
  }
}
```

#### Suspender o reactivar una organización

`PATCH /api/v1/organizations/{id}/status` requiere el rol `ADMIN`. Suspender una
organización bloquea las peticiones que usan su claim `organization_id`. Sus
datos se conservan. Un administrador puede reactivarla desde la administración
global.

El cuerpo debe incluir `status` y `reason`. El motivo es obligatorio, debe
tener entre 10 y 500 caracteres después de eliminar los espacios exteriores y
queda registrado en la auditoría del cambio.

```json
{
  "status": "SUSPENDED",
  "reason": "Incidente confirmado por revisión"
}
```

#### Auditoría de estado de organizaciones

`GET /api/v1/organizations/{id}/status-audit` devuelve los eventos de
suspensión y reactivación de una organización. Requiere el rol `ADMIN`.
Los resultados se ordenan por fecha e identificador descendentes.

Cada evento incluye la acción, el actor, la fecha, el `requestId` cuando está
disponible y el motivo del cambio. Los eventos creados antes de guardar motivos
pueden devolver `reason` como `null`.

| Parámetro | Descripción |
|---|---|
| `page` | Página desde `0`; predeterminado `0`. |
| `size` | Eventos por página, entre `1` y `100`; predeterminado `20`. |
| `action` | `SUSPENDED` o `REACTIVATED`. |
| `requestId` | Coincidencia exacta; entre 1 y 64 caracteres, empieza por una letra o número y admite letras, números, `.`, `_` y `-`. |
| `actor` | Coincidencia exacta; máximo 255 caracteres. |
| `occurredFrom` | Fecha y hora ISO-8601 inclusiva. |
| `occurredTo` | Fecha y hora ISO-8601 inclusiva. |

Si se envían ambas fechas, `occurredFrom` debe ser anterior o igual a
`occurredTo`; en caso contrario, la API responde `400 VALIDATION_ERROR`.

```text
GET /api/v1/organizations/00000000-0000-0000-0000-000000000001/status-audit?action=SUSPENDED&actor=admin&occurredFrom=2026-10-01T00:00:00Z&occurredTo=2026-10-31T23:59:59Z
```

### Parámetros del listado

Endpoint:

```text
GET /api/v1/findings
```

Parámetros disponibles:

| Parámetro | Obligatorio | Valor predeterminado | Descripción |
|---|---:|---:|---|
| `page` | No | `0` | Número de página. Empieza en `0`. |
| `size` | No | `20` | Elementos por página. Valores entre `1` y `100`. |
| `q` | No | — | Busca en título y descripción. Máximo `100` caracteres. |
| `severity` | No | — | Filtra por severidad. |
| `status` | No | — | Filtra por estado. |
| `sortBy` | No | `createdAt` | Campo permitido para ordenar. |
| `direction` | No | `DESC` | Dirección `ASC` o `DESC`. |
| `createdFrom` | No | — | Fecha de creación inicial inclusiva, en formato ISO-8601. |
| `createdTo` | No | — | Fecha de creación final inclusiva, en formato ISO-8601. |
| `assetId` | No | — | UUID del activo asociado al hallazgo. |

Ejemplo:

```text
GET /api/v1/findings?page=0&size=20&q=SQL&severity=HIGH&status=OPEN&sortBy=title&direction=ASC
```

Los filtros de fecha se pueden combinar con los demás parámetros. Se aceptan
instantes ISO-8601, por ejemplo:

```text
GET /api/v1/findings?createdFrom=2026-10-01T00:00:00Z&createdTo=2026-10-17T23:59:59Z
```

La respuesta paginada contiene:

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0,
  "first": true,
  "last": true
}
```

#### Actualización masiva de estados

`PATCH /api/v1/findings/status/bulk` permite actualizar entre 1 y 100 hallazgos
de la organización actual. El lote se procesa de forma atómica: si falta un
hallazgo o alguna transición no está permitida, no se actualiza ninguno.

Cada transición genera un evento `STATUS_CHANGED` con `previousStatus` y
`newStatus`. Si el hallazgo ya tiene el estado solicitado, se conserva el evento
`UPDATED` sin esos campos.

```json
{
  "findingIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ],
  "status": "IN_PROGRESS"
}
```

#### Actualización masiva de fechas límite

`PATCH /api/v1/findings/due-at/bulk` permite asignar una misma fecha límite
a entre 1 y 100 hallazgos de la organización actual. La operación es atómica,
rechaza identificadores duplicados y registra un evento `UPDATED` por cada
hallazgo actualizado. Si falta un hallazgo o pertenece a otra organización,
no se actualiza ninguno.

```json
{
  "findingIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ],
  "dueAt": "2026-12-20T10:00:00Z"
}
```

### Endpoints de auditoría

Endpoint:

```text
GET /api/v1/findings/{findingId}/audit
```

Permite consultar el historial paginado de un hallazgo.

Parámetros:

| Parámetro | Obligatorio | Valor predeterminado | Descripción |
|---|---:|---:|---|
| `page` | No | `0` | Número de página. |
| `size` | No | `20` | Elementos por página. Valores entre `1` y `100`. |
| `action` | No | — | `CREATED`, `UPDATED`, `DELETED` o `COMMENTED`. |
| `requestId` | No | — | Identificador de petición válido, máximo `64` caracteres. |
| `actor` | No | — | Filtra por actor responsable mediante coincidencia exacta. Máximo `255` caracteres. |
| `occurredFrom` | No | — | Fecha y hora inicial inclusiva, en formato ISO-8601. |
| `occurredTo` | No | — | Fecha y hora final inclusiva, en formato ISO-8601. |

Ejemplo sin filtros:

```text
GET /api/v1/findings/3bfa1ad2-eee1-4ea5-ba7c-16b47d1da147/audit?page=0&size=20
```

Ejemplo filtrado:

```text
GET /api/v1/findings/3bfa1ad2-eee1-4ea5-ba7c-16b47d1da147/audit?action=UPDATED&requestId=audit-request-123
```

Los filtros siempre se aplican dentro de la organización asociada al token JWT.

#### Auditoría de activos de la organización

`GET /api/v1/organizations/current/audit/assets` devuelve los eventos de activos
de la organización asociada al token.

| Parámetro | Descripción |
|---|---|
| `page` | Número de página, empezando en `0`. |
| `size` | Eventos por página, entre `1` y `100`. |
| `action` | Acción: `CREATED`, `UPDATED`, `ARCHIVED`, `RESTORED` o `DELETED`. |
| `requestId` | Identificador de petición; máximo 64 caracteres. |
| `actor` | Usuario responsable; máximo 255 caracteres. |
| `occurredFrom` | Fecha inicial inclusiva en formato ISO-8601. |
| `occurredTo` | Fecha final inclusiva en formato ISO-8601. |

La organización se obtiene del token. No se acepta `organizationId` como filtro
de autorización.

Ejemplo:

```text
GET /api/v1/organizations/current/audit/assets?page=0&size=20&action=ARCHIVED
```

### Endpoints de comentarios

Crear un comentario:

```text
POST /api/v1/findings/{findingId}/comments
```

Ejemplo de petición:

```json
{
  "content": "Se ha corregido la validación de la entrada"
}
```

Consultar comentarios:

```text
GET /api/v1/findings/{findingId}/comments?page=0&size=20
```

Editar un comentario:

```text
PUT /api/v1/findings/{findingId}/comments/{commentId}
```

Ejemplo de petición:

```json
{
  "content": "Contenido corregido"
}
```

Solo el autor o un usuario `ADMIN` pueden editarlo. Si el comentario no pertenece
al hallazgo y organización actuales, la API responde `404 COMMENT_NOT_FOUND`

Consultar el historial de ediciones:

```text
GET /api/v1/findings/{findingId}/comments/{commentId}/history?page=0&size=20
```

El CSV incluye el contenido anterior y nuevo, el editor, la fecha y el `requestId`.
La descarga se limita a 1.000 revisiones; si se supera el límite, la API responde
`413 EXPORT_LIMIT_EXCEEDED`

Exportar el historial a CSV:

```text
GET /api/v1/findings/{findingId}/comments/{commentId}/history/export
```

## Respuestas de error

Las respuestas de error utilizan un formato uniforme:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "La petición contiene datos no válidos",
  "errors": {
    "title": "El título es obligatorio"
  }
}
```

Además, las respuestas incluyen la cabecera:

```http
X-Request-ID: <identificador>
```

Esto permite relacionar una respuesta de error con los logs de la aplicación.

Errores principales:

| HTTP | Código | Situación |
|---:|---|---|
| `400` | `VALIDATION_ERROR` | Datos o parámetros inválidos |
| `401` | `UNAUTHORIZED` | Token ausente o inválido |
| `403` | `FORBIDDEN` | Usuario sin permisos suficientes |
| `404` | `FINDING_NOT_FOUND` | Hallazgo no disponible para la organización |
| `409` | `INVALID_STATUS_TRANSITION` | Transición de estado no permitida |
| `413` | `REQUEST_BODY_TOO_LARGE` | El cuerpo JSON supera el tamaño máximo permitido |
| `429` | `RATE_LIMIT_EXCEEDED` | Límite de peticiones superado |
| `500` | Error interno | Error no controlado |

Los errores de ordenación inválida se responden con `400`:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "La petición contiene datos no válidos",
  "errors": {
    "sortBy": "El campo de ordenación no está permitido"
  }
}
```

Los errores de acción de auditoría inválida también se responden con `400`.

## Documentación OpenAPI

La API dispone de documentación OpenAPI y Swagger UI:

```text
http://localhost:8080/swagger-ui/index.html
```

Especificación OpenAPI:

```text
http://localhost:8080/v3/api-docs
```

Las operaciones protegidas requieren un token Bearer JWT.

## Autenticación y autorización

La aplicación funciona como un OAuth2 Resource Server.

El cliente debe enviar:

```http
Authorization: Bearer <token>
```

Para las operaciones de hallazgos, comentarios, auditoría y las rutas
`/api/v1/organizations/current`, el token debe incluir `organization_id` con el
UUID de una organización existente. Las operaciones globales del directorio
(`GET` y `POST /api/v1/organizations`, además de `GET` y `PATCH`
`/api/v1/organizations/{id}`) requieren `ADMIN` y no dependen de
`organization_id`. El claim `preferred_username` se utiliza como actor en los
eventos de auditoría.

El token para `GET /actuator/prometheus` debe pertenecer al issuer configurado,
incluir la audiencia `securefindings-api` y tener el rol `ADMIN` o
`METRICS_READER`. Este endpoint no requiere `organization_id`; el rol
`METRICS_READER` no concede acceso a las operaciones de negocio de la API.

Los roles se obtienen desde Keycloak:

- `ANALYST`: puede consultar, crear y modificar hallazgos.
- `ADMIN`: puede realizar todas las operaciones sobre hallazgos, incluida la
  eliminación, y administrar el directorio de organizaciones.

La API valida también la audiencia del access token. El claim `aud` debe incluir `securefindings-api`, configurada mediante la variable `JWT_AUDIENCE`.

La aplicación no utiliza sesiones ni autenticación mediante formulario:

```text
SessionCreationPolicy.STATELESS
```

La protección CSRF se ignora únicamente en las rutas REST:

```text
/api/v1/**
```

Fuera de esas rutas, CSRF permanece activo.

Para comprobar la autenticación local, ejecuta el smoke test con la API en marcha
y un access token recién copiado al portapapeles:

```powershell
.\scripts\verificar-autenticacion.ps1
```

### Obtener un token para pruebas locales

El script `scripts/obtener-token.ps1` inicia sesión en Keycloak mediante
Authorization Code con PKCE `S256`, comprueba la audiencia `securefindings-api`
y copia el access token al portapapeles.

El realm importado configura el cliente `securefindings-cli` con Standard Flow,
PKCE `S256`, Direct Access Grants desactivado y esta URI de redirección:
`http://127.0.0.1:8765/callback/`.

```powershell
.\scripts\obtener-token.ps1
```

### Rate limiting

La API aplica un token bucket distribuido mediante Redis a las rutas
`/api/v1/**`, excepto `/api/v1/health`. La sección **“Limitación de peticiones”**
describe cómo se identifica cada cliente, cómo se configura el límite y qué
respuestas devuelve la API cuando se alcanza la cuota o Redis no está disponible.

## Tecnologías

- Java 21.
- Maven.
- Spring Boot.
- Spring Web MVC.
- Spring Data JPA.
- Spring Security.
- OAuth2 Resource Server.
- JWT.
- Keycloak.
- PostgreSQL.
- Flyway.
- Docker Compose.
- JUnit.
- Mockito.
- MockMvc.
- OpenAPI y Swagger UI.
- GitHub Actions.
- CodeQL.

## Estructura del proyecto

```text
src/
├── main/
│   ├── java/
│   │   └── com/
│   │       └── securefindings/
│   │           ├── api/
│   │           │   └── error/
│   │           ├── audit/
│   │           ├── comment/
│   │           ├── finding/
│   │           ├── health/
│   │           ├── organization/
│   │           └── security/
│   └── resources/
│       ├── application.properties
│       └── db/
│           └── migration/
└── test/
    └── java/
```

## Requisitos locales

Se necesita:

- Java 21.
- Docker Desktop.
- Git.
- Docker Compose para iniciar el Keycloak local incluido en el proyecto. No hace
  falta acceder a una instancia Keycloak externa para seguir esta guía.

## Configuración local

Crear el archivo de configuración local a partir del ejemplo:

```powershell
Copy-Item .env.example .env
```

El archivo `.env` puede contener credenciales de base de datos y Keycloak. Nunca debe subirse al repositorio.

La variable `JWT_AUDIENCE` define la audiencia JWT que espera la API. Su valor local es `securefindings-api`.

Iniciar los servicios de infraestructura:

```powershell
docker compose -f docker-compose.yml -f docker-compose.observability.yml --profile observability up -d prometheus grafana alertmanager mailpit
```

Comprobar los servicios:

```powershell
docker compose ps
```

### Importación local de Keycloak

En el primer arranque, Docker Compose importa el realm `securefindings` desde
`keycloak/securefindings-realm.json`. La configuración crea los roles `ANALYST`
y `ADMIN`, el cliente público `securefindings-cli` con PKCE `S256`, la audiencia
`securefindings-api` y el mapper del atributo `organization_id`.

Keycloak omite la importación si el realm ya existe. Por tanto, este mecanismo no
actualiza ni reemplaza la configuración de una instalación existente. En ese
caso, revisa o modifica el realm desde la consola de administración.

Para cada usuario de pruebas, crea el usuario en el realm y asígnale el rol
`ANALYST` o `ADMIN`. Añade el atributo de usuario `organization_id` con el UUID
de la organización de desarrollo:
`00000000-0000-0000-0000-000000000001`.

### Configuración de Redis

La aplicación utiliza Redis para aplicar el rate limiting distribuido. Estas variables permiten configurar la conexión y limitar cuánto espera la API a Redis:

| Variable | Valor por defecto | Descripción |
| --- | --- | --- |
| `SPRING_DATA_REDIS_HOST` | `localhost` | Host de Redis. |
| `SPRING_DATA_REDIS_PORT` | `6379` | Puerto de Redis. |
| `SPRING_DATA_REDIS_CONNECT_TIMEOUT` | `1s` | Tiempo máximo para establecer la conexión. |
| `SPRING_DATA_REDIS_TIMEOUT` | `2s` | Tiempo máximo de espera para leer la respuesta. |

Si Redis no responde dentro de esos límites, el rate limiter rechaza la petición con una respuesta `503`.

### Configuración del límite de peticiones

Los valores predeterminados son:

```properties
securefindings.rate-limit.max-requests=${SECUREFINDINGS_RATE_LIMIT_MAX_REQUESTS:60}
securefindings.rate-limit.window=${SECUREFINDINGS_RATE_LIMIT_WINDOW:60s}
securefindings.rate-limit.max-tracked-clients=${SECUREFINDINGS_RATE_LIMIT_MAX_TRACKED_CLIENTS:100000}
```

Para modificar el límite localmente:

```properties
SECUREFINDINGS_RATE_LIMIT_MAX_REQUESTS=60
SECUREFINDINGS_RATE_LIMIT_WINDOW=60s
SECUREFINDINGS_RATE_LIMIT_MAX_TRACKED_CLIENTS=100000
```

En producción, los valores deben gestionarse mediante la configuración segura del entorno.

### Configuración de logs

El identificador de correlación se muestra en los logs mediante MDC:

```properties
logging.pattern.console=%d{yyyy-MM-dd HH:mm:ss.SSS} %-5level [%thread] [requestId=%X{requestId}] %logger{36} - %msg%n
```

No deben registrarse tokens JWT, contraseñas, claves privadas ni datos sensibles.

## Ejecución de la aplicación

Desde PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

La aplicación estará disponible en:

```text
http://localhost:8080
```

## Ejecución de pruebas

Ejecutar todas las pruebas:

```powershell
.\mvnw.cmd clean test
```

Compilar sin ejecutar pruebas:

```powershell
.\mvnw.cmd -DskipTests compile
```

Ejecutar una clase concreta:

```powershell
.\mvnw.cmd -Dtest=FindingControllerTest test
```

Ejecutar varias clases en PowerShell:

```powershell
.\mvnw.cmd "-Dtest=FindingAuditControllerTest,AuditServiceTest" test
```

Las pruebas cubren:

- Dominio de hallazgos.
- Transiciones válidas e inválidas.
- Servicios de aplicación.
- Controladores REST.
- Validación de peticiones.
- Respuestas `400`, `401`, `403`, `404`, `409` y `429`.
- Seguridad y roles.
- Contexto de organización.
- Persistencia con PostgreSQL.
- Auditoría.
- Comentarios.
- Paginación.
- Búsqueda.
- Filtros.
- Filtros de auditoría por acción.
- Filtros de auditoría por `requestId`.
- Filtros del historial de auditoría por actor.
- Filtros combinados de auditoría por acción, identificador de petición y actor.
- Ordenación.
- Rechazo de parámetros de ordenación no permitidos.
- Limitación por dirección IP.
- Limitación por usuario autenticado.
- Cuotas JWT separadas por organización y por identidad `iss` + `sub`.
- Cuotas separadas para cuentas con el mismo nombre y subjects distintos.
- Cuota conservada tras cambiar `preferred_username` del mismo subject.
- Reutilización de la cuota por nombre principal cuando el claim de organización no es un UUID válido.
- Cabecera `Retry-After`.
- Exclusión del endpoint de health check.
- Generación y validación de `X-Request-ID`.
- Propagación del identificador en respuestas de error.
- Limpieza del contexto MDC.
- Integración del filtro en Spring Security.
- Persistencia y recuperación del `requestId` en auditoría.
- Exportación CSV de activos, límite de filas y neutralización de fórmulas.
- Importación CSV de activos con validación por filas, detección de identificadores duplicados y modo `dryRun`.

## Integración continua

El repositorio incluye:

```text
.github/workflows/ci.yml
.github/workflows/codeql.yml
```

El workflow de integración continua:

- Compila el proyecto.
- Ejecuta las pruebas.
- Revisa dependencias en pull requests.

La revisión de dependencias está definida dentro de `ci.yml`; no existe un workflow independiente llamado `dependency-review.yml`.

CodeQL analiza el código Java para detectar posibles problemas de seguridad y calidad.

## Flujo de trabajo Git

La rama principal de desarrollo es:

```text
develop
```

Actualizarla antes de comenzar:

```powershell
git switch develop
git pull --ff-only origin develop
```

Todo el desarrollo se realiza directamente en `develop`. No se crean ramas adicionales de funcionalidad.

Comprobar los cambios:

```powershell
git status
git diff --check
```

Ejecutar las pruebas antes del commit:

```powershell
.\mvnw.cmd clean test
```

Los commits deben ser pequeños y representar un único cambio coherente.

Ejemplo:

```text
funcionalidad: filtrar el historial de auditoría
```

Las pull requests hacia `main` se reservan para cambios importantes o para agrupar varios commits relacionados.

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