
# Instalación y configuración local

[Volver al README](../README.md)

## Requisitos locales

Se necesita:

- Java 21.
- Docker Desktop.
- Docker Compose.
- Git.
- PowerShell.
- Navegador web para la autenticación mediante Keycloak.

No es necesario instalar Maven globalmente, ya que el proyecto incluye Maven Wrapper.

Tampoco es necesario acceder a una instancia externa de Keycloak, puesto que el proyecto incluye una configuración local.

## Configuración local

Crear el archivo de configuración local a partir del ejemplo:

```powershell
Copy-Item .env.example .env
```

Editar el archivo `.env` y sustituir las credenciales de ejemplo por valores propios para el entorno local.

| Variable | Descripción |
| :--- | :--- |
| `POSTGRES_DB` | Nombre de la base de datos. |
| `POSTGRES_USER` | Usuario de PostgreSQL. |
| `POSTGRES_PASSWORD` | Contraseña de PostgreSQL. |
| `KEYCLOAK_ADMIN_USERNAME` | Usuario administrador de Keycloak. |
| `KEYCLOAK_ADMIN_PASSWORD` | Contraseña del administrador de Keycloak. |
| `KEYCLOAK_ISSUER_URI` | Emisor de los tokens JWT. |
| `JWT_AUDIENCE` | Audiencia esperada por la API. |
| `PROMETHEUS_CLIENT_SECRET` | Secreto del cliente de monitorización. |
| `GRAFANA_ADMIN_USERNAME` | Usuario administrador de Grafana. |
| `GRAFANA_ADMIN_PASSWORD` | Contraseña del administrador de Grafana. |

La variable `JWT_AUDIENCE` define la audiencia JWT que espera la API.

Su valor local es:

```properties
JWT_AUDIENCE=securefindings-api
```

> [!IMPORTANT]
> El archivo `.env` puede contener credenciales y secretos. Nunca debe subirse al repositorio.

## Infraestructura básica

Iniciar PostgreSQL, Redis y Keycloak:

```powershell
docker compose -f docker-compose.yml -f docker-compose.observability.yml up -d postgres redis keycloak
```

Comprobar el estado de los servicios:

```powershell
docker compose -f docker-compose.yml -f docker-compose.observability.yml ps
```

### Servicios disponibles

| Servicio | Dirección local | Responsabilidad |
| :--- | :--- | :--- |
| PostgreSQL | `localhost:5432` | Persistencia de datos. |
| Redis | `localhost:6379` | Rate limiting distribuido. |
| Keycloak | `http://localhost:8081` | Gestión de identidades y autenticación. |

Esperar hasta que todos los servicios estén disponibles antes de iniciar la aplicación.

## Importación local de Keycloak

En el primer arranque, Docker Compose importa el realm `securefindings` desde:

```text
keycloak/securefindings-realm.json
```

La configuración incluye:

- Realm `securefindings`.
- Roles `ANALYST` y `ADMIN`.
- Rol `METRICS_READER`.
- Cliente público `securefindings-cli`.
- Cliente de monitorización `securefindings-prometheus`.
- Authorization Code con PKCE `S256`.
- Audiencia `securefindings-api`.
- Mapper del atributo `organization_id`.

Keycloak omite la importación si el realm ya existe.

Por tanto, este mecanismo no actualiza ni reemplaza la configuración de una instalación existente. En ese caso, revisar o modificar el realm desde la consola de administración.

### Configuración de usuarios de prueba

Acceder a la consola de administración:

http://localhost:8081/admin/

Dentro del realm `securefindings`:

1. Crear un usuario de pruebas.
2. Configurar una contraseña.
3. Asignar el rol `ANALYST` o `ADMIN`.
4. Añadir el atributo `organization_id`.

Para utilizar la organización de desarrollo, asignar el siguiente UUID:

```text
00000000-0000-0000-0000-000000000001
```

El rol `ADMIN` permite realizar operaciones administrativas adicionales.

## Configuración de Redis

La aplicación utiliza Redis para aplicar el rate limiting distribuido.

Las siguientes variables permiten configurar la conexión y limitar cuánto espera la API a Redis:

| Variable | Valor por defecto | Descripción |
| :--- | :--- | :--- |
| `REDIS_HOST` | `localhost` | Host de Redis. |
| `REDIS_PORT` | `6379` | Puerto de Redis. |
| `SPRING_DATA_REDIS_CONNECT_TIMEOUT` | `1s` | Tiempo máximo para establecer la conexión. |
| `SPRING_DATA_REDIS_TIMEOUT` | `2s` | Tiempo máximo de espera para leer la respuesta. |

Si Redis no responde dentro de esos límites, el rate limiter rechaza la petición con una respuesta:

```http
503 Service Unavailable
```

Este comportamiento evita continuar procesando peticiones cuando no es posible verificar las cuotas del cliente.

## Configuración del límite de peticiones

Los valores predeterminados son:

```properties
securefindings.rate-limit.max-requests=${SECUREFINDINGS_RATE_LIMIT_MAX_REQUESTS:60}
securefindings.rate-limit.window=${SECUREFINDINGS_RATE_LIMIT_WINDOW:60s}
securefindings.rate-limit.max-tracked-clients=${SECUREFINDINGS_RATE_LIMIT_MAX_TRACKED_CLIENTS:100000}
```

Para modificar estos valores en el entorno local, añadir o actualizar las siguientes variables en `.env`:

```properties
SECUREFINDINGS_RATE_LIMIT_MAX_REQUESTS=60
SECUREFINDINGS_RATE_LIMIT_WINDOW=60s
SECUREFINDINGS_RATE_LIMIT_MAX_TRACKED_CLIENTS=100000
```

| Variable | Descripción |
| :--- | :--- |
| `SECUREFINDINGS_RATE_LIMIT_MAX_REQUESTS` | Capacidad máxima del token bucket. |
| `SECUREFINDINGS_RATE_LIMIT_WINDOW` | Tiempo necesario para recuperar completamente la capacidad. |
| `SECUREFINDINGS_RATE_LIMIT_MAX_TRACKED_CLIENTS` | Número máximo de clientes cuyas cuotas pueden mantenerse simultáneamente. |

En producción, estos valores deben gestionarse mediante la configuración segura del entorno.

## Configuración del límite de peticiones JSON

El tamaño máximo de los cuerpos JSON puede configurarse mediante:

```properties
SECUREFINDINGS_REQUEST_BODY_LIMIT_MAX_BYTES=262144
```

El valor predeterminado es de 256 KiB.

La importación de archivos multipart mantiene sus propios límites de tamaño.

## Configuración de logs

El identificador de correlación se muestra en los logs mediante MDC:

```properties
logging.pattern.console=%d{yyyy-MM-dd HH:mm:ss.SSS} %-5level [%thread] [requestId=%X{requestId}] %logger{36} - %msg%n
```

El identificador `X-Request-ID` permite relacionar peticiones, respuestas, logs y eventos de auditoría.

No deben registrarse:

- Tokens JWT.
- Contraseñas.
- Claves privadas.
- Secretos de clientes OAuth 2.0.
- Datos sensibles.

## Observabilidad opcional

SecureFindings dispone de un entorno de observabilidad compuesto por:

| Componente | Responsabilidad |
| :--- | :--- |
| Prometheus | Recopilación de métricas y evaluación de reglas. |
| Grafana | Visualización de métricas mediante dashboards. |
| Alertmanager | Agrupación y envío de notificaciones. |
| Mailpit | Recepción local de notificaciones por correo electrónico. |

La infraestructura de observabilidad es opcional para ejecutar las funcionalidades principales de la API.

### Configuración del secreto de Prometheus

Crear el directorio local de secretos si no existe:

```powershell
New-Item -ItemType Directory -Path ".secrets" -Force | Out-Null
```

Crear el siguiente archivo:

```text
.secrets/prometheus-client-secret.txt
```

Su contenido debe coincidir con el secreto efectivo del cliente:

```text
securefindings-prometheus
```

En instalaciones nuevas, el secreto se configura mediante la variable `PROMETHEUS_CLIENT_SECRET` durante la importación del realm de Keycloak.

En instalaciones existentes, verificar el secreto configurado en la consola de administración de Keycloak.

El archivo debe contener exclusivamente el secreto, sin comillas, espacios adicionales ni saltos de línea.

> [!IMPORTANT]
> El directorio `.secrets` contiene información sensible y está excluido del control de versiones mediante `.gitignore`.

### Iniciar los servicios de observabilidad

Con la infraestructura básica iniciada, ejecutar:

```powershell
docker compose -f docker-compose.yml -f docker-compose.observability.yml --profile observability up -d prometheus grafana alertmanager mailpit
```

Comprobar el estado de los contenedores:

```powershell
docker compose -f docker-compose.yml -f docker-compose.observability.yml --profile observability ps
```

### Servicios de observabilidad

| Servicio | Dirección local |
| :--- | :--- |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 |
| Alertmanager | http://localhost:9093 |
| Mailpit | http://localhost:8025 |

### Seguridad de las métricas

Prometheus utiliza OAuth 2.0 para obtener un access token de Keycloak y acceder al endpoint protegido:

```text
GET /actuator/prometheus
```

El cliente de monitorización utiliza el rol:

```text
METRICS_READER
```

Este rol permite acceder a las métricas sin conceder permisos sobre las operaciones de negocio de la API.

### Flujo de observabilidad

```mermaid
flowchart LR
    API["SecureFindings API"]
    KEYCLOAK["Keycloak"]
    PROMETHEUS["Prometheus"]
    GRAFANA["Grafana"]
    ALERTMANAGER["Alertmanager"]
    MAILPIT["Mailpit"]

    PROMETHEUS -->|"OAuth 2.0"| KEYCLOAK
    PROMETHEUS -->|"Scraping protegido"| API
    GRAFANA -->|"Consultas"| PROMETHEUS
    PROMETHEUS -->|"Alertas"| ALERTMANAGER
    ALERTMANAGER -->|"SMTP local"| MAILPIT
```

La configuración de notificaciones mediante Mailpit está orientada exclusivamente al desarrollo local.

## Ejecución de la aplicación

Desde PowerShell, en la raíz del repositorio:

```powershell
.\mvnw.cmd spring-boot:run
```

Durante el arranque, Flyway ejecuta las migraciones necesarias de PostgreSQL.

La aplicación estará disponible en:

http://localhost:8080

## Comprobación de disponibilidad

### Health check

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/v1/health"
```

### Liveness

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/livez"
```

Comprueba el estado interno de la aplicación.

### Readiness

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/readyz"
```

Comprueba el estado de la aplicación y sus dependencias PostgreSQL y Redis.

El resultado esperado cuando el servicio está preparado es:

```json
{
  "status": "UP"
}
```

## Autenticación local

Obtener un access token mediante el script incluido en el proyecto:

```powershell
.\scripts\obtener-token.ps1
```

El script utiliza Authorization Code con PKCE `S256` y copia el access token al portapapeles.

Recuperar el token:

```powershell
$token = Get-Clipboard

$headers = @{
    Authorization = "Bearer $token"
}
```

Realizar una petición autenticada:

```powershell
Invoke-RestMethod `
    -Uri "http://localhost:8080/api/v1/organizations/current" `
    -Headers $headers
```

No compartir ni registrar el contenido del token.

## Verificación de autenticación

Con la aplicación iniciada y un token válido en el portapapeles:

```powershell
.\scripts\verificar-autenticacion.ps1
```

Este script permite comprobar el comportamiento de la autenticación de la API.

## Documentación OpenAPI

| Recurso | Dirección |
| :--- | :--- |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| Especificación OpenAPI | http://localhost:8080/v3/api-docs |

Las operaciones protegidas requieren un access token válido.

## Detener el entorno local

Detener la aplicación Spring Boot mediante `Ctrl+C`.

Detener los servicios de Docker Compose:

```powershell
docker compose -f docker-compose.yml -f docker-compose.observability.yml --profile observability down
```

Los volúmenes persistentes se conservan.

> [!WARNING]
> No utilizar la opción `-v` de Docker Compose si se desea conservar los datos de PostgreSQL, Keycloak y los demás servicios persistentes.

## Consideraciones de seguridad

La configuración descrita está destinada exclusivamente al desarrollo local.

Antes de utilizar SecureFindings en producción, será necesario revisar:

- Configuración TLS.
- Gestión centralizada de secretos.
- Rotación de credenciales.
- Endurecimiento de contenedores.
- Exposición de servicios.
- Configuración de Keycloak.
- Protección perimetral.
- Copias de seguridad.
- Monitorización y notificaciones.
- Retención de datos y auditoría.

## Documentación relacionada

- [README principal](../README.md)
- [Funcionalidades de SecureFindings](./features.md)
- [Referencia de la API REST](./api-reference.md)
- [Guía de desarrollo](./development.md)
- [Matriz de controles de seguridad](./security-controls.md)
- [Alcance del MVP](./mvp.md)
- [Política de seguridad](../SECURITY.md)
