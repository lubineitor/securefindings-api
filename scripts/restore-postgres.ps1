[CmdletBinding(SupportsShouldProcess = $true, ConfirmImpact = "High")]
param(
    [Parameter(Mandatory)]
    [string]$BackupFile
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Invoke-DockerCompose {
    param(
        [Parameter(Mandatory)]
        [string[]]$Arguments,
        [switch]$Quiet
    )

    if ($Quiet) {
        & docker @Arguments | Out-Null
    }
    else {
        & docker @Arguments
    }

    $exitCode = $LASTEXITCODE
    if ($exitCode -ne 0) {
        throw "El comando docker $($Arguments -join ' ') terminó con código $exitCode."
    }
}

Get-Command docker -ErrorAction Stop | Out-Null

$resolvedBackup = Resolve-Path -LiteralPath $BackupFile -ErrorAction Stop
if ($resolvedBackup.Provider.Name -ne "FileSystem") {
    throw "La copia debe ser un archivo del sistema de archivos local."
}

$backup = Get-Item -LiteralPath $resolvedBackup.ProviderPath
if ($backup.PSIsContainer -or $backup.Length -le 0) {
    throw "La copia indicada no existe como archivo o está vacía."
}

$containerPath = "/tmp/securefindings-restore-$([guid]::NewGuid().ToString('N')).dump"
$restoreCommand = @'
set -eu
: "${POSTGRES_DB:?POSTGRES_DB no definido en el contenedor}"
: "${POSTGRES_USER:?POSTGRES_USER no definido en el contenedor}"
: "${POSTGRES_PASSWORD:?POSTGRES_PASSWORD no definido en el contenedor}"
PGPASSWORD="$POSTGRES_PASSWORD" pg_restore \
  --clean \
  --if-exists \
  --single-transaction \
  --exit-on-error \
  --no-owner \
  --no-acl \
  --username="$POSTGRES_USER" \
  --dbname="$POSTGRES_DB" \
  "$1"
'@

try {
    Invoke-DockerCompose -Arguments @(
        "compose", "cp", $backup.FullName, "postgres:$containerPath"
    )

    Invoke-DockerCompose -Arguments @(
        "compose", "exec", "-T", "postgres", "pg_restore", "--list", $containerPath
    ) -Quiet

    $target = "base de datos configurada en el servicio postgres"
    $action = "Restaurar '$($backup.Name)' y eliminar los objetos actuales"

    if ($PSCmdlet.ShouldProcess($target, $action)) {
        Invoke-DockerCompose -Arguments @(
            "compose", "exec", "-T", "postgres", "sh", "-ec",
            $restoreCommand, "restore", $containerPath
        )

        Write-Output "Restauración completada desde: $($backup.FullName)"
    }
}
finally {
    try {
        Invoke-DockerCompose -Arguments @(
            "compose", "exec", "-T", "postgres", "rm", "-f", $containerPath
        ) -Quiet
    }
    catch {
        Write-Warning "No se pudo eliminar el archivo temporal de restauración dentro del contenedor PostgreSQL."
    }
}
