[CmdletBinding()]
param(
    [string]$BackupDirectory = (Join-Path $HOME "SecureFindings-backups")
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

if ([string]::IsNullOrWhiteSpace($BackupDirectory)) {
    throw "La carpeta de copias no puede estar vacía."
}

Get-Command docker -ErrorAction Stop | Out-Null

$resolvedBackupDirectory = [System.IO.Path]::GetFullPath($BackupDirectory)
$null = New-Item -ItemType Directory -Path $resolvedBackupDirectory -Force
$resolvedBackupDirectory = (Resolve-Path -LiteralPath $resolvedBackupDirectory).Path

$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$uniqueId = [guid]::NewGuid().ToString("N")
$backupName = "securefindings-postgres-$timestamp-$uniqueId.dump"
$backupPath = Join-Path $resolvedBackupDirectory $backupName
$containerPath = "/tmp/$backupName"

$dumpCommand = @'
set -eu
umask 077
: "${POSTGRES_DB:?POSTGRES_DB no definido en el contenedor}"
: "${POSTGRES_USER:?POSTGRES_USER no definido en el contenedor}"
: "${POSTGRES_PASSWORD:?POSTGRES_PASSWORD no definido en el contenedor}"
PGPASSWORD="$POSTGRES_PASSWORD" pg_dump \
  --format=custom \
  --no-acl \
  --username="$POSTGRES_USER" \
  --dbname="$POSTGRES_DB" \
  > "$1"
'@

try {
    Invoke-DockerCompose -Arguments @(
        "compose", "exec", "-T", "postgres", "sh", "-ec",
        $dumpCommand, "backup", $containerPath
    )

    Invoke-DockerCompose -Arguments @(
        "compose", "exec", "-T", "postgres", "pg_restore", "--list", $containerPath
    ) -Quiet

    Invoke-DockerCompose -Arguments @(
        "compose", "cp", "postgres:$containerPath", $backupPath
    )

    $backup = Get-Item -LiteralPath $backupPath
    if ($backup.Length -le 0) {
        throw "La copia generada está vacía."
    }

    Write-Output "Copia de PostgreSQL creada y verificada: $backupPath"
}
catch {
    if (Test-Path -LiteralPath $backupPath -PathType Leaf) {
        Remove-Item -LiteralPath $backupPath -Force
    }

    throw
}
finally {
    try {
        Invoke-DockerCompose -Arguments @(
            "compose", "exec", "-T", "postgres", "rm", "-f", $containerPath
        ) -Quiet
    }
    catch {
        Write-Warning "No se pudo eliminar el archivo temporal de copia dentro del contenedor PostgreSQL."
    }
}
