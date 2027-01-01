
# Matriz de controles de seguridad

## Objetivo

Este documento relaciona los controles de seguridad implementados en SecureFindings API con los riesgos descritos por OWASP.

Su finalidad es proporcionar trazabilidad entre los riesgos identificados, las decisiones de diseño, los mecanismos de protección y las verificaciones necesarias.

## Referencias

- [OWASP Top 10:2025](https://top10.owasp.org/2025/es/)
- [OWASP API Security Top 10:2023](https://api-security.owasp.org/editions/2023/en/0x11-t10/)
- [OWASP Application Security Verification Standard](https://owasp.org/www-project-application-security-verification-standard/)
- [OWASP Cheat Sheet Series](https://cheatsheetseries.owasp.org/)

## Alcance

La matriz describe controles existentes en el proyecto y su relación con determinadas categorías de riesgo.

La implementación de un control no implica que la categoría correspondiente esté completamente cubierta.

Este documento no constituye una certificación OWASP, una auditoría independiente ni una declaración de cumplimiento integral de OWASP ASVS.

SecureFindings permanece en desarrollo activo y no se considera preparado para producción.

## Estados

| Estado | Descripción |
| :--- | :--- |
| Implementado | Existe un control específico para mitigar un riesgo identificado. |
| Parcial | Existen controles relacionados, pero se requieren medidas adicionales. |
| Pendiente de evaluación | No se ha realizado una evaluación suficiente de la categoría. |

## OWASP Top 10:2025

| Categoría | Controles existentes | Estado |
| :--- | :--- | :--- |
| A01 - Broken Access Control | RBAC, aislamiento por organización, autorización por operación y validación de pertenencia de recursos. | Parcial |
| A02 - Security Misconfiguration | Configuración mediante variables de entorno, credenciales excluidas del repositorio, exposición limitada de Actuator, CORS explícito y perfil de producción sin defaults locales para dependencias críticas. | Parcial |
| A03 - Software Supply Chain Failures | SBOM CycloneDX con validación estructural básica, Dependency Review, CodeQL y escaneo Trivy de la imagen de runtime. | Parcial |
| A04 - Cryptographic Failures | Validación de firmas JWT mediante Spring Security y Keycloak. | Parcial |
| A05 - Injection | Parámetros enlazados, validación de entradas, ordenación mediante listas permitidas y neutralización de fórmulas CSV. | Parcial |
| A06 - Insecure Design | Modelo de amenazas, validación de reglas de negocio, aislamiento multi-tenant y limitación de recursos. | Parcial |
| A07 - Authentication Failures | OAuth 2.0, OpenID Connect, JWT, validación de emisor y audiencia, y autenticación sin estado. | Parcial |
| A08 - Software or Data Integrity Failures | SBOM CycloneDX para inventariar componentes; no verifica la procedencia ni la integridad del artefacto. | Parcial |
| A09 - Security Logging and Alerting Failures | Auditoría, correlación de peticiones, métricas y reglas de alerta. | Parcial |
| A10 - Mishandling of Exceptional Conditions | Gestión controlada de errores, validación de peticiones y comportamiento restrictivo ante fallos de Redis. | Parcial |

## OWASP API Security Top 10:2023

| Categoría | Controles relacionados | Estado |
| :--- | :--- | :--- |
| API1 - Broken Object Level Authorization | Validación de pertenencia de hallazgos, activos, comentarios y auditoría a la organización autorizada. | Parcial |
| API2 - Broken Authentication | JWT, Keycloak, validación de firma, expiración, emisor y audiencia. | Parcial |
| API3 - Broken Object Property Level Authorization | DTOs específicos, validación de campos y restricciones sobre propiedades modificables. | Parcial |
| API4 - Unrestricted Resource Consumption | Rate limiting distribuido global y por endpoint para importaciones CSV, exportaciones CSV y operaciones masivas, paginación, límites de importación y exportación y tamaño máximo de cuerpos JSON. | Parcial |
| API5 - Broken Function Level Authorization | Autorización por endpoint, método HTTP y rol. | Parcial |
| API6 - Unrestricted Access to Sensitive Business Flows | Límites de peticiones, restricciones sobre operaciones masivas y validación de reglas de negocio. | Parcial |
| API7 - Server Side Request Forgery | Pendiente de evaluación específica. | Pendiente de evaluación |
| API8 - Security Misconfiguration | Configuración de seguridad, exposición limitada de Actuator y externalización de credenciales. | Parcial |
| API9 - Improper Inventory Management | Endpoints versionados mediante `/api/v1` y documentación OpenAPI. | Parcial |
| API10 - Unsafe Consumption of APIs | Pendiente de evaluación específica de las integraciones externas. | Pendiente de evaluación |

## Detalle de los controles

### SF-SEC-001 - Autenticación

**Estado:** Implementado.

**Riesgo:** acceso a operaciones protegidas mediante credenciales inexistentes, inválidas o manipuladas.

**Controles:**

- OAuth 2.0 Resource Server.
- Tokens JWT emitidos por Keycloak.
- Validación de firma, emisor, expiración y audiencia.
- Autenticación sin estado.
- Desactivación de Form Login y HTTP Basic.

**Referencias:**

- OWASP A07:2025.
- OWASP API2:2023.

**Evidencias:**

- `SecurityConfig.java`.
- `application.properties`.
- Configuración local de Keycloak.
- Pruebas de autenticación y autorización.

### SF-SEC-002 - Autorización basada en roles

**Estado:** Implementado.

**Riesgo:** ejecución de operaciones sin disponer de los permisos necesarios.

**Controles:**

- Role-Based Access Control (RBAC).
- Roles `ANALYST` y `ADMIN`.
- Restricciones según endpoint y método HTTP.
- Rol específico `METRICS_READER` para el acceso a métricas.
- Respuestas `403 Forbidden` ante permisos insuficientes.

**Referencias:**

- OWASP A01:2025.
- OWASP API5:2023.

**Evidencias:**

- `SecurityConfig.java`.
- Pruebas de acceso a endpoints protegidos.

### SF-SEC-003 - Aislamiento entre organizaciones

**Estado:** Implementado.

**Riesgo:** acceso no autorizado a recursos pertenecientes a otra organización.

**Controles:**

- Organización obtenida del claim `organization_id`.
- Validación de la existencia y estado de la organización.
- Consultas de persistencia limitadas a la organización correspondiente.
- Validación de pertenencia de recursos.
- Restricción de operaciones de organizaciones suspendidas.

Las operaciones administrativas globales requieren el rol correspondiente y se gestionan de forma diferenciada.

**Referencias:**

- OWASP A01:2025.
- OWASP API1:2023.
- OWASP API5:2023.

**Evidencias:**

- Contexto de organización.
- Servicios de aplicación.
- Repositorios JPA.
- Pruebas de aislamiento entre organizaciones.

### SF-SEC-004 - Validación de entradas

**Estado:** Implementado.

**Riesgo:** procesamiento de entradas inválidas, manipuladas o excesivamente grandes.

**Controles:**

- Jakarta Bean Validation.
- Validación de parámetros y DTOs.
- Restricciones de longitud.
- Validación de enumeraciones.
- Validación de rangos de fechas.
- Restricciones sobre campos de ordenación.
- Límites de tamaño para cuerpos JSON y peticiones multipart.

**Referencias:**

- OWASP A05:2025.
- OWASP A06:2025.
- OWASP API4:2023.

### SF-SEC-005 - Prevención de inyección

**Estado:** Implementado para los mecanismos documentados.

**Riesgo:** manipulación de consultas o interpretación de datos como instrucciones.

**Controles:**

- Consultas con parámetros enlazados.
- Persistencia mediante JPA e Hibernate.
- Campos de ordenación controlados.
- Filtros validados.
- Escape de campos CSV.
- Neutralización de prefijos de fórmulas en exportaciones.

**Referencias:**

- OWASP A05:2025.

El uso de JPA no garantiza por sí mismo la ausencia de vulnerabilidades de inyección. Las consultas dinámicas y los nuevos mecanismos de entrada deben revisarse individualmente.

### SF-SEC-006 - Limitación de recursos

**Estado:** Implementado.

**Riesgo:** consumo excesivo de recursos mediante solicitudes repetidas o peticiones de tamaño elevado.

**Controles:**

- Rate limiting mediante token bucket.
- Almacenamiento distribuido de cuotas en Redis.
- Identificación estable del cliente.
- Límites configurables de solicitudes.
- Cuotas independientes por cliente, método y rutas exactas o parametrizadas para
  importaciones CSV, exportaciones CSV y operaciones masivas en el perfil `prod`.
- Límites de paginación.
- Límites de importaciones y exportaciones CSV.
- Restricciones sobre operaciones masivas.
- Límite configurable del tamaño de cuerpos JSON.
- Respuestas `429 Too Many Requests`.

**Referencias:**

- OWASP API4:2023.
- OWASP A06:2025.

**Evidencias:**

- `RateLimitFilter.java`.
- `RateLimitEndpointProperties.java` y `RateLimitEndpointRule.java`.
- `RedisRateLimitStore.java`.
- `RequestBodyLimitFilter.java`.
- Pruebas de limitación de peticiones.

Estos mecanismos no sustituyen a una protección perimetral ni a medidas específicas frente a ataques DDoS.

### SF-SEC-007 - Auditoría y trazabilidad

**Estado:** Implementado.

**Riesgo:** ausencia de información suficiente para identificar y analizar operaciones relevantes.

**Controles:**

- Registro de eventos de auditoría.
- Identificación del actor.
- Registro de la acción y fecha.
- Asociación con la organización correspondiente.
- Correlación mediante `X-Request-ID`.
- Integración con MDC.
- Conservación del historial de determinadas operaciones después de eliminar recursos.

**Referencias:**

- OWASP A09:2025.

**Evidencias:**

- Servicios y entidades de auditoría.
- `RequestCorrelationFilter.java`.
- Pruebas de persistencia y trazabilidad.

### SF-SEC-008 - Configuración y gestión de secretos

**Estado:** Parcial.

**Riesgo:** exposición accidental de credenciales o información de infraestructura.

**Controles:**

- Externalización de la configuración mediante variables de entorno.
- Exclusión de archivos locales con credenciales.
- Configuración de ejemplo sin secretos reales.
- Restricción de servicios locales mediante interfaces loopback.
- Exposición limitada de endpoints Actuator.
- Lista explícita de orígenes CORS configurables para `/api/v1/**`.
- Exposición CORS de `Retry-After` y las cabeceras `X-RateLimit-*` necesarias para clientes web autorizados.
- Rechazo del comodín `*` y credenciales CORS deshabilitadas.
- Perfil `prod` sin defaults locales para los hosts de PostgreSQL y Redis, el emisor y la audiencia JWT.
- Swagger UI y OpenAPI desactivados en el perfil `prod`.
- La imagen de runtime usa Eclipse Temurin JRE 21 y ejecuta con el UID/GID no privilegiado `10001:10001`.
- La referencia de la imagen base está fijada mediante un digest SHA-256 de su índice multi-plataforma.
- El contexto Docker excluye `.env`, `.secrets` y el contenido de `target` distinto del JAR final.
- CI construye la imagen y comprueba el usuario efectivo configurado.

**Referencias:**

- OWASP A02:2025.
- OWASP API8:2023.

**Pendiente:**

- Gestión centralizada de secretos.
- Rotación de credenciales.
- Configuración TLS para producción.
- Escaneo de imágenes y controles de ejecución del contenedor en el despliegue.

### SF-SEC-009 - Observabilidad y alertas

**Estado:** Parcial.

**Riesgo:** detección insuficiente de errores, degradación del servicio o eventos relevantes.

**Controles:**

- Spring Boot Actuator.
- Micrometer.
- Prometheus.
- Grafana.
- Métricas del rate limiter con etiquetas acotadas por resultado y cuota configurada.
- Reglas de alerta.
- Alertmanager.
- Mailpit para notificaciones por correo en desarrollo local.
- Scraping protegido mediante OAuth 2.0.

**Referencias:**

- OWASP A09:2025.

La configuración de alertas debe validarse en el entorno de despliegue. La monitorización operativa existente no equivale a una cobertura completa de detección de incidentes de seguridad.

### SF-SEC-010 - Análisis estático de seguridad

**Estado:** Implementado como control de análisis estático.

**Riesgo:** introducción de vulnerabilidades y defectos de seguridad en el código fuente.

**Controles:**

- GitHub Actions.
- Análisis de código Java mediante CodeQL.
- Ejecución en push y pull request.
- Ejecución periódica del análisis.
- Referencias de acciones de GitHub fijadas a commits SHA completos.
- Validación automatizada de esos pines en CI.

**Evidencias:**

- `.github/workflows/codeql.yml`.

**Limitaciones:**

- CodeQL no garantiza la ausencia de vulnerabilidades.
- El análisis estático no sustituye al análisis de composición de software (SCA).
- La cadena de suministro requiere controles adicionales sobre dependencias, workflows, artefactos y distribución.
- Los pines por SHA no reciben actualizaciones automáticas y requieren revisión periódica.

### SF-SEC-011 - Gestión segura de errores

**Estado:** Implementado para los escenarios documentados.

**Riesgo:** exposición de detalles internos o continuación de operaciones en condiciones inseguras.

**Controles:**

- Respuestas de error estructuradas.
- Tratamiento diferenciado de errores de autenticación y autorización.
- Validación de transiciones de estado.
- Rechazo de peticiones cuando se superan los límites establecidos.
- Respuesta `503 Service Unavailable` cuando Redis falla durante la comprobación de cuotas.
- Validación previa y atomicidad en operaciones masivas.

**Referencias:**

- OWASP A10:2025.
- OWASP A06:2025.

### SF-SEC-012 - Inventario de dependencias mediante SBOM

**Estado:** Implementado como inventario de componentes.

**Riesgo:** dificultad para identificar los componentes directos y transitivos
incluidos en una versión del proyecto.

**Controles:**

- CycloneDX Maven Plugin genera un SBOM JSON de la aplicación en `target/classes/META-INF/sbom/application.cdx.json`.
- El documento incluye dependencias directas y transitivas, y excluye el scope
  `test`.
- El workflow de CI comprueba que el SBOM exista y lo publica como artefacto
  durante 30 días.

**Referencias:**

- OWASP A03:2025.
- OWASP A08:2025.

**Evidencias:**

- `pom.xml`.
- `.github/workflows/ci.yml`.
- `docs/development.md`.

**Limitaciones:**

- El SBOM es un inventario y no determina por sí solo si un componente tiene
  vulnerabilidades.
- La generación del SBOM no demuestra que su contenido corresponda al artefacto
  desplegado ni valida la procedencia de ese artefacto.

### SF-SEC-013 - Escaneo de vulnerabilidades de la imagen

**Estado:** Parcial.

**Riesgo:** publicación de una imagen con vulnerabilidades conocidas en su
sistema base o en las dependencias de la aplicación.

**Controles:**

- CI escanea la imagen final con Trivy v0.77.0 mediante la acción v0.36.0,
  referenciada por SHA completo. El análisis busca vulnerabilidades en paquetes
  del sistema operativo y bibliotecas de la aplicación, además de secretos en la
  imagen. No incluye escaneo de configuraciones de IaC.
- Antes de publicar el informe JSON durante 30 días, CI elimina los valores y
  fragmentos asociados a las detecciones de secretos.

**Limitaciones:**

- El análisis es informativo y no bloquea la compilación mientras se establece
  una línea base de hallazgos.
- El análisis no sustituye a la revisión de vulnerabilidades ni garantiza que
  la imagen esté libre de defectos.
- El digest fijado requiere revisión y actualización periódicas. No hay un proceso automatizado de actualización de esta referencia.

**Evidencias:**

- `Dockerfile`.
- `.github/workflows/ci.yml`.

## Estrategia de verificación

Los controles deben verificarse mediante diferentes niveles de pruebas:

| Nivel | Objetivo |
| :--- | :--- |
| Pruebas unitarias | Validar reglas de negocio y comportamiento de componentes. |
| Pruebas web | Validar endpoints, entradas y respuestas HTTP. |
| Pruebas de seguridad | Verificar autenticación, autorización y restricciones de acceso. |
| Pruebas de integración | Verificar persistencia, aislamiento y comportamiento de servicios externos. |
| Análisis estático | Identificar posibles problemas en el código fuente. |
| Revisión manual | Evaluar decisiones de diseño, configuración y riesgos no cubiertos automáticamente. |

## Mejoras pendientes

Antes de considerar SecureFindings preparado para producción, será necesario evaluar o completar:

- Configuración TLS y revisión criptográfica.
- Gestión centralizada y rotación de secretos.
- Endurecimiento de contenedores.
- Análisis de composición de software.
- Verificación de que el SBOM corresponde al artefacto desplegado y validación
  de la procedencia e integridad de los artefactos.
- Revisión de permisos de workflows.
- Evaluación de SSRF.
- Evaluación de integraciones externas.
- Pruebas dinámicas de seguridad.
- Revisión de dependencias vulnerables.
- Validación de alertas en entornos desplegados.
- Retención y protección de registros de auditoría.
- Copias de seguridad y restauración.
- Evaluación de controles mediante OWASP ASVS.

## Mantenimiento

Esta matriz deberá actualizarse cuando se incorporen nuevos endpoints, mecanismos de autenticación, integraciones, dependencias o controles de seguridad.

Las nuevas funcionalidades deberán considerar:

1. Identificación del riesgo.
2. Diseño del control.
3. Implementación.
4. Pruebas positivas y negativas.
5. Documentación de limitaciones.
6. Actualización de la matriz.

## Documentación relacionada

- [README del proyecto](../README.md)
- [Política de seguridad y modelo de amenazas](../SECURITY.md)
- [Alcance del MVP](./mvp.md)
