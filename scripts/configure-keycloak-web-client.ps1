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
}
catch {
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
$realmFile = Join-Path $repositoryRoot "keycloak/securefindings-realm.json"

if (-not (Test-Path -LiteralPath $realmFile -PathType Leaf)) {
    throw "No se encuentra el archivo de configuración: $realmFile"
}

$realmConfiguration = Get-Content -LiteralPath $realmFile -Raw |
ConvertFrom-Json -AsHashtable

$webClients = @(
    $realmConfiguration["clients"] | Where-Object {
        $_["clientId"] -eq "securefindings-web"
    }
)

if ($webClients.Count -ne 1) {
    throw "El realm debe definir exactamente un cliente securefindings-web."
}

$desiredClient = $webClients[0]
$clientId = $desiredClient["clientId"]
$expectedRedirectUri = "http://localhost:8080/"
$expectedWebOrigin = "http://localhost:8080"

if ($desiredClient["redirectUris"] -notcontains $expectedRedirectUri) {
    throw "El cliente debe permitir el callback $expectedRedirectUri."
}

if ($desiredClient["webOrigins"] -notcontains $expectedWebOrigin) {
    throw "El cliente debe permitir el origen $expectedWebOrigin."
}

if ($desiredClient["attributes"]["pkce.code.challenge.method"] -ne "S256") {
    throw "El cliente debe exigir PKCE con S256."
}

$adminCredential = Get-Credential -Message `
    "Introduce las credenciales de un administrador de Keycloak con acceso al realm master"

if ($null -eq $adminCredential) {
    throw "Se necesitan credenciales de administrador para configurar el cliente."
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
    }
    catch {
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
    $encodedClientId = [System.Uri]::EscapeDataString($clientId)
    $clientsUri = "$baseUrl/admin/realms/$encodedRealm/clients"
    $searchUri = "$clientsUri?clientId=$encodedClientId"

    $existingClients = @(
        Invoke-RestMethod `
            -Uri $searchUri `
            -Method Get `
            -Headers $headers
    )

    if ($existingClients.Count -gt 1) {
        throw "Keycloak devuelve varios clientes con el identificador $clientId."
    }

    $desiredClientJson = $null

    if ($existingClients.Count -eq 0) {
        $desiredClientJson = ConvertTo-Json `
            -InputObject $desiredClient `
            -Depth 100

        Invoke-RestMethod `
            -Uri $clientsUri `
            -Method Post `
            -Headers $headers `
            -ContentType "application/json" `
            -Body $desiredClientJson | Out-Null
    }
    else {
        $clientInternalId = $existingClients[0].id

        if ([string]::IsNullOrWhiteSpace($clientInternalId)) {
            throw "Keycloak no devolvió el identificador interno del cliente."
        }

        $desiredClient["id"] = $clientInternalId
        $desiredClientJson = ConvertTo-Json `
            -InputObject $desiredClient `
            -Depth 100

        Invoke-RestMethod `
            -Uri "$clientsUri/$clientInternalId" `
            -Method Put `
            -Headers $headers `
            -ContentType "application/json" `
            -Body $desiredClientJson | Out-Null
    }

    $verifiedClients = @(
        Invoke-RestMethod `
            -Uri $searchUri `
            -Method Get `
            -Headers $headers
    )

    if ($verifiedClients.Count -ne 1) {
        throw "La verificación falló: Keycloak no devuelve exactamente un cliente web."
    }

    $clientInternalId = $verifiedClients[0].id

    $verifiedClientResponse = Invoke-RestMethod `
        -Uri "$clientsUri/$clientInternalId" `
        -Method Get `
        -Headers $headers

    $verifiedClientJson = ConvertTo-Json `
        -InputObject $verifiedClientResponse `
        -Depth 100

    $verifiedClient = ConvertFrom-Json `
        -InputObject $verifiedClientJson `
        -AsHashtable

    if ($verifiedClient["publicClient"] -ne $true) {
        throw "La verificación falló: el cliente web no es público."
    }

    if ($verifiedClient["standardFlowEnabled"] -ne $true) {
        throw "La verificación falló: el flujo estándar OIDC no está habilitado."
    }

    if (
        $verifiedClient["implicitFlowEnabled"] -ne $false -or
        $verifiedClient["directAccessGrantsEnabled"] -ne $false -or
        $verifiedClient["serviceAccountsEnabled"] -ne $false
    ) {
        throw "La verificación falló: el cliente habilita un flujo no permitido."
    }

    if ($verifiedClient["redirectUris"] -notcontains $expectedRedirectUri) {
        throw "La verificación falló: el callback local no está configurado."
    }

    if ($verifiedClient["webOrigins"] -notcontains $expectedWebOrigin) {
        throw "La verificación falló: el origen local no está configurado."
    }

    if ($verifiedClient["attributes"]["pkce.code.challenge.method"] -ne "S256") {
        throw "La verificación falló: PKCE con S256 no está configurado."
    }

    $mapperNames = @(
        $verifiedClient["protocolMappers"] | ForEach-Object {
            $_["name"]
        }
    )

    if ($mapperNames -notcontains "securefindings-api audience") {
        throw "La verificación falló: falta el mapper de audiencia de la API."
    }

    if ($mapperNames -notcontains "organization_id") {
        throw "La verificación falló: falta el mapper organization_id."
    }

    Write-Host "OK: el cliente $clientId está configurado en el realm '$Realm'."
    Write-Host "OK: cliente público, callback local, origen web, PKCE S256 y mappers de la API verificados."
}
finally {
    $plainPassword = $null
    $tokenResponse = $null
    $accessToken = $null
    $adminCredential = $null

    if ($headers -is [System.Collections.IDictionary]) {
        $headers.Clear()
    }
}