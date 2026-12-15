const OIDC_ISSUER = "http://localhost:8081/realms/securefindings";
const OIDC_CLIENT_ID = "securefindings-web";
const REDIRECT_URI = `${window.location.origin}/`;
const PAGE_SIZE = 10;

let accessToken = null;
let idToken = null;
let tokenExpiresAt = 0;
let currentPage = 0;
let totalPages = 0;

const elements = {
    loginPanel: document.querySelector("#login-panel"),
    loginButton: document.querySelector("#login-button"),
    loginMessage: document.querySelector("#login-message"),
    dashboard: document.querySelector("#dashboard"),
    connectedUser: document.querySelector("#connected-user"),
    organizationName: document.querySelector("#organization-name"),
    organizationHeading: document.querySelector("#organization-heading"),
    organizationSlug: document.querySelector("#organization-slug"),
    organizationStatus: document.querySelector("#organization-status"),
    logoutButton: document.querySelector("#logout-button"),
    refreshButton: document.querySelector("#refresh-button"),
    pageMessage: document.querySelector("#page-message"),
    totalFindings: document.querySelector("#total-findings"),
    openFindings: document.querySelector("#open-findings"),
    inProgressFindings: document.querySelector("#in-progress-findings"),
    resolvedFindings: document.querySelector("#resolved-findings"),
    severityChart: document.querySelector("#severity-chart"),
    filtersForm: document.querySelector("#filters-form"),
    searchInput: document.querySelector("#search-input"),
    severityFilter: document.querySelector("#severity-filter"),
    statusFilter: document.querySelector("#status-filter"),
    findingsTableBody: document.querySelector("#findings-table-body"),
    paginationLabel: document.querySelector("#pagination-label"),
    previousPage: document.querySelector("#previous-page"),
    nextPage: document.querySelector("#next-page")
};

const numberFormatter = new Intl.NumberFormat("es-ES");
const dateFormatter = new Intl.DateTimeFormat("es-ES", {
    dateStyle: "medium",
    timeStyle: "short"
});

const severityLabels = {
    CRITICAL: "Crítica",
    HIGH: "Alta",
    MEDIUM: "Media",
    LOW: "Baja",
    INFO: "Informativa"
};

const statusLabels = {
    OPEN: "Abierto",
    IN_PROGRESS: "En curso",
    RESOLVED: "Resuelto",
    FALSE_POSITIVE: "Falso positivo"
};

function setMessage(element, message, isError = false) {
    element.textContent = message;
    element.classList.toggle("error", isError);
}

function setLoginMessage(message, isError = false) {
    setMessage(elements.loginMessage, message, isError);
}

function setPageMessage(message, isError = false) {
    setMessage(elements.pageMessage, message, isError);
}

function randomBase64Url(byteLength = 32) {
    const bytes = new Uint8Array(byteLength);
    crypto.getRandomValues(bytes);

    let binary = "";
    bytes.forEach((value) => {
        binary += String.fromCharCode(value);
    });

    return btoa(binary)
        .replaceAll("+", "-")
        .replaceAll("/", "_")
        .replaceAll("=", "");
}

async function createCodeChallenge(verifier) {
    const data = new TextEncoder().encode(verifier);
    const digest = await crypto.subtle.digest("SHA-256", data);

    let binary = "";
    new Uint8Array(digest).forEach((value) => {
        binary += String.fromCharCode(value);
    });

    return btoa(binary)
        .replaceAll("+", "-")
        .replaceAll("/", "_")
        .replaceAll("=", "");
}

function clearTemporaryPkceValues() {
    sessionStorage.removeItem("securefindings.pkce.state");
    sessionStorage.removeItem("securefindings.pkce.verifier");
}

function clearLocalSession() {
    accessToken = null;
    idToken = null;
    tokenExpiresAt = 0;
    elements.dashboard.hidden = true;
    elements.connectedUser.hidden = true;
    elements.loginPanel.hidden = false;
}

async function beginLogin() {
    setLoginMessage("");
    elements.loginButton.disabled = true;

    try {
        const verifier = randomBase64Url(48);
        const state = randomBase64Url(32);
        const challenge = await createCodeChallenge(verifier);

        sessionStorage.setItem("securefindings.pkce.state", state);
        sessionStorage.setItem("securefindings.pkce.verifier", verifier);

        const authorizationUrl = new URL(`${OIDC_ISSUER}/protocol/openid-connect/auth`);
        authorizationUrl.search = new URLSearchParams({
            client_id: OIDC_CLIENT_ID,
            redirect_uri: REDIRECT_URI,
            response_type: "code",
            scope: "openid profile",
            state,
            code_challenge: challenge,
            code_challenge_method: "S256"
        }).toString();

        window.location.assign(authorizationUrl.toString());
    } catch {
        clearTemporaryPkceValues();
        setLoginMessage("No se pudo iniciar el flujo de autenticación.", true);
        elements.loginButton.disabled = false;
    }
}

async function completeLoginIfRequired() {
    const callbackParameters = new URLSearchParams(window.location.search);
    const authorizationCode = callbackParameters.get("code");
    const authorizationError = callbackParameters.get("error");

    if (authorizationError) {
        clearTemporaryPkceValues();
        window.history.replaceState({}, document.title, REDIRECT_URI);
        throw new Error("Keycloak no ha completado la autenticación. Inténtalo de nuevo.");
    }

    if (!authorizationCode) {
        return false;
    }

    const expectedState = sessionStorage.getItem("securefindings.pkce.state");
    const verifier = sessionStorage.getItem("securefindings.pkce.verifier");
    clearTemporaryPkceValues();

    window.history.replaceState({}, document.title, REDIRECT_URI);

    if (!expectedState || !verifier || callbackParameters.get("state") !== expectedState) {
        throw new Error("No se pudo validar la respuesta de autenticación. Inicia sesión otra vez.");
    }

    const tokenResponse = await fetch(`${OIDC_ISSUER}/protocol/openid-connect/token`, {
        method: "POST",
        headers: {
            "Content-Type": "application/x-www-form-urlencoded"
        },
        body: new URLSearchParams({
            grant_type: "authorization_code",
            client_id: OIDC_CLIENT_ID,
            code: authorizationCode,
            redirect_uri: REDIRECT_URI,
            code_verifier: verifier
        })
    });

    if (!tokenResponse.ok) {
        throw new Error("Keycloak no ha podido emitir el token. Inténtalo de nuevo.");
    }

    const tokenData = await tokenResponse.json();

    if (!tokenData.access_token) {
        throw new Error("La respuesta de Keycloak no contiene un token de acceso.");
    }

    accessToken = tokenData.access_token;
    idToken = tokenData.id_token || null;
    tokenExpiresAt = Date.now() + Number(tokenData.expires_in || 0) * 1000;

    return true;
}

async function apiGet(path) {
    if (!accessToken) {
        throw new Error("La sesión ha terminado. Inicia sesión de nuevo.");
    }

    if (tokenExpiresAt > 0 && Date.now() >= tokenExpiresAt - 5000) {
        clearLocalSession();
        throw new Error("El token ha caducado. Inicia sesión de nuevo.");
    }

    const response = await fetch(path, {
        method: "GET",
        cache: "no-store",
        headers: {
            Accept: "application/json",
            Authorization: `Bearer ${accessToken}`
        }
    });

    if (response.status === 401) {
        clearLocalSession();
        throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
    }

    if (response.status === 403) {
        throw new Error("Tu usuario no tiene permisos para consultar este recurso.");
    }

    if (response.status === 429) {
        const retryAfter = response.headers.get("Retry-After");
        throw new Error(
            retryAfter
                ? `Se ha alcanzado el límite de peticiones. Espera ${retryAfter} segundos.`
                : "Se ha alcanzado el límite de peticiones. Inténtalo más tarde."
        );
    }

    if (!response.ok) {
        throw new Error(`La API respondió con HTTP ${response.status}.`);
    }

    return response.json();
}

function formatNumber(value) {
    return numberFormatter.format(Number(value) || 0);
}

function formatDate(value) {
    if (!value) {
        return "—";
    }

    const parsedDate = new Date(value);

    if (Number.isNaN(parsedDate.getTime())) {
        return "—";
    }

    return dateFormatter.format(parsedDate);
}

function normalizedClass(value) {
    return String(value || "")
        .toLowerCase()
        .replace(/[^a-z0-9_-]/g, "");
}

function createBadge(value, labels, prefix) {
    const badge = document.createElement("span");
    badge.className = `badge badge-${prefix}-${normalizedClass(value)}`;
    badge.textContent = labels[value] || value || "—";
    return badge;
}

function renderSummary(summary) {
    const byStatus = summary.byStatus || {};
    const bySeverity = summary.bySeverity || {};

    elements.totalFindings.textContent = formatNumber(summary.total);
    elements.openFindings.textContent = formatNumber(byStatus.OPEN);
    elements.inProgressFindings.textContent = formatNumber(byStatus.IN_PROGRESS);
    elements.resolvedFindings.textContent = formatNumber(byStatus.RESOLVED);

    const severityItems = [
        { key: "CRITICAL", color: "#ff6f7d" },
        { key: "HIGH", color: "#f18a72" },
        { key: "MEDIUM", color: "#f2bd61" },
        { key: "LOW", color: "#55b8ff" },
        { key: "INFO", color: "#9b8cff" }
    ];

    const maximum = Math.max(
        1,
        ...severityItems.map((item) => Number(bySeverity[item.key]) || 0)
    );

    elements.severityChart.replaceChildren();

    severityItems.forEach((item) => {
        const count = Number(bySeverity[item.key]) || 0;
        const row = document.createElement("div");
        row.className = "severity-row";

        const label = document.createElement("span");
        label.textContent = severityLabels[item.key];

        const track = document.createElement("div");
        track.className = "severity-track";

        const fill = document.createElement("div");
        fill.className = "severity-fill";
        fill.style.width = `${Math.round((count / maximum) * 100)}%`;
        fill.style.setProperty("--bar-color", item.color);
        track.append(fill);

        const value = document.createElement("strong");
        value.className = "severity-count";
        value.textContent = formatNumber(count);

        row.append(label, track, value);
        elements.severityChart.append(row);
    });
}

function renderOrganization(organization) {
    const name = organization.name || "Organización";
    elements.organizationName.textContent = name;
    elements.organizationHeading.textContent = name;
    elements.organizationSlug.textContent = organization.slug || "—";
    elements.organizationStatus.textContent = organization.status || "—";
}

function createTextCell(value, className = "") {
    const cell = document.createElement("td");
    cell.textContent = value || "—";

    if (className) {
        cell.className = className;
    }

    return cell;
}

function renderFindings(pageResponse) {
    const findings = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    elements.findingsTableBody.replaceChildren();

    if (findings.length === 0) {
        const row = document.createElement("tr");
        const cell = document.createElement("td");
        cell.colSpan = 5;
        cell.className = "table-empty";
        cell.textContent = "No hay hallazgos que coincidan con los filtros.";
        row.append(cell);
        elements.findingsTableBody.append(row);
    } else {
        findings.forEach((finding) => {
            const row = document.createElement("tr");

            const titleCell = document.createElement("td");
            const title = document.createElement("div");
            title.className = "finding-title";
            title.textContent = finding.title || "Sin título";

            const description = document.createElement("div");
            description.className = "finding-description";
            description.textContent = finding.description || "";
            description.title = finding.description || "";

            titleCell.append(title, description);

            const severityCell = document.createElement("td");
            severityCell.append(
                createBadge(finding.severity, severityLabels, "")
            );

            const statusCell = document.createElement("td");
            statusCell.append(
                createBadge(finding.status, statusLabels, "")
            );

            const createdCell = createTextCell(formatDate(finding.createdAt));

            const assetCell = createTextCell(
                finding.assetId ? String(finding.assetId).slice(0, 8) : "Sin activo"
            );
            if (finding.assetId) {
                assetCell.title = finding.assetId;
            }

            row.append(titleCell, severityCell, statusCell, createdCell, assetCell);
            elements.findingsTableBody.append(row);
        });
    }

    currentPage = Number(pageResponse.page) || 0;
    totalPages = Number(pageResponse.totalPages) || 0;

    const visibleTotalPages = Math.max(1, totalPages);
    elements.paginationLabel.textContent =
        `Página ${currentPage + 1} de ${visibleTotalPages} · ` +
        `${formatNumber(pageResponse.totalElements)} resultados`;

    elements.previousPage.disabled = currentPage <= 0;
    elements.nextPage.disabled =
        totalPages === 0 || currentPage + 1 >= totalPages;
}

function currentFindingFilters() {
    const query = new URLSearchParams({
        page: String(currentPage),
        size: String(PAGE_SIZE),
        sortBy: "createdAt",
        direction: "DESC"
    });

    const searchTerm = elements.searchInput.value.trim();
    const severity = elements.severityFilter.value;
    const status = elements.statusFilter.value;

    if (searchTerm) {
        query.set("q", searchTerm);
    }

    if (severity) {
        query.set("severity", severity);
    }

    if (status) {
        query.set("status", status);
    }

    return query;
}

async function loadFindings() {
    elements.findingsTableBody.replaceChildren();

    const row = document.createElement("tr");
    const cell = document.createElement("td");
    cell.colSpan = 5;
    cell.className = "table-empty";
    cell.textContent = "Cargando hallazgos…";
    row.append(cell);
    elements.findingsTableBody.append(row);

    const query = currentFindingFilters();
    const response = await apiGet(`/api/v1/findings?${query}`);
    renderFindings(response);
}

async function loadDashboard() {
    setPageMessage("Cargando datos…");
    elements.refreshButton.disabled = true;

    try {
        const [organization, summary] = await Promise.all([
            apiGet("/api/v1/organizations/current"),
            apiGet("/api/v1/findings/summary")
        ]);

        renderOrganization(organization);
        renderSummary(summary);
        await loadFindings();
        setPageMessage("");
    } catch (error) {
        setPageMessage(error.message || "No se pudieron cargar los datos.", true);

        if (!accessToken) {
            elements.loginPanel.hidden = false;
            elements.dashboard.hidden = true;
            setLoginMessage(error.message || "Inicia sesión para continuar.", true);
        }
    } finally {
        elements.refreshButton.disabled = false;
    }
}

function showDashboard() {
    elements.loginPanel.hidden = true;
    elements.dashboard.hidden = false;
    elements.connectedUser.hidden = false;
}

function beginLogout() {
    const logoutIdToken = idToken;
    const logoutUrl = new URL(`${OIDC_ISSUER}/protocol/openid-connect/logout`);

    logoutUrl.search = new URLSearchParams({
        client_id: OIDC_CLIENT_ID,
        post_logout_redirect_uri: REDIRECT_URI
    }).toString();

    if (logoutIdToken) {
        logoutUrl.searchParams.set("id_token_hint", logoutIdToken);
    }

    clearLocalSession();
    window.location.assign(logoutUrl.toString());
}

elements.loginButton.addEventListener("click", beginLogin);

elements.logoutButton.addEventListener("click", beginLogout);

elements.refreshButton.addEventListener("click", loadDashboard);

elements.filtersForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    currentPage = 0;

    try {
        await loadFindings();
        setPageMessage("");
    } catch (error) {
        setPageMessage(error.message || "No se pudieron filtrar los hallazgos.", true);
    }
});

elements.previousPage.addEventListener("click", async () => {
    if (currentPage <= 0) {
        return;
    }

    currentPage -= 1;

    try {
        await loadFindings();
        setPageMessage("");
    } catch (error) {
        setPageMessage(error.message || "No se pudo cambiar de página.", true);
    }
});

elements.nextPage.addEventListener("click", async () => {
    if (currentPage + 1 >= totalPages) {
        return;
    }

    currentPage += 1;

    try {
        await loadFindings();
        setPageMessage("");
    } catch (error) {
        setPageMessage(error.message || "No se pudo cambiar de página.", true);
    }
});

async function initialize() {
    try {
        await completeLoginIfRequired();

        if (accessToken) {
            showDashboard();
            await loadDashboard();
        }
    } catch (error) {
        clearLocalSession();
        setLoginMessage(error.message || "No se pudo completar el inicio de sesión.", true);
    }
}

window.addEventListener("pagehide", () => {
    accessToken = null;
    idToken = null;
});

initialize();