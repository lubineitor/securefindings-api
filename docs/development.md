# Guía de desarrollo

[Volver al README](../README.md)

## Tecnologías

- Java 21.
- Maven.
- Spring Boot 4.1.4.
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
- Springdoc OpenAPI 3.2.0.
- GitHub Actions.
- CodeQL.
- CycloneDX para generar el SBOM de dependencias.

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
│       ├── application-prod.properties
│       └── db/
│           └── migration/
└── test/
    └── java/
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
- Configuración del perfil `prod` y desactivación de Swagger/OpenAPI.
- Generación de la especificación OpenAPI, metadatos de la API, esquema de seguridad Bearer JWT y respuestas `429` y `503` con sus cabeceras de rate limit y `Cache-Control: no-store`.
- CORS con lista explícita de orígenes, rechazo de orígenes no configurados y exposición de cabeceras de rate limit.
- Rechazo de `METRICS_READER` en los endpoints masivos de estado y asociación de activos.
- Contexto de organización.
- Aislamiento entre organizaciones en borrado individual y masivo de activos, con rechazo atómico de lotes que incluyan activos ajenos, inexistentes o vinculados a hallazgos.
- Persistencia con PostgreSQL.
- Índices compuestos para las consultas paginadas de auditoría global por organización.
- Auditoría.
- Comentarios.
- Paginación.
- Búsqueda.
- Filtros.
- Filtros de auditoría por acción.
- Filtros de auditoría por `requestId`.
- Filtros del historial de auditoría por actor.
- Filtros combinados de auditoría por acción, identificador de petición y actor.
- Filtro por UUID de hallazgo en la consulta y exportación de auditoría global.
- Ordenación.
- Rechazo de parámetros de ordenación no permitidos.
- Limitación por dirección IP.
- Limitación por usuario autenticado.
- Cuotas JWT separadas por organización y por identidad `iss` + `sub`.
- Cuotas independientes por método y endpoint para importaciones CSV, exportaciones
  CSV y operaciones masivas en el perfil `prod`, incluidas rutas parametrizadas.
- Rutas parametrizadas del rate limiter comparten la cuota del cliente entre los distintos identificadores del mismo tipo de ruta.
- Etiquetas de cuota en las métricas del rate limiter, separadas por resultado y endpoint configurado.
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
- Construye la imagen Docker de runtime y verifica que use el usuario no privilegiado `10001:10001`.
- Comprueba que la imagen base del Dockerfile esté fijada por digest SHA-256 y construye la imagen para verificar que la referencia exista.
- Escanea la imagen final con Trivy v0.77.0 para detectar vulnerabilidades de
  paquetes del sistema operativo y bibliotecas, además de secretos. Añade los
  conteos al resumen del job sin mostrar valores detectados.
- Publica durante 30 días un informe JSON saneado. El artefacto conserva los
  detalles de vulnerabilidades y los metadatos de los secretos, pero elimina los
  valores y fragmentos detectados. El resultado es informativo y no bloquea CI.
- Genera el SBOM CycloneDX y valida su estructura básica, los componentes y sus referencias.
- Publica el SBOM como artefacto de la ejecución durante 30 días.
- Revisa dependencias en pull requests.
- Comprueba que las acciones de los workflows estén fijadas por SHA completo.
- Valida la configuración de Prometheus y Alertmanager, y prueba con promtool las alertas de disponibilidad y de rate limit por cuota.

La revisión de dependencias está definida dentro de `ci.yml`; no existe un workflow independiente llamado `dependency-review.yml`.

Las referencias de acciones de GitHub se fijan a un commit SHA completo. El validador de CI detecta si un cambio reintroduce referencias por etiqueta, como `@v7`, sin un SHA inmutable.
Al actualizarlas, verifica el SHA en el repositorio oficial de cada acción. Los pines requieren mantenimiento manual para incorporar nuevas versiones.

La referencia `eclipse-temurin:21-jre-jammy` del `Dockerfile` usa un digest SHA-256. Al actualizarla, verifica el digest publicado por Docker Hub para la imagen oficial y ejecuta CI. El pin conserva la selección multi-plataforma del índice de imagen.

CodeQL analiza el código Java para detectar posibles problemas de seguridad y calidad.

### SBOM CycloneDX

La ejecución de `clean verify` genera `target/classes/META-INF/sbom/application.cdx.json` con las dependencias
directas y transitivas del proyecto. Se excluye el scope `test`. En CI se valida
que el archivo sea JSON, declare CycloneDX y una versión de especificación, e
incluya componentes con nombre y tipo. También se comprueba que las referencias
`bom-ref` de los componentes no estén duplicadas. El artefacto se publica con
una retención de 30 días. Esta comprobación estructural no equivale a validar
todo el documento contra el esquema JSON oficial de CycloneDX.

```powershell
.\mvnw.cmd clean verify
py -3 .\scripts\validate_cyclonedx_sbom.py .\target\classes\META-INF\sbom\application.cdx.json
```

El SBOM facilita inventariar componentes. No sustituye a un análisis de
dependencias vulnerables ni demuestra la procedencia o integridad del artefacto
que se despliegue.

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
