# Referencia de la API REST

[Volver al README](../README.md)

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
| `PATCH` | `/api/v1/findings/asset/bulk` | Asocia o desvincula un activo para hasta 100 hallazgos | `ANALYST`, `ADMIN` |
| `PATCH` | `/api/v1/findings/due-at/bulk` | Asigna o elimina de forma atómica la fecha límite de hasta 100 hallazgos | `ANALYST`, `ADMIN` |
| `PATCH` | `/api/v1/findings/severity/bulk` | Actualiza de forma atómica la severidad de hasta 100 hallazgos | `ANALYST`, `ADMIN` |
| `DELETE` | `/api/v1/findings/bulk` | Elimina de forma atómica hasta 100 hallazgos | `ADMIN` |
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

Admite `page` desde `0` y `size` entre `1` y `100`. También acepta `severity`
(`CRITICAL`, `HIGH`, `MEDIUM`, `LOW` o `INFO`) y `assetId` para filtrar la
tabla. El resumen sigue representando todos los hallazgos vencidos de la
organización.

```text
GET /api/v1/findings/overdue?page=0&size=20&severity=HIGH&assetId=3bfa1ad2-eee1-4ea5-ba7c-16b47d1da147
```

`GET /api/v1/findings/overdue/summary` devuelve el total de hallazgos vencidos
y los recuentos agrupados por estado y severidad. Incluye `asOf`, la hora en UTC
en que se calculó el resumen. Los estados y severidades sin resultados aparecen
con recuento `0`.

`GET /api/v1/findings/overdue/export` descarga
`securefindings-overdue-findings.csv` en UTF-8. Incluye los hallazgos vencidos
`OPEN` e `IN_PROGRESS` de la organización actual, ordenados por fecha límite e
identificador. Acepta los mismos filtros opcionales `severity` y `assetId` que
el listado. Las celdas se neutralizan frente a fórmulas en hojas de cálculo y
la respuesta incluye `Cache-Control: no-store`.

La exportación admite hasta 1.000 hallazgos. Si se supera el límite, responde
`413` con el código `EXPORT_LIMIT_EXCEEDED`.

#### Hallazgos próximos a vencer

`GET /api/v1/findings/due-soon` devuelve hallazgos `OPEN` e `IN_PROGRESS` de la
organización actual cuya fecha límite sea posterior a la hora actual y esté
dentro de la ventana solicitada. El resultado se ordena por `dueAt ASC` e `id
ASC`.

El parámetro `days` acepta valores entre `1` y `90`; su valor predeterminado es
`7`. La paginación admite `page` desde `0` y `size` entre `1` y `100`. También
admite filtros opcionales `severity` (`CRITICAL`, `HIGH`, `MEDIUM`, `LOW` o
`INFO`) y `assetId`. Estos filtros se aplican a la lista, mientras que el
resumen mantiene todos los hallazgos de la ventana seleccionada. La búsqueda
permanece aislada por organización y un activo de otra organización no devuelve
hallazgos.

```text
GET /api/v1/findings/due-soon?days=7&page=0&size=20&severity=HIGH&assetId=3bfa1ad2-eee1-4ea5-ba7c-16b47d1da147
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
acepta los filtros opcionales `severity` y `assetId`, se ordena por fecha límite
e identificador, neutraliza las celdas que pudieran ejecutarse como fórmulas y
responde con `Cache-Control: no-store`.

La exportación admite hasta 1.000 hallazgos. Si se supera el límite, responde
`413` con el código `EXPORT_LIMIT_EXCEEDED`.

```text
GET /api/v1/findings/due-soon/export?days=7&severity=HIGH&assetId=3bfa1ad2-eee1-4ea5-ba7c-16b47d1da147
```

### Activos

| Método | Endpoint | Descripción | Rol |
|---|---|---|---|
| `GET` | `/api/v1/assets` | Lista activos con paginación y filtros | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/{id}` | Consulta un activo | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/export` | Exporta activos filtrados a CSV | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/import/template` | Descarga la plantilla CSV de importación | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/{id}/audit` | Consulta el historial paginado del activo | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/{id}/audit/export` | Exporta el historial filtrado del activo a CSV | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/summary` | Resume activos por estado, tipo, entorno y criticidad | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/risk-ranking` | Lista activos por hallazgos abiertos; admite filtros de entorno y criticidad | `ANALYST`, `ADMIN` |
| `GET` | `/api/v1/assets/risk-ranking/export` | Exporta a CSV el ranking filtrado, con límite de 1.000 filas | `ANALYST`, `ADMIN` |
| `POST` | `/api/v1/assets` | Crea un activo | `ADMIN` |
| `POST` | `/api/v1/assets/import` | Importa activos desde un CSV validado por fila | `ADMIN` |
| `PATCH` | `/api/v1/assets/{id}` | Actualiza, archiva o reactiva un activo | `ADMIN` |
| `PATCH` | `/api/v1/assets/status/bulk` | Cambia el estado de hasta 100 activos de forma atómica | `ADMIN` |
| `DELETE` | `/api/v1/assets/bulk` | Elimina de forma atómica hasta 100 activos sin hallazgos asociados | `ADMIN` |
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

#### Eliminación masiva de activos

`DELETE /api/v1/assets/bulk` elimina de forma atómica entre 1 y 100 activos
de la organización actual. La petición no admite identificadores duplicados.

```json
{
  "assetIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ]
}
```

La API comprueba que todos los activos pertenecen a la organización actual y
que ninguno tiene hallazgos asociados antes de borrar. Si falta un activo o
pertenece a otra organización, responde `404`. Si alguno tiene hallazgos,
responde `409`. En ambos casos conserva el lote completo. Cada eliminación
correcta registra un evento `DELETED` que permanece disponible en la auditoría.

```json
{
  "deletedCount": 2,
  "assetIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ]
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

`GET /api/v1/assets/{id}/audit/export` descarga en CSV UTF-8 los eventos del
activo que coincidan con los filtros de acción, `requestId`, actor y fechas.
La descarga no incluye paginación. Está limitada a 1.000 eventos y responde
`413` con el código `ASSET_AUDIT_EXPORT_LIMIT_EXCEEDED` si se supera el máximo.
La organización se determina a partir del token.

```text
GET /api/v1/assets/22222222-2222-2222-2222-222222222222/audit/export?action=ARCHIVED&actor=analista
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
`createdFrom`, `createdTo`, `dueAtFrom`, `dueAtTo` y `assetId`. También admite
`sortBy` y `direction`, que aplican el orden seleccionado al archivo. Los
límites de fecha de creación y fecha límite son inclusivos. De forma
predeterminada, el orden es `createdAt DESC` e `id ASC`. Al ordenar por `dueAt`,
los hallazgos sin fecha límite aparecen al final en ambas direcciones.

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
| `sortBy` | No | `createdAt` | Campo permitido para ordenar: `createdAt`, `updatedAt`, `dueAt`, `title`, `severity` o `status`. |
| `direction` | No | `DESC` | Dirección `ASC` o `DESC`. |
| `createdFrom` | No | — | Fecha de creación inicial inclusiva, en formato ISO-8601. |
| `createdTo` | No | — | Fecha de creación final inclusiva, en formato ISO-8601. |
| `dueAtFrom` | No | — | Fecha límite inicial inclusiva, en formato ISO-8601. Excluye hallazgos sin fecha límite. |
| `dueAtTo` | No | — | Fecha límite final inclusiva, en formato ISO-8601. Excluye hallazgos sin fecha límite. |
| `assetId` | No | — | UUID del activo asociado al hallazgo. |

Ejemplo:

```text
GET /api/v1/findings?page=0&size=20&q=SQL&severity=HIGH&status=OPEN&sortBy=title&direction=ASC
```

Los filtros de fecha se pueden combinar con los demás parámetros. Se aceptan
instantes ISO-8601. Los rangos de creación y de fecha límite se validan por
separado, y cada fecha inicial debe ser anterior o igual a su fecha final. Por
ejemplo:

```text
GET /api/v1/findings?createdFrom=2026-10-01T00:00:00Z&createdTo=2026-10-17T23:59:59Z&dueAtFrom=2026-10-10T00:00:00Z&dueAtTo=2026-10-20T23:59:59Z
```

El listado también admite ordenar por fecha límite con `sortBy=dueAt` y
`direction=ASC` o `direction=DESC`. Los hallazgos sin fecha límite aparecen al
final en ambas direcciones. La exportación CSV conserva su orden fijo por fecha
de creación e identificador.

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

`PATCH /api/v1/findings/due-at/bulk` permite actualizar la fecha límite de entre
1 y 100 hallazgos de la organización actual. El mismo instante se asigna a todo
el lote. El campo `dueAt` es obligatorio en la petición, aunque admite `null`
para eliminar las fechas límite actuales. La operación es atómica, rechaza
identificadores duplicados y registra un evento `DUE_DATE_CHANGED` por cada
hallazgo cuya fecha límite cambie, con los valores `previousDueAt` y `newDueAt`.
Al retirar la fecha límite, `newDueAt` queda vacío. Si la fecha ya coincide con
la solicitada, se registra `UPDATED`. Si falta un hallazgo o pertenece a otra
organización, no se actualiza ninguno.

```json
{
  "findingIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ],
  "dueAt": "2026-12-20T10:00:00Z"
}
```

Ejemplo para quitar la fecha límite del lote:

```json
{
  "findingIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ],
  "dueAt": null
}
```

#### Actualización masiva de severidad

`PATCH /api/v1/findings/severity/bulk` asigna la misma severidad a entre 1 y 100
hallazgos de la organización actual. La operación valida que todos los
identificadores pertenezcan a la organización antes de guardar cambios. Si falta
un hallazgo o hay identificadores duplicados, no se modifica ninguno. Cada
hallazgo cuya severidad cambie genera un evento `SEVERITY_CHANGED` con los campos
`previousSeverity` y `newSeverity`. Si la severidad ya coincide con la solicitada,
se registra `UPDATED` sin una transición de severidad.

```json
{
  "findingIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ],
  "severity": "HIGH"
}
```

#### Actualización masiva del activo asociado

`PATCH /api/v1/findings/asset/bulk` permite asociar el mismo activo en estado
`ACTIVE` a entre 1 y 100 hallazgos de la organización actual. El campo `assetId` debe
aparecer en la petición. Para desvincular los hallazgos seleccionados, envíalo
como `null`. El activo debe pertenecer a la organización actual y estar activo.
La operación es atómica, rechaza identificadores duplicados y registra un
evento `ASSET_LINK_CHANGED` por cada asociación que cambie, con los valores
`previousAssetId` y `newAssetId`. El campo que no corresponda a una asociación
se omite en JSON y queda vacío en CSV cuando se vincula o desvincula un activo.
Si la asociación ya coincide con la solicitada, no se registra un evento. Si
falta un hallazgo o el activo no está disponible, no se actualiza ningún
hallazgo. La API devuelve
`404` si falta el hallazgo o el activo y `409` si el activo está archivado.

Ejemplo para asociar un activo:

```json
{
  "findingIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ],
  "assetId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
}
```

Ejemplo para desvincular los activos actuales:

```json
{
  "findingIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ],
  "assetId": null
}
```

#### Eliminación masiva de hallazgos

`DELETE /api/v1/findings/bulk` permite eliminar entre 1 y 100 hallazgos de la
organización actual. Solo está disponible para `ADMIN`. La petición debe incluir
`findingIds` y no puede repetir identificadores. Antes de borrar, la API valida
que todos los hallazgos pertenezcan a la organización actual. Si falta uno, la
operación devuelve `404` y no elimina ninguno.

La operación es atómica. Se eliminan los comentarios asociados y se conservan
los eventos de auditoría de cada hallazgo. La respuesta devuelve el número de
hallazgos eliminados y sus identificadores.

```http
DELETE /api/v1/findings/bulk
Content-Type: application/json
```

```json
{
  "findingIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ]
}
```

```json
{
  "deletedCount": 2,
  "findingIds": [
    "11111111-1111-1111-1111-111111111111",
    "22222222-2222-2222-2222-222222222222"
  ]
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
| `action` | No | — | `CREATED`, `UPDATED`, `STATUS_CHANGED`, `SEVERITY_CHANGED`, `DUE_DATE_CHANGED`, `ASSET_LINK_CHANGED`, `DELETED`, `COMMENTED` o `COMMENT_EDITED`. |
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

Los eventos `SEVERITY_CHANGED` incluyen `previousSeverity` y `newSeverity`.
Estos campos también aparecen en la exportación CSV. El historial conserva la
severidad anterior y la nueva tanto en la consulta del hallazgo como en la
auditoría global de la organización.

Los eventos `DUE_DATE_CHANGED` incluyen `previousDueAt` y `newDueAt`. Cuando se
asigna la primera fecha, `previousDueAt` se omite de la respuesta JSON y queda
vacío en el CSV. Al eliminar una fecha límite, ocurre lo mismo con `newDueAt`.
El CSV siempre incluye ambas columnas.

Los eventos `ASSET_LINK_CHANGED` incluyen `previousAssetId` y `newAssetId` en
la respuesta JSON y en la exportación CSV. Al asociar un activo, el valor
anterior queda nulo. Al desvincularlo, el nuevo queda nulo. El historial
individual y el global presentan la transición con el identificador de cada
activo.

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
| `503` | `RATE_LIMIT_UNAVAILABLE` | Redis no está disponible y el rate limiter rechaza temporalmente las peticiones |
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
`/api/v1/**`, excepto `/api/v1/health`. En el perfil `prod`,
`POST /api/v1/findings/import` y `POST /api/v1/assets/import` tienen cuotas
independientes por cliente, método y ruta. También disponen de cuotas propias
las seis operaciones masivas de hallazgos y activos y las exportaciones CSV
configuradas. En las rutas parametrizadas, los identificadores de recurso
comparten la cuota del mismo patrón.

Al superar una cuota, la API responde con `429` y el cuerpo JSON habitual con
`code`, `message` y `errors`. El contrato OpenAPI documenta las cabeceras
`Retry-After` (segundos hasta poder reintentar), `X-RateLimit-Limit`
(capacidad configurada), `X-RateLimit-Remaining` (tokens enteros disponibles)
y `X-RateLimit-Reset` (instante Unix, en segundos, de reposición completa).
Las respuestas `429` también incluyen `Cache-Control: no-store` para evitar
que el rechazo se reutilice desde una caché; el contrato OpenAPI documenta esa
cabecera.
Si Redis no está disponible, la API responde con `503 RATE_LIMIT_UNAVAILABLE`,
`Retry-After: 1` y `Cache-Control: no-store`. El contrato OpenAPI documenta el
cuerpo JSON de ese error y ambas cabeceras. Las cuotas y sus variables de
configuración se describen en la sección
[Limitación de peticiones](./features.md#limitación-de-peticiones).
En respuestas CORS de orígenes permitidos, el navegador también puede leer
`Retry-After`, `X-RateLimit-Limit`, `X-RateLimit-Remaining` y
`X-RateLimit-Reset`.
