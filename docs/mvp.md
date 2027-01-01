# SecureFindings API: alcance del MVP

## Objetivo

Construir una API REST para registrar y gestionar hallazgos de seguridad con
autenticación, autorización por roles, aislamiento entre organizaciones,
auditoría y controles frente al abuso de solicitudes.

El MVP está orientado al desarrollo local y al aprendizaje. No se considera
preparado para producción hasta completar las tareas de endurecimiento indicadas
en este documento y en `SECURITY.md`.

## Funcionalidad implementada

- Autenticación JWT con Keycloak y validación de emisor y audiencia.
- Autorización por roles `ANALYST` y `ADMIN`.
- Aislamiento de hallazgos, activos, comentarios y auditoría por organización.
- Consulta, creación, actualización, cambio de estado y eliminación de hallazgos,
  con validación de transiciones.
- Paginación, filtros disponibles y ordenación limitada a campos permitidos.
- Consulta y actualización del nombre visible de la organización actual.
- Administración global de organizaciones para `ADMIN`: búsqueda y listado
  paginados, consulta individual, creación, actualización y eliminación segura
  de organizaciones vacías.
- Comentarios asociados a hallazgos, con consulta paginada, edición limitada al autor o a `ADMIN`, auditoría, historial paginado de revisiones conservado tras eliminar el comentario y exportación CSV del historial limitada a 1.000 revisiones.
- Identificador `X-Request-ID` para relacionar peticiones y logs.
- Rate limiting distribuido mediante Redis, con respuestas `429` y `503` ante
  exceso de cuota o indisponibilidad de Redis. En el perfil `prod`, las
  importaciones CSV de hallazgos y activos y exportaciones CSV de hallazgos,
  activos y auditorías tienen cuotas independientes por cliente y endpoint.
  Las exportaciones con segmentos parametrizados comparten cuota por tipo de
  ruta. Las siete operaciones masivas de hallazgos y activos también tienen
  cuotas independientes por ruta.
- Probes de liveness y readiness, y métricas Prometheus protegidas para `ADMIN`
  y `METRICS_READER`, con desglose del rate limiter por resultado y cuota y
  alertas que identifican la ruta afectada.
- Migraciones PostgreSQL con Flyway, documentación OpenAPI y ejecución local con
  Docker Compose.
- Resumen de hallazgos agrupados por estado y severidad, con filtros por fechas
  y activo para la organización actual.
- Exportación CSV UTF-8 filtrada por organización, limitada a 1.000 hallazgos y
  protegida frente a la inyección de fórmulas en hojas de cálculo.
- Inventario de activos por organización con paginación, búsqueda, filtros,
  archivado, eliminación segura y exportación CSV limitada y protegida frente a
  la inyección de fórmulas.
- Registro de auditoría para creación, actualización, archivado, reactivación y
  eliminación de activos, conservado tras eliminar el activo.
- Consulta paginada del historial de activos, con filtros por acción, actor,
  `requestId` y fecha, aislada por organización y disponible tras eliminar el
  activo.
- Consulta global paginada de los eventos de activos de la organización actual,
  con filtros por acción, actor, `requestId` y fechas.
- Exportación CSV filtrada de auditoría de activos, limitada a 1.000 eventos y
  protegida frente a la inyección de fórmulas.
- Resumen del inventario de activos por estado, tipo, entorno y criticidad, con
  filtros de fechas y aislamiento por organización.
- Consulta paginada y exportación CSV de la auditoría global de hallazgos,
  filtrables por hallazgo, acción, actor, `requestId` y fechas, aisladas por
  organización y protegidas frente a la inyección de fórmulas.
- Fecha límite opcional para hallazgos, disponible en creación, actualización y exportación CSV.
- Consulta paginada de hallazgos próximos a vencer dentro de una ventana configurable de 1 a 90 días, con filtros opcionales por severidad y activo, limitada a estados abiertos y en curso y aislada por organización.
- Resumen de próximos vencimientos por estado y severidad, con ventana configurable y aislamiento por organización.
- Consulta paginada de hallazgos vencidos, filtrable por severidad y activo,
  limitada a estados abiertos y en curso y aislada por organización.
- Resumen de hallazgos vencidos por estado y severidad, calculado para la organización actual.
- Importación masiva de hallazgos desde CSV UTF-8, validada por fila, limitada
  a 1.000 filas, con validación previa sin persistencia y guardado transaccional.
- Exportación CSV filtrada por periodo, severidad y activo de próximos
  vencimientos, limitada a 1.000 filas y protegida frente a la inyección de
  fórmulas.
- Tendencia temporal de hallazgos por día, semana o mes, agrupada por severidad y filtrable por activo para la organización actual.
- Panel local de Grafana y reglas Prometheus para disponibilidad, errores 5xx, latencia y fallos del rate limiter; el scraping usa OAuth2 con rol `METRICS_READER`.
- Suspensión y reactivación de organizaciones por `ADMIN`, con un motivo
  obligatorio de entre 10 y 500 caracteres; las organizaciones suspendidas no
  pueden acceder a operaciones aisladas por organización.
- Consulta paginada y exportación CSV de la auditoría de cambios de estado,
  disponible para `ADMIN` incluso cuando la organización está suspendida.
- Exportación CSV filtrada de hallazgos vencidos, limitada a 1.000 filas y
  protegida frente a la inyección de fórmulas.
- Auditoría paginada de suspensiones y reactivaciones, consultable por `ADMIN`
  mediante `GET /api/v1/organizations/{id}/status-audit`, incluso si la
  organización está suspendida.
- Actualización masiva y atómica del estado de hasta 100 hallazgos, con validación de transiciones y auditoría individual.
- Actualización masiva y atómica de la fecha límite de hasta 100 hallazgos, con
  aislamiento por organización y auditoría individual de los valores anterior y nuevo.
- Actualización masiva y atómica de la severidad de hasta 100 hallazgos, con
  aislamiento por organización y auditoría individual que conserva la
  severidad anterior y la nueva cuando hay un cambio.
- Auditoría de asociaciones, sustituciones y desvinculaciones de activos en
  hallazgos, con los IDs anterior y nuevo visibles en el historial y el CSV.
- Límite configurable de 256 KiB para cuerpos JSON, con un máximo de 1 MiB;
  la importación multipart conserva sus límites específicos.
- Cambio masivo y atómico del estado de hasta 100 activos, limitado a la
  organización actual y con auditoría individual de cada cambio.
- Eliminación masiva y atómica de hasta 100 activos sin hallazgos asociados,
  con validación de pertenencia a la organización actual y auditoría individual.
- Importación transaccional de activos desde CSV UTF-8, validada por fila,
  limitada a 1.000 filas, con `dryRun`, detección de identificadores duplicados
  y auditoría individual de cada activo creado.
- Panel agregado de la organización actual con resumen de activos, hallazgos, hallazgos vencidos y próximos vencimientos de los siguientes 7 días, aislado por organización y disponible para `ANALYST` y `ADMIN`.
- Ranking paginado de activos con hallazgos abiertos, priorizado por severidad y aislado por organización.
- Exportación CSV del ranking de activos, filtrada por entorno y criticidad,
  limitada a 1.000 filas y protegida frente a la inyección de fórmulas.
- Generación de un SBOM CycloneDX en JSON con dependencias directas y
  transitivas, excluyendo dependencias de pruebas, y publicación como artefacto
  de CI.
- Perfil Spring `prod` con configuración explícita de PostgreSQL, Redis, emisor
  y audiencia JWT, y documentación Swagger/OpenAPI desactivada.
- Imagen Docker de runtime basada en JRE 21, ejecución no privilegiada y
  comprobación del usuario de la imagen durante CI.
- Escaneo Trivy de la imagen final y publicación del informe JSON como artefacto
  de CI durante 30 días, con resultado informativo.

## Criterios de aceptación del MVP

1. PostgreSQL, Redis y Keycloak arrancan con la configuración local documentada.
2. La API valida la firma, el emisor, la audiencia y los claims necesarios del
   token.
3. Las operaciones de activos, hallazgos, comentarios y auditoría no permiten
   acceder a datos de otra organización.
4. Los roles y las transiciones de estado se aplican en cada operación protegida.
5. Las respuestas de error, el rate limiting y los identificadores de petición
   mantienen el formato documentado.
6. Las pruebas y los workflows de CI terminan correctamente antes de integrar
   cambios.

## Pendiente antes de considerar producción

- Validar en el entorno desplegado la recopilación y entrega de alertas, y ajustar los umbrales para producción.
- Definir el procedimiento operativo de alta, suspensión y reactivación de
  organizaciones en producción, incluidos responsables y recuperación del
  servicio.
- Revisar los orígenes CORS configurados para el panel, TLS, gestión centralizada y rotación de secretos.
- Revisar los hallazgos Trivy y definir umbrales de bloqueo. Mantener actualizada la referencia de la imagen base fijada por digest y completar los controles de ejecución del contenedor en el despliegue.
- Definir e implantar para producción una política de copias de seguridad y restauración con frecuencia, retención, ubicación protegida, cifrado, RPO/RTO y pruebas periódicas. Los scripts actuales cubren únicamente el flujo local. Definir por separado la retención de auditoría.
- Automatizar el despliegue y documentar la operación del entorno.
- Revisar los límites del rate limiter junto con el API Gateway o la protección
  perimetral del entorno.

## Orden de trabajo sugerido

1. Validar las reglas de alerta en un entorno desplegado y configurar el canal de notificaciones que se vaya a utilizar.
2. Ampliar las pruebas de autorización y de aislamiento entre organizaciones
   para cada endpoint nuevo.
3. Preparar la configuración de producción y el despliegue automatizado.

Las decisiones de seguridad y sus limitaciones se mantienen en
[`SECURITY.md`](../SECURITY.md). Las instrucciones de instalación, configuración
y uso están en [`README.md`](../README.md).
