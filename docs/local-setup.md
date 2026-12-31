
# Instalación y configuración local

[Volver al README](../README.md)

## Requisitos locales

Se necesita:

- Java 21.
- Docker Desktop.
- Docker Compose.
- Git.
- PowerShell 7 o superior.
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
| `SECUREFINDINGS_CORS_ALLOWED_ORIGINS` | Orígenes autorizados para llamadas web desde otro origen. |
| `PROMETHEUS_CLIENT_SECRET` | Secreto del cliente de monitorización. |
| `GRAFANA_ADMIN_USERNAME` | Usuario administrador de Grafana. |
| `GRAFANA_ADMIN_PASSWORD` | Contraseña del administrador de Grafana. |

La variable `JWT_AUDIENCE` define la audiencia JWT que espera la API.

Su valor local es:

```properties
JWT_AUDIENCE=securefindings-api
```

### Configuración CORS para el panel

CORS queda sin orígenes autorizados por defecto. Si el panel se ejecuta en otro
origen, añade ese origen a `SECUREFINDINGS_CORS_ALLOWED_ORIGINS` en el archivo
`.env`. Por ejemplo:

```properties
SECUREFINDINGS_CORS_ALLOWED_ORIGINS=http://localhost:5173
```

Se pueden indicar varios orígenes separados por comas. La lista se aplica solo a
`/api/v1/**`, no permite credenciales y rechaza el comodín `*`. Si el panel y la
API se sirven desde el mismo origen, no hace falta definir la variable.

La variable `PROMETHEUS_CLIENT_SECRET` es necesaria durante la importación
del realm de Keycloak, incluso cuando no se inicia la infraestructura
de observabilidad.

Las credenciales de Grafana y el archivo
`.secrets/prometheus-client-secret.txt` únicamente son necesarios
para configurar y ejecutar el entorno opcional de observabilidad.

> [!IMPORTANT]
> El archivo `.env` puede contener credenciales y secretos. Nunca debe subirse al repositorio.

## Preparar el perfil de producción

El archivo `application-prod.properties` requiere valores de despliegue para
PostgreSQL, Redis, el emisor JWT y la audiencia. También desactiva Swagger UI y
el endpoint OpenAPI. Para activarlo desde PowerShell:

```powershell
$env:SPRING_PROFILES_ACTIVE = "prod"
.\mvnw.cmd spring-boot:run
```

Antes de iniciar la aplicación, configura en el entorno de ejecución
`POSTGRES_HOST`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`,
`REDIS_HOST`, `KEYCLOAK_ISSUER_URI` y `JWT_AUDIENCE`. Los puertos de PostgreSQL
y Redis mantienen los valores predeterminados 5432 y 6379. En despliegues,
inyecta las credenciales desde el mecanismo de secretos del entorno y no copies
el `.env` local. El perfil no configura TLS ni automatiza el despliegue.

## Construir la imagen de la API

La imagen se construye a partir del JAR generado por Maven. El Dockerfile usa
una imagen JRE 21 y ejecuta la aplicación con el usuario no privilegiado
`10001:10001`. Los archivos `.env` y `.secrets` se excluyen del contexto.

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean verify
docker build --tag securefindings-api:local .
docker image inspect --format '{{.Config.User}}' securefindings-api:local
```

El tercer comando debe mostrar `10001:10001`. La imagen queda construida, pero
este procedimiento no inicia un contenedor ni configura la conectividad con
PostgreSQL, Redis o Keycloak.

## Infraestructura básica

Iniciar PostgreSQL, Redis y Keycloak:

```powershell
docker compose up -d
```

Comprobar el estado de los servicios:

```powershell
docker compose ps
```

La infraestructura básica se define exclusivamente en `docker-compose.yml`.

Los servicios de observabilidad se definen en un archivo independiente,
`docker-compose.observability.yml`, y son opcionales para ejecutar la API.

Todos los puertos publicados por Docker Compose están vinculados a
`127.0.0.1` para limitar su exposición al entorno local.

### Servicios disponibles

| Servicio | Dirección local | Responsabilidad |
| :--- | :--- | :--- |
| PostgreSQL | `localhost:5432` | Persistencia de datos. |
| Redis | `localhost:6379` | Rate limiting distribuido. |
| Keycloak 26.8.4 | `http://localhost:8081` | Gestión de identidades y autenticación. |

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

Keycloak omite la importación si el realm ya existe. Para aplicar o actualizar el perfil de usuario en una instalación existente, utiliza el script descrito a continuación.

### Perfil protegido de `organization_id`

La configuración del perfil se mantiene en:

```text
keycloak/organization-id-user-profile.json
```

Después de iniciar Keycloak, desde la raíz del proyecto ejecuta:

```powershell
.\scripts\configure-keycloak-user-profile.ps1
```

El script solicita las credenciales de un administrador de Keycloak con acceso al realm `master`. Lee el perfil actual y conserva sus otros atributos. Después crea o actualiza `organization_id` y comprueba que:

- Sea un atributo de un solo valor.
- Solo puedan verlo los administradores.
- Solo puedan editarlo los administradores.
- El valor tenga formato UUID.

El script puede volver a ejecutarse para aplicar cambios del archivo de configuración a un realm que ya exista.

### Cliente OIDC del panel web

Después de importar el realm y configurar el perfil protegido de `organization_id`, registra el cliente OIDC del panel:

```powershell
.\scripts\configure-keycloak-web-client.ps1
```

El script configura el cliente público `securefindings-web` con PKCE S256 y la URI de redirección `http://localhost:8080/`.

### Configuración de usuarios de prueba

Acceder a la consola de administración:

http://localhost:8081/admin/

Dentro del realm `securefindings`:

1. Crear un usuario de pruebas.
2. Configurar una contraseña.
3. Asignar el rol `ANALYST` o `ADMIN`.
4. Añadir el atributo `organization_id`.

Para utilizar la organización de desarrollo, asignar este UUID:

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

### Cuotas de exportación CSV en `prod`

El perfil `prod` aplica una cuota independiente a cada exportación CSV. Los
valores predeterminados son 20 peticiones por ventana de 60 segundos y se pueden
ajustar mediante variables de entorno:

```properties
SECUREFINDINGS_CSV_EXPORT_RATE_LIMIT_MAX_REQUESTS=20
SECUREFINDINGS_CSV_EXPORT_RATE_LIMIT_WINDOW=60s
```

Las rutas parametrizadas, como la exportación de auditoría de un activo,
comparten una cuota por cliente entre los distintos identificadores. Estos
límites son independientes del límite global y de las cuotas de importación y
operaciones masivas.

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

### Arquitectura de la infraestructura

| Archivo | Responsabilidad |
| :--- | :--- |
| `docker-compose.yml` | PostgreSQL, Redis y Keycloak. |
| `docker-compose.observability.yml` | Prometheus, Grafana, Alertmanager y Mailpit. |

La configuración de observabilidad se centraliza en el directorio
`observability/`.

Los servicios se ejecutan mediante el perfil `observability`, evitando
iniciar componentes de monitorización cuando únicamente se necesita
la infraestructura básica.

### Reglas de alerta

Prometheus dispone de seis reglas de alerta:

| Regla | Incidencia detectada |
| :--- | :--- |
| `SecureFindingsApiUnavailable` | Indisponibilidad de la API o fallo en la recopilación de métricas. |
| `RateLimiterRedisUnavailable` | Indisponibilidad de Redis durante el control de cuotas. |
| `RateLimitBurst` | Aumento de peticiones limitadas. |
| `ApiHighServerErrorRate` | Tasa elevada de respuestas HTTP 5xx. |
| `ApiHighAverageLatency` | Latencia media elevada. |
| `ApiHighP95Latency` | Latencia elevada en el percentil 95. |

Las reglas se definen en:

`observability/prometheus/rules/securefindings.yml`

Alertmanager procesa las alertas y envía notificaciones mediante SMTP
a Mailpit.

El entorno local permite recibir notificaciones tanto de activación
como de resolución de incidencias.

### Dashboard de Grafana

El dashboard de SecureFindings incluye diez paneles:

- Solicitudes por segundo.
- Porcentaje de respuestas HTTP 5xx.
- Latencia media HTTP.
- Peticiones rechazadas por el rate limiter.
- Uso de memoria heap JVM.
- Conexiones PostgreSQL del pool HikariCP.
- Disponibilidad de la API.
- Solicitudes por segundo y código de estado HTTP.
- Latencia p95.
- Resultados del rate limiter.

El dashboard se provisiona automáticamente desde:

`observability/grafana/dashboards/securefindings-overview.json`

Está disponible en:

http://localhost:3000/d/securefindings-api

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

El panel web está disponible en [http://localhost:8080/](http://localhost:8080/). La página es pública; las llamadas a la API requieren autenticación.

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

Obtener un access token mediante el script incluido en el proyecto
y recuperarlo inmediatamente del portapapeles:

```powershell
.\scripts\obtener-token.ps1

$token = (Get-Clipboard -Raw).Trim()

$headers = @{
    Authorization = "Bearer $token"
}
```

El script utiliza Authorization Code con PKCE `S256` y copia
el access token al portapapeles.

> [!IMPORTANT]
> Ejecutar el bloque completo. Copiar otro contenido antes de
> recuperar el token sobrescribirá el valor del portapapeles.
>
> Si el token caduca, ejecutar nuevamente el bloque para renovar
> la autenticación.

Realizar una petición autenticada:

```powershell
Invoke-RestMethod `
    -Uri "http://localhost:8080/api/v1/organizations/current" `
    -Headers $headers
```

No compartir ni registrar el contenido del token.

## Verificación de autenticación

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

No copiar contenido adicional al portapapeles entre la obtención
del token y la ejecución del script de verificación.

## Documentación OpenAPI

| Recurso | Dirección |
| :--- | :--- |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| Especificación OpenAPI | http://localhost:8080/v3/api-docs |

Las operaciones protegidas requieren un access token válido.

## Detener el entorno local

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
> No utilizar la opción `-v` de Docker Compose si se desea conservar
> los datos de PostgreSQL, Keycloak y los demás servicios persistentes.

## Copias y restauración local de PostgreSQL

Estos scripts sirven para el entorno local y requieren que el servicio
`postgres` de Docker Compose esté iniciado. No configuran copias automáticas
ni sustituyen una política de recuperación para producción.

### Crear una copia

Crear una copia en la carpeta predeterminada
`%USERPROFILE%\SecureFindings-backups`:

```powershell
.\scripts\backup-postgres.ps1
```

Para elegir otra carpeta:

```powershell
.\scripts\backup-postgres.ps1 -BackupDirectory "D:\Backups\SecureFindings"
```

El script genera un archivo PostgreSQL de formato custom, lo valida con
`pg_restore --list` y elimina el archivo temporal del contenedor. Esa
comprobación confirma que se puede leer el índice del archivo. No reemplaza una
prueba completa de restauración.

### Restaurar una copia

Detener primero la aplicación Spring Boot para evitar conexiones durante la
restauración. Mantener PostgreSQL iniciado y seleccionar el archivo que se
quiere recuperar:

```powershell
$backup = Get-ChildItem -LiteralPath "$env:USERPROFILE\SecureFindings-backups" -Filter "securefindings-postgres-*.dump" -File |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1

if ($null -eq $backup) {
    throw "No se encontró ninguna copia de SecureFindings."
}

.\scripts\restore-postgres.ps1 -BackupFile $backup.FullName -WhatIf
```

Después de comprobar la vista previa, ejecutar la restauración:

```powershell
.\scripts\restore-postgres.ps1 -BackupFile $backup.FullName
```

El script valida el archivo y solicita confirmación antes de usar
`pg_restore`. La restauración elimina y recrea los objetos presentes en la
copia dentro de la base configurada para el servicio `postgres`. Los objetos
creados después de la copia y que no aparezcan en ella pueden permanecer. La
operación se ejecuta en una transacción para que un error revierta sus cambios.
En bases grandes, revisar si esa transacción resulta adecuada por los bloqueos que mantiene durante la restauración.
`-WhatIf` omite la restauración, aunque copia temporalmente el archivo al
contenedor para validarlo.

Utilizar únicamente copias de origen confiable. Los archivos contienen datos
de la base y deben guardarse con acceso restringido y cifrado cuando se
almacenen fuera del equipo local. La copia local no define por sí sola la
frecuencia, retención ni objetivos de recuperación para producción.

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
