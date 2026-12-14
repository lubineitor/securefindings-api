# Instalación y configuración local

[Volver al README](../README.md)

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
