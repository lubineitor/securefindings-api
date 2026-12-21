[CmdletBinding()]
param(
    [string]$KeycloakUrl = "http://localhost:8081",
    [ValidateNotNullOrEmpty()]
    [string]$Realm = "securefindings"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

try {
    $keycloakUri = [System.Uri]$KeycloakUrl
} catch {
    throw "La URL de Keycloak no es válida: $KeycloakUrl"
}

if (-not $keycloakUri.IsAbsoluteUri -or $keycloakUri.Scheme -notin @("http", "https")) {
    throw "Usa una URL absoluta de Keycloak con esquema http o https."
}

if (
    $keycloakUri.Scheme -eq "http" -and
    $keycloakUri.Host -notin @("localhost", "127.0.0.1", "::1")
) {
    throw "Por HTTP solo se permiten conexiones locales. Usa HTTPS para otros hosts."
}

if ($keycloakUri.UserInfo -or $keycloakUri.Query -or $keycloakUri.Fragment) {
    throw "La URL de Keycloak no debe incluir credenciales, query ni fragmento."
}

$baseUrl = $keycloakUri.AbsoluteUri.TrimEnd("/")
$repositoryRoot = Split-Path -Parent $PSScriptRoot
$profileFile = Join-Path $repositoryRoot "keycloak/organization-id-user-profile.json"

if (-not (Test-Path -LiteralPath $profileFile -PathType Leaf)) {
    throw "No se encuentra el archivo de configuración: $profileFile"
}

$desiredAttribute = Get-Content -LiteralPath $profileFile -Raw |
    ConvertFrom-Json -AsHashtable

$expectedPattern = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
$desiredViewPermissions = @($desiredAttribute["permissions"]["view"])
$desiredEditPermissions = @($desiredAttribute["permissions"]["edit"])

if ($desiredAttribute["name"] -ne "organization_id") {
    throw "El archivo debe definir el atributo organization_id."
}

if ($desiredAttribute["multivalued"] -ne $false) {
    throw "organization_id debe ser un atributo de un solo valor."
}

if (
    $desiredViewPermissions.Count -ne 1 -or
    $desiredViewPermissions[0] -ne "admin"
) {
    throw "organization_id debe ser visible únicamente para administradores."
}

if (
    $desiredEditPermissions.Count -ne 1 -or
    $desiredEditPermissions[0] -ne "admin"
) {
    throw "organization_id debe poder editarse únicamente por administradores."
}

if ($desiredAttribute["validations"]["pattern"]["pattern"] -cne $expectedPattern) {
    throw "El patrón de validación de organization_id no coincide con el formato UUID esperado."
}

$adminCredential = Get-Credential -Message `
    "Introduce las credenciales de un administrador de Keycloak con acceso al realm master"

if ($null -eq $adminCredential) {
    throw "Se necesitan credenciales de administrador para actualizar el perfil."
}

$plainPassword = $null
$tokenResponse = $null
$accessToken = $null
$headers = $null

try {
    $plainPassword = $adminCredential.GetNetworkCredential().Password
    $tokenUri = "$baseUrl/realms/master/protocol/openid-connect/token"

    $tokenRequest = @{
        Uri         = $tokenUri
        Method      = "Post"
        ContentType = "application/x-www-form-urlencoded"
        Body        = @{
            grant_type = "password"
            client_id  = "admin-cli"
            username   = $adminCredential.UserName
            password   = $plainPassword
        }
    }

    try {
        $tokenResponse = Invoke-RestMethod @tokenRequest
    } catch {
        throw "No se pudo autenticar en Keycloak. Comprueba que está iniciado y que las credenciales pertenecen a un administrador del realm master. Detalle: $($_.Exception.Message)"
    }

    $accessToken = $tokenResponse.access_token

    if ([string]::IsNullOrWhiteSpace($accessToken)) {
        throw "Keycloak no devolvió un access token de administrador."
    }

    $headers = @{
        Authorization = "Bearer $accessToken"
    }

    $encodedRealm = [System.Uri]::EscapeDataString($Realm)
    $profileUri = "$baseUrl/admin/realms/$encodedRealm/users/profile"

    $currentProfileResponse = Invoke-RestMethod `
        -Uri $profileUri `
        -Method Get `
        -Headers $headers

    $currentProfileJson = ConvertTo-Json `
        -InputObject $currentProfileResponse `
        -Depth 100

    $profile = ConvertFrom-Json `
        -InputObject $currentProfileJson `
        -AsHashtable

    if ($null -eq $profile["attributes"]) {
        $currentAttributes = @()
    } else {
        $currentAttributes = @($profile["attributes"])
    }

    $otherAttributes = @(
        $currentAttributes | Where-Object {
            $null -ne $_ -and
            $_["name"] -ne $desiredAttribute["name"]
        }
    )

    $profile["attributes"] = $otherAttributes + @($desiredAttribute)

    $profileBody = ConvertTo-Json `
        -InputObject $profile `
        -Depth 100

    Invoke-RestMethod `
        -Uri $profileUri `
        -Method Put `
        -Headers $headers `
        -ContentType "application/json" `
        -Body $profileBody | Out-Null

    $updatedProfileResponse = Invoke-RestMethod `
        -Uri $profileUri `
        -Method Get `
        -Headers $headers

    $updatedProfileJson = ConvertTo-Json `
        -InputObject $updatedProfileResponse `
        -Depth 100

    $updatedProfile = ConvertFrom-Json `
        -InputObject $updatedProfileJson `
        -AsHashtable

    $matchingAttributes = @(
        $updatedProfile["attributes"] | Where-Object {
            $null -ne $_ -and
            $_["name"] -eq "organization_id"
        }
    )

    if ($matchingAttributes.Count -ne 1) {
        throw "La verificación falló: Keycloak no devuelve exactamente un atributo organization_id."
    }

    $updatedAttribute = $matchingAttributes[0]

    if ($updatedAttribute["multivalued"] -ne $false) {
        throw "La verificación falló: organization_id no está configurado como atributo de un solo valor."
    }

    $updatedPermissions = $updatedAttribute["permissions"]
    $viewPermissions = @()
    $editPermissions = @()

    if ($null -ne $updatedPermissions) {
        $viewPermissions = @($updatedPermissions["view"])
        $editPermissions = @($updatedPermissions["edit"])
    }

    if (
        $viewPermissions.Count -ne 1 -or
        $viewPermissions[0] -ne "admin"
    ) {
        throw "La verificación falló: organization_id no está limitado a lectura administrativa."
    }

    if (
        $editPermissions.Count -ne 1 -or
        $editPermissions[0] -ne "admin"
    ) {
        throw "La verificación falló: organization_id no está limitado a edición administrativa."
    }

    $actualPattern = $null
    if (
        $null -ne $updatedAttribute["validations"] -and
        $null -ne $updatedAttribute["validations"]["pattern"]
    ) {
        $actualPattern = $updatedAttribute["validations"]["pattern"]["pattern"]
    }

    if ($actualPattern -cne $expectedPattern) {
        throw "La verificación falló: Keycloak no guardó el patrón UUID esperado."
    }

    Write-Host "OK: organization_id está configurado en el realm '$Realm'."
    Write-Host "OK: el atributo es de un solo valor, solo los administradores pueden verlo o editarlo y su valor debe tener formato UUID."
} finally {
    $plainPassword = $null
    $tokenResponse = $null
    $accessToken = $null
    $adminCredential = $null

    if ($headers -is [System.Collections.IDictionary]) {
        $headers.Clear()
    }
}