
<p align="center">
  <img src="./assets/banner.png"
       alt="SecureFindings API - Plataforma de gestión de hallazgos de seguridad"
       width="100%">
</p>

<p align="center">
  <strong>Español</strong> |
  <a href="./README.en.md">English</a>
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
  <a href="#inicio-rápido">Inicio rápido</a> ·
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

## Inicio rápido

Esta guía permite ejecutar SecureFindings en un entorno local y realizar las primeras operaciones sobre la API REST.

### Requisitos

- Java 21.
- Git.
- Docker con Docker Compose.
- PowerShell 7 o superior.
- Navegador web para la autenticación mediante Keycloak.

No es necesario instalar Maven globalmente, ya que el proyecto incluye Maven Wrapper.

### 1. Clonar el repositorio

```powershell
git clone https://github.com/lubineitor/securefindings-api.git
cd securefindings-api
```

### 2. Configurar el entorno

Crear el archivo de configuración local:

```powershell
Copy-Item .env.example .env
```

Editar `.env` y sustituir los valores de ejemplo por credenciales locales propias:

| Variable | Descripción |
| :--- | :--- |
| POSTGRES_DB | Nombre de la base de datos. |
| POSTGRES_USER | Usuario de PostgreSQL. |
| POSTGRES_PASSWORD | Contraseña de PostgreSQL. |
| KEYCLOAK_ADMIN_USERNAME | Administrador de Keycloak. |
| KEYCLOAK_ADMIN_PASSWORD | Contraseña del administrador. |
| PROMETHEUS_CLIENT_SECRET | Secreto del cliente de monitorización. |
| GRAFANA_ADMIN_PASSWORD | Contraseña del administrador de Grafana. |

Mantener los valores locales predeterminados del emisor y la audiencia JWT.

> [!IMPORTANT]
> El archivo `.env` contiene información sensible y nunca debe incorporarse al control de versiones.

### 3. Iniciar la infraestructura

Iniciar PostgreSQL, Redis y Keycloak:

```powershell
docker compose up -d
```

Comprobar el estado de los servicios:

```powershell
docker compose ps
```

| Servicio | Dirección local |
| :--- | :--- |
| PostgreSQL | localhost:5432 |
| Redis | localhost:6379 |
| Keycloak | http://localhost:8081 |

Esperar hasta que PostgreSQL, Redis y Keycloak estén disponibles.

La infraestructura básica no requiere iniciar Prometheus, Grafana,
Alertmanager ni Mailpit.

Para configurar el entorno opcional de observabilidad, consultar la
[guía de instalación y configuración local](./docs/local-setup.md#observabilidad-opcional).

### 4. Configurar un usuario de pruebas

Acceder a la consola de administración de Keycloak:

http://localhost:8081/admin/

El realm `securefindings` se importa durante el primer arranque. Después de iniciar Keycloak, configura el perfil protegido de `organization_id` ejecutando:

```powershell
.\scripts\configure-keycloak-user-profile.ps1
```

El script solicita las credenciales de un administrador de Keycloak y comprueba que `organization_id` solo pueda verlo y editarlo un administrador.

#### Preparar el inicio de sesión del panel web

Configura el cliente OIDC `securefindings-web` en Keycloak:

```powershell
.\scripts\configure-keycloak-web-client.ps1
```

El cliente utiliza Authorization Code con PKCE y redirige a `http://localhost:8080/`. Después, crea el usuario de pruebas y asígnale su `organization_id` y los roles necesarios.

Dentro del realm `securefindings`:

1. Crear un usuario de pruebas.
2. Configurar una contraseña.
3. Asignar el rol `ANALYST` o `ADMIN`.
4. Configurar el atributo `organization_id` con el UUID de la organización local:

```text
00000000-0000-0000-0000-000000000001
```

Para las operaciones administrativas se requiere el rol `ADMIN`.

### 5. Ejecutar SecureFindings

Desde la raíz del repositorio:

```powershell
.\mvnw.cmd spring-boot:run
```

Flyway ejecutará las migraciones necesarias de la base de datos durante el arranque.

La API estará disponible en:

http://localhost:8080

### 6. Comprobar la disponibilidad

Abrir otra terminal PowerShell y ejecutar:

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/v1/health"
```

Comprobar también la disponibilidad de las dependencias:

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/readyz"
```

Resultado esperado de readiness:

```json
{
  "status": "UP"
}
```

### 7. Obtener un access token

Ejecutar el script de autenticación incluido en el proyecto:


```powershell
.\scripts\obtener-token.ps1

$token = (Get-Clipboard -Raw).Trim()

$headers = @{
    Authorization = "Bearer $token"
}
```

Ejecutar el bloque completo para obtener el token y almacenarlo
inmediatamente en una variable de PowerShell.

> [!IMPORTANT]
> El script copia el access token al portapapeles. Copiar otro contenido
> antes de recuperar el token sobrescribirá su valor.
>
> Los access tokens tienen una duración limitada. Si el token caduca,
> ejecutar nuevamente este bloque para renovar la autenticación.


El script:

- Abre Keycloak en el navegador.
- Utiliza Authorization Code con PKCE S256.
- Intercambia el código de autorización por un access token.
- Comprueba la audiencia del token.
- Copia el access token al portapapeles.

Iniciar sesión con el usuario de pruebas configurado anteriormente.

### 8. Realizar la primera petición autenticada

Consultar la organización actual:

```powershell
Invoke-RestMethod `
    -Uri "http://localhost:8080/api/v1/organizations/current" `
    -Headers $headers
```

Consultar los hallazgos:

```powershell
Invoke-RestMethod `
    -Uri "http://localhost:8080/api/v1/findings" `
    -Headers $headers
```

En una instalación nueva, el listado de hallazgos puede estar vacío.

### 9. Crear un hallazgo de prueba

```powershell
$body = @{
    title = "Hallazgo de prueba"
    description = "Hallazgo creado durante el inicio rápido."
    severity = "HIGH"
} | ConvertTo-Json

Invoke-RestMethod `
    -Uri "http://localhost:8080/api/v1/findings" `
    -Method Post `
    -Headers $headers `
    -ContentType "application/json" `
    -Body $body
```

Consultar nuevamente el listado para comprobar que el hallazgo se ha registrado correctamente.

### 10. Explorar la API

| Recurso | Dirección |
| :--- | :--- |
| API REST | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI | http://localhost:8080/v3/api-docs |
| Health check | http://localhost:8080/api/v1/health |
| Liveness | http://localhost:8080/livez |
| Readiness | http://localhost:8080/readyz |
| Panel web | http://localhost:8080/ |

Las operaciones protegidas requieren un access token válido.


### 11. Verificar la autenticación

El repositorio incluye un smoke test para comprobar el comportamiento
de los endpoints protegidos.

Con la aplicación iniciada, ejecutar ambos comandos conjuntamente:

```powershell
.\scripts\obtener-token.ps1
.\scripts\verificar-autenticacion.ps1
```

Resultado esperado:

```text
OK: sin token, la API devuelve HTTP 401.
OK: con token válido, la API devuelve HTTP 200.
```

No copiar contenido adicional al portapapeles entre la obtención del
token y la ejecución del script de verificación.



### 12. Detener el entorno

Detener la aplicación Spring Boot mediante `Ctrl+C`.

Si únicamente se ha iniciado la infraestructura básica:

```powershell
docker compose down
```

Si también se ha iniciado el entorno de observabilidad:

```powershell
docker compose -f docker-compose.yml -f docker-compose.observability.yml --profile observability down
```

Los volúmenes persistentes se conservan.

> [!WARNING]
> No utilizar la opción `-v` si se desea conservar los datos
> almacenados en los volúmenes de Docker.

### Información adicional

- [Instalación y configuración local](./docs/local-setup.md)
- [Referencia de la API REST](./docs/api-reference.md)
- [Guía de desarrollo y pruebas](./docs/development.md)
- [Controles de seguridad](./docs/security-controls.md)

> [!NOTE]
> Este inicio rápido está destinado exclusivamente a un entorno de desarrollo local. La configuración de producción requiere medidas adicionales de seguridad y endurecimiento.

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
