# Funcionalidades de SecureFindings

[Volver al README](../README.md)

## Funcionalidades implementadas

### Gestión de hallazgos

La API permite:

- Crear hallazgos.
- Consultar un hallazgo por identificador.
- Listar hallazgos de forma paginada.
- Actualizar título, descripción y severidad.
- Actualizar el estado.
- Cambiar el estado o asignar una fecha límite a varios hallazgos desde el panel.
- Cambiar la severidad de hasta 100 hallazgos en una operación atómica.
- Cambiar la fecha límite de hasta 100 hallazgos en una operación atómica.
- Eliminar hallazgos.
- Mantener los eventos de auditoría después de una eliminación.

#### Trazabilidad de cambios de severidad

Cuando una actualización individual o masiva modifica la severidad de un
hallazgo, se registra un evento `SEVERITY_CHANGED` con el valor anterior y el
nuevo. El historial individual y el historial global de la organización muestran
la transición, y sus filtros permiten consultar esa acción. La exportación CSV
incluye las columnas `previousSeverity` y `newSeverity`. Si una actualización no
cambia la severidad, conserva el evento general `UPDATED`.

#### Trazabilidad de cambios de fecha límite

Al asignar, modificar o eliminar la fecha límite, se registra un evento
`DUE_DATE_CHANGED` con `previousDueAt` y `newDueAt`. Un valor vacío representa la
ausencia de fecha, por lo que también queda reflejada la asignación inicial y la
retirada del vencimiento. En JSON se omite el valor nulo y en el CSV queda una
celda vacía. El historial individual y global muestra la transición. El mismo
evento se registra para cambios masivos.

#### Trazabilidad de cambios de activo asociado

Al asociar, sustituir o desvincular un activo, se registra un evento
`ASSET_LINK_CHANGED` con `previousAssetId` y `newAssetId`. Un campo nulo indica
que el hallazgo no tenía activo asociado antes o después del cambio. El historial
individual y el de la organización muestran la transición y permiten filtrar por
esta acción. La exportación CSV incluye ambos identificadores. La actualización
masiva registra un evento por cada asociación que realmente cambia. Si el activo
ya coincide con el solicitado, no se guarda un evento.

Cada hallazgo contiene:

- Identificador único.
- Título.
- Descripción.
- Severidad.
- Estado.
- Fecha de creación.
- Fecha de actualización.
- Activo asociado, si se ha indicado.

#### Filtrar y exportar hallazgos desde el panel

El listado permite filtrar por texto, severidad, estado, intervalo de creación
y activo. Las fechas se seleccionan en la zona horaria local y se envían a la
API como instantes UTC. Los usuarios `ANALYST` y `ADMIN` pueden exportar a CSV
todos los hallazgos que coincidan con los filtros, aunque ocupen varias páginas.
El CSV neutraliza las celdas que podrían interpretarse como fórmulas y admite
hasta 1.000 filas. Si se supera el límite, la API responde `413` y el panel
muestra el mensaje devuelto por el servidor.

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

#### Seguimiento de hallazgos vencidos desde el panel

El panel muestra los hallazgos `OPEN` o `IN_PROGRESS` cuya fecha límite ya ha
llegado o pasado. El resumen presenta el total y los recuentos por estado y
severidad, junto con la hora de cálculo. La tabla está paginada y permite abrir
el detalle de cada hallazgo. Se puede filtrar la tabla por severidad y activo.
El resumen conserva los totales de toda la organización para aportar contexto.

Los usuarios con rol `ANALYST` o `ADMIN` pueden actualizar la vista y exportar
los hallazgos vencidos a CSV. La exportación aplica los mismos filtros de
severidad y activo, e incluye hasta 1000 filas. Si se supera ese límite, la API
responde `413` y el panel muestra el mensaje devuelto por el servidor.

#### Seguimiento de próximos vencimientos desde el panel

La lista muestra hallazgos `OPEN` o `IN_PROGRESS` con fecha límite dentro del
periodo seleccionado. Se pueden consultar ventanas de 7, 14, 30, 60 o 90 días,
filtrar por severidad y activo, recorrer la lista paginada y abrir el detalle de
cada hallazgo. El resumen conserva todos los hallazgos de la ventana aunque se
apliquen filtros a la lista.

Los usuarios `ANALYST` y `ADMIN` pueden descargar a CSV los próximos
vencimientos aplicando el periodo, la severidad y el activo seleccionados. La
exportación admite hasta 1.000 filas; si se supera ese límite, la API responde
`413` y el panel muestra el error.

#### Carga consolidada del panel principal

Al actualizar el panel, la interfaz consulta `/api/v1/organizations/current/dashboard`
para obtener en una respuesta la organización y los resúmenes de activos,
hallazgos, hallazgos vencidos y próximos vencimientos de siete días. Las listas
de vencimientos y hallazgos siguen cargándose por separado para conservar su
paginación. Si se selecciona otro plazo para los próximos vencimientos, el panel
solicita un resumen calculado para ese periodo.

#### Tendencia temporal de hallazgos en el panel

El gráfico agrupa los hallazgos creados por severidad en intervalos diarios,
semanales o mensuales. Se puede seleccionar un rango de fechas y limitar la
consulta a un activo de la organización. Las fechas del panel se interpretan en
UTC y el rango máximo es de 366 días.

Los periodos sin hallazgos aparecen con recuento cero. La tabla desplegable
ofrece el total y los recuentos por severidad de cada periodo para consultar los
valores exactos del gráfico.

### Inventario de activos

La API permite administrar un inventario de activos por organización. Cada activo
tiene nombre, identificador, tipo, entorno, criticidad y estado (`ACTIVE` o
`ARCHIVED`). El identificador es único dentro de la organización, sin distinguir
mayúsculas.

Los activos archivados se conservan para mantener el contexto de los hallazgos,
pero no se pueden asociar a hallazgos nuevos. Solo se pueden eliminar si no
tienen hallazgos asociados. Los usuarios `ADMIN` pueden eliminar hasta 100
activos sin hallazgos en una única llamada a `DELETE /api/v1/assets/bulk`. La
operación valida el lote completo dentro de la organización antes de borrar y
mantiene un evento de auditoría por cada elemento eliminado.

#### Resumen temporal del inventario desde el panel

Las tarjetas del inventario permiten limitar el recuento total, activo y
archivado al intervalo de creación seleccionado. Las fechas locales se envían a
la API en UTC. Este rango afecta a las tarjetas del resumen y deja intactos los
filtros y resultados de la tabla.

La API permite asociar activos al crear hallazgos, filtrar el listado y la
exportación por `assetId`, y vincular o desvincular activos posteriormente.
El CSV incluye la columna `assetId`; queda vacía cuando el hallazgo no tiene un
activo asociado. Estas operaciones respetan la organización actual y no permiten
asociar activos archivados.

Las operaciones de alta, actualización, archivado, reactivación y eliminación
generan eventos de auditoría con acción, actor, organización, fecha y el
`X-Request-ID` cuando está disponible. Los eventos permanecen almacenados
aunque se elimine el activo.

#### Exportación del inventario desde el panel

Los usuarios con rol `ANALYST` o `ADMIN` pueden descargar el inventario en CSV
aplicando la búsqueda por nombre o identificador y los filtros de tipo, entorno,
criticidad y estado. La descarga incluye todos los activos que coincidan, aunque
ocupen varias páginas. El CSV neutraliza las celdas que podrían interpretarse
como fórmulas y admite hasta 1.000 activos. Si se supera el límite, la API
responde `413` y el panel muestra el mensaje devuelto por el servidor.

#### Cambios masivos de estado desde el panel

Los usuarios con rol `ADMIN` pueden seleccionar hasta 100 activos y archivarlos
o reactivarlos desde el inventario. La selección se mantiene al cambiar de
página o de filtros y se puede limpiar desde la barra de acciones.

La operación valida todos los identificadores dentro de la organización actual
antes de guardar cambios. El lote se procesa de forma atómica y genera un evento
de auditoría por cada activo cuyo estado cambie. La respuesta distingue los
activos actualizados de los que ya tenían el estado solicitado. Archivar un
activo conserva sus hallazgos y asociaciones existentes, aunque impide usarlo
en nuevas asociaciones.

#### Auditoría del inventario desde el panel

Los usuarios con rol `ANALYST` o `ADMIN` pueden consultar los eventos de auditoría
de los activos de su organización. El panel permite filtrar por acción, actor,
identificador de petición y rango de fechas, además de recorrer los resultados
paginados.

Desde la fila de un activo también se puede abrir su historial individual, que
usa los mismos filtros y paginación. La opción de volver al historial global
restablece la consulta para toda la organización. Desde el historial global se
puede abrir un evento por su UUID incluso si el activo ya se eliminó.

La tabla muestra la fecha, el activo, el tipo de evento, el actor y el
`X-Request-ID` asociado cuando está disponible. Tanto la vista global como la
individual permiten exportar a CSV el resultado filtrado, con un máximo de 1000
eventos por exportación. Los eventos de activos eliminados permanecen
consultables aunque el activo ya no forme parte del inventario.

### Administración global de organizaciones

Los usuarios con rol `ADMIN` disponen de una sección global para buscar
organizaciones por nombre o slug y recorrer el directorio paginado. También
pueden crear organizaciones con un nombre visible y un slug único. El slug
admite hasta 100 caracteres y solo letras minúsculas sin acentos, números y
guiones simples entre segmentos.

Desde cada fila se puede actualizar el nombre visible, suspender o reactivar la
organización y consultar su auditoría de estado. Si el slug ya está registrado,
el panel muestra el conflicto devuelto por la API para que se pueda corregir.

El directorio también permite eliminar organizaciones vacías. La confirmación
requiere escribir el slug exacto y la API rechaza la operación si detecta datos
asociados, con una respuesta `409`.

Los cambios de estado requieren un motivo de entre 10 y 500 caracteres. La
suspensión bloquea las peticiones de esa organización que usan su claim
`organization_id`, mientras sus datos se conservan. Tanto las suspensiones como
las reactivaciones registran actor, fecha, `X-Request-ID` y motivo.

La auditoría de estado se puede filtrar por tipo de cambio, actor, identificador
de petición y rango de fechas. Sus resultados están paginados y se pueden
exportar a CSV, con el máximo de filas definido por la API.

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

#### Acciones masivas desde el panel

Los usuarios con rol `ANALYST` o `ADMIN` pueden seleccionar hallazgos de la lista
y aplicar una acción común. La selección se mantiene al cambiar de página o de
filtros y se puede limpiar desde la barra de acciones. Cada operación admite
hasta 100 hallazgos.

Desde el panel se puede cambiar el estado y añadir un motivo opcional de entre
10 y 500 caracteres. También se puede actualizar la severidad de todos los
hallazgos seleccionados. Se puede asignar o actualizar la fecha límite, o
quitarla del lote. También se puede asociar un activo disponible a todos los
hallazgos seleccionados o retirar sus asociaciones actuales.

Los usuarios con rol `ADMIN` también pueden eliminar hasta 100 hallazgos
seleccionados en una operación. El panel exige escribir `ELIMINAR` antes de
continuar y avisa que se retirarán los comentarios asociados. La API valida
primero la pertenencia de todos los hallazgos a la organización y aplica el lote
de forma atómica. Se conservan los eventos de auditoría.

Al cambiar el estado, el panel ofrece solo los destinos permitidos para todos los
hallazgos seleccionados. La API vuelve a validar las transiciones y aplica el
lote de forma atómica, por lo que un error no deja cambios parciales. Las
actualizaciones quedan registradas en auditoría. Los cambios masivos de
severidad, fecha límite y activo verifican la pertenencia de todos los hallazgos
antes de guardar y generan un evento de auditoría por hallazgo actualizado. Los
cambios de severidad y fecha límite registran también sus valores anterior y
nuevo cuando cambian. La fecha límite se envía como un instante ISO-8601. La
asociación masiva verifica que el activo pertenezca a la organización y esté
activo.

### Búsqueda y filtros

El listado permite combinar:

- Búsqueda textual en título y descripción mediante `q`.
- Filtro por severidad.
- Filtro por estado.
- Rango de fechas de creación mediante `createdFrom` y `createdTo`.
- Rango de fechas límite mediante `dueAtFrom` y `dueAtTo`.
- Paginación.
- Ordenación ascendente o descendente.

Los rangos de creación y de fecha límite son inclusivos y aceptan instantes en
formato ISO-8601. Se pueden combinar con el resto de filtros y también se
aplican a la exportación CSV. Si una fecha inicial es posterior a la fecha final
de su rango, la API responde `400 VALIDATION_ERROR`. Los hallazgos sin fecha
límite no coinciden cuando se utiliza `dueAtFrom` o `dueAtTo`.

La búsqueda textual no distingue entre mayúsculas y minúsculas.

### Ordenación segura

La API utiliza una lista controlada de campos de ordenación:

- `createdAt`
- `updatedAt`
- `dueAt`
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

Al ordenar por `dueAt`, los hallazgos sin fecha límite se mantienen al final,
tanto en orden ascendente como descendente. La exportación CSV utiliza los
mismos parámetros de ordenación seleccionados en el listado.

Los valores de ordenación se validan mediante enums. No se aceptan nombres de propiedades JPA o SQL arbitrarios.

### Auditoría

Las operaciones importantes generan eventos de auditoría:

- `CREATED`
- `UPDATED`
- `STATUS_CHANGED`
- `SEVERITY_CHANGED`
- `DUE_DATE_CHANGED`
- `ASSET_LINK_CHANGED`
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
- Severidad anterior y nueva cuando la acción es `SEVERITY_CHANGED`.
- Fecha límite anterior y nueva cuando la acción es `DUE_DATE_CHANGED`.
- Activo anterior y nuevo cuando la acción es `ASSET_LINK_CHANGED`.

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

Acepta los filtros `findingId`, `action`, `requestId`, `actor`, `occurredFrom` y
`occurredTo`. `findingId` debe ser un UUID válido y limita la consulta a los
eventos de un hallazgo concreto dentro de la organización asociada al token. El
mismo filtro se aplica a la consulta paginada y a la exportación CSV. El archivo
UTF-8 `securefindings-finding-audit.csv` incluye las columnas `id`, `findingId`,
`action`, `actor`, `occurredAt`, `requestId`,
`previousStatus`, `newStatus`, `previousSeverity`, `newSeverity`,
`previousDueAt` y `newDueAt`.
Las celdas se escapan y neutralizan para evitar fórmulas en hojas de cálculo.
La respuesta incluye `Cache-Control: no-store`.

La exportación admite hasta 1.000 eventos. Si supera ese límite, responde `413`
con el código `AUDIT_EXPORT_LIMIT_EXCEEDED` y el límite en `errors.limit`.

#### Auditoría global de hallazgos desde el panel

El panel permite consultar de forma paginada el historial completo de hallazgos
de la organización actual, incluidos los eventos de hallazgos eliminados. Se
puede filtrar por identificador del hallazgo, acción, actor, identificador de
petición y rango de fechas. Cada fila muestra el hallazgo afectado, el evento, el
responsable, la fecha y, cuando está disponible, el cambio de estado, severidad o
fecha límite.

La tabla consulta 20 eventos por página. La exportación descarga el resultado
filtrado a CSV y conserva el límite de 1.000 eventos aplicado por la API.
PostgreSQL dispone de índices compuestos por organización, fecha del evento e ID
para las consultas paginadas de auditoría global de hallazgos y activos.

#### Filtros de auditoría

El historial puede filtrarse por:

- Identificador UUID del hallazgo en la auditoría global de la organización.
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
SEVERITY_CHANGED
DUE_DATE_CHANGED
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

Desde el detalle del hallazgo, el autor puede editar su comentario y los
usuarios `ADMIN` también pueden hacerlo. El panel muestra el historial de los
comentarios editados con el contenido anterior y nuevo, el editor, la fecha y
el identificador de petición cuando está disponible. Las revisiones se
consultan de forma paginada y se pueden exportar a CSV, con el límite de 1.000
registros aplicado por la API.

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

En el perfil `prod`, las importaciones CSV de hallazgos y activos tienen cuotas
independientes por cliente y endpoint. Por defecto, cada cubo tiene capacidad
para 10 tokens y se repone por completo en 60 segundos, a razón de un token cada
6 segundos. Esto permite una ráfaga inicial de hasta 10 peticiones y después
reposición continua, sin un reinicio fijo por minuto. La regla se selecciona por
método HTTP y ruta configurada, por lo que `dryRun` no crea una cuota distinta.
Las rutas pueden ser exactas o incluir segmentos parametrizados entre llaves.
Las rutas sin regla específica conservan el límite global configurado en
`securefindings.rate-limit.max-requests` y `securefindings.rate-limit.window`.

La capacidad y ventana de importación se pueden ajustar mediante
`SECUREFINDINGS_CSV_IMPORT_RATE_LIMIT_MAX_REQUESTS` y
`SECUREFINDINGS_CSV_IMPORT_RATE_LIMIT_WINDOW`. Las cabeceras `X-RateLimit-Limit`,
`X-RateLimit-Remaining` y `X-RateLimit-Reset` reflejan la cuota aplicada a cada
petición.

En el mismo perfil, las operaciones masivas de estado, severidad, fecha límite,
asociación de activo, eliminación de hallazgos, cambio de estado de activos y
eliminación de activos tienen cuotas independientes por cliente y ruta. Por defecto,
cada cubo admite una ráfaga de hasta 10 peticiones y repone un token cada 6
segundos. Los valores se configuran mediante
`SECUREFINDINGS_BULK_RATE_LIMIT_MAX_REQUESTS` y
`SECUREFINDINGS_BULK_RATE_LIMIT_WINDOW`.

Las exportaciones CSV también tienen cuotas independientes por cliente y ruta en
`prod`. Las cuotas se aplican a exportaciones de hallazgos, vencimientos, activos,
rankings y auditorías. Las rutas con identificadores, como
`/api/v1/assets/{assetId}/audit/export`, comparten la misma cuota para todos los
IDs de esa ruta. Por defecto, cada cuota admite una ráfaga de 20 peticiones y
repone un token cada 3 segundos. Se configura mediante
`SECUREFINDINGS_CSV_EXPORT_RATE_LIMIT_MAX_REQUESTS` y
`SECUREFINDINGS_CSV_EXPORT_RATE_LIMIT_WINDOW`.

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

`max-tracked-clients` establece el máximo de cuotas cliente/endpoint que se mantienen a la vez; su valor predeterminado es `100000`. Cada regla específica crea una cuota independiente. Al alcanzar ese máximo, las cuotas nuevas reciben `429` hasta que se limpien cuotas vencidas. Este límite acota la memoria que puede consumir el rate limiter.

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
Las respuestas `429` también incluyen `Cache-Control: no-store` para impedir
que una caché reutilice el rechazo.

Si Redis no está disponible, el rate limiter rechaza la petición con `503`
(`RATE_LIMIT_UNAVAILABLE`), envía `Retry-After: 1` y marca la respuesta como
`Cache-Control: no-store`. Esta respuesta temporal también se documenta en el
contrato OpenAPI.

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

#### Importación CSV desde el panel

El panel permite importar hallazgos desde la cabecera **Importar hallazgos CSV**
y activos desde **Activos de la organización**. En ambos casos se puede descargar
la plantilla correspondiente, seleccionar un fichero y ejecutar una validación
previa. Esta validación muestra los errores por fila y no crea registros. El
botón de importación solo se habilita cuando la API confirma que hay filas
válidas y no devuelve errores. La petición final vuelve a validar el fichero
antes de guardar los datos.

La importación de hallazgos está disponible para `ANALYST` y `ADMIN`. La
importación de activos está limitada a `ADMIN`, de acuerdo con los permisos de
la API. Los límites de tamaño y número de filas se aplican también en el
servidor, aunque el panel comprueba el tamaño antes de enviar el fichero.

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
`securefindings_rate_limit_requests_total`, con las etiquetas `outcome` y
`quota`. `outcome` indica el resultado:

- `allowed`: petición permitida.
- `rate_limited`: petición rechazada por superar el límite.
- `unavailable`: petición rechazada porque Redis no estaba disponible.

`quota` vale `global` cuando se aplica el límite general. Para una regla
específica, contiene el método y la ruta configurados, por ejemplo
`POST /api/v1/findings/import`. Así se pueden distinguir los `429` de cada
endpoint en Prometheus sin añadir etiquetas por cliente. Las métricas no
incluyen nombres de usuario, organizaciones ni direcciones IP.

El dashboard de Grafana desglosa las peticiones limitadas y los resultados del
rate limiter por `outcome` y `quota`. La alerta `RateLimitBurst` identifica la
cuota que acumula al menos 20 rechazos en cinco minutos durante un minuto,
sumando las instancias de la API. La alerta `RateLimiterRedisUnavailable`
también incluye la cuota en el aviso de Alertmanager.

##### Monitorización local

El proyecto incluye un entorno opcional de observabilidad compuesto
por Prometheus, Grafana, Alertmanager y Mailpit.

Los servicios se definen en `docker-compose.observability.yml`
y utilizan el perfil `observability`, independientemente de la
infraestructura básica.

Prometheus dispone de seis reglas de alerta y Grafana incluye
un dashboard provisionado automáticamente con diez paneles.

La configuración se centraliza en el directorio `observability/`.

Consultar la [guía de instalación y configuración local](./local-setup.md#observabilidad-opcional)
para conocer las reglas, métricas y procedimientos de ejecución.

Antes de iniciar los servicios:

1. Configura `GRAFANA_ADMIN_PASSWORD` en el archivo local `.env`.
2. En Keycloak, verifica que la cuenta de servicio del cliente
   `securefindings-prometheus` tiene asignado el rol `METRICS_READER`.
   La configuración importada del realm ya contempla esta asignación.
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
