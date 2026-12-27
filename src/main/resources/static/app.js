const OIDC_ISSUER = "http://localhost:8081/realms/securefindings";
const OIDC_CLIENT_ID = "securefindings-web";
const REDIRECT_URI = `${window.location.origin}/`;
const PAGE_SIZE = 10;
const DETAIL_PAGE_SIZE = 20;
const COMMENT_HISTORY_PAGE_SIZE = 20;
const BULK_FINDINGS_MAX_ITEMS = 100;
const BULK_ASSETS_MAX_ITEMS = 100;
const ASSET_AUDIT_PAGE_SIZE = 20;
const ORGANIZATION_AUDIT_PAGE_SIZE = 20;
const ORGANIZATION_DIRECTORY_PAGE_SIZE = 20;
const ORGANIZATION_STATUS_AUDIT_PAGE_SIZE = 20;
const OVERDUE_PAGE_SIZE = 10;
const FINDING_TREND_MAX_DAYS = 366;
const FINDING_TREND_DAY_MILLISECONDS = 86_400_000;

let accessToken = null;
let idToken = null;
let tokenExpiresAt = 0;
let currentPage = 0;
let totalPages = 0;
let overdueRequestSequence = 0;
let overduePage = 0;
let overdueTotalPages = 0;
let findingTrendsRequestSequence = 0;
let dueSoonRequestSequence = 0;
let dueSoonPage = 0;
let dueSoonTotalPages = 0;
let assetsCurrentPage = 0;
let assetsTotalPages = 0;
let assetRequestSequence = 0;
let assetSummaryRequestSequence = 0;
let assetAuditCurrentPage = 0;
let assetAuditTotalPages = 0;
let assetAuditRequestSequence = 0;
let assetAuditAssetId = null;
let assetAuditAssetName = null;
let organizationAuditCurrentPage = 0;
let organizationAuditTotalPages = 0;
let organizationAuditRequestSequence = 0;
let organizationDirectoryPage = 0;
let organizationDirectoryTotalPages = 0;
let organizationDirectoryRequestSequence = 0;
let organizationStatusAuditOrganizationId = null;
let organizationStatusAuditOrganizationName = null;
let organizationStatusAuditCurrentPage = 0;
let organizationStatusAuditTotalPages = 0;
let organizationStatusAuditRequestSequence = 0;
let editingOrganization = null;
let changingOrganizationStatus = null;
let organizationCreateBusy = false;
let organizationCreateSlugManuallyEdited = false;
let deletingOrganization = null;
let organizationDeleteBusy = false;
let riskRankingPage = 0;
let riskRankingTotalPages = 0;
let riskRankingRequestSequence = 0;
let selectedFindingId = null;
let selectedFindingIds = new Map();
let bulkFindingAction = null;
let bulkFindingBusy = false;
let selectedAssetIds = new Map();
let bulkAssetAction = null;
let bulkAssetBusy = false;
let auditCurrentPage = 0;
let auditTotalPages = 0;
let commentsCurrentPage = 0;
let commentsTotalPages = 0;
let commentHistoryFindingId = null;
let commentHistoryCommentId = null;
let commentHistoryCurrentPage = 0;
let commentHistoryTotalPages = 0;
let commentHistoryRequestSequence = 0;
let findingListNeedsRefresh = false;
let assetsById = new Map();
let assetCatalogLoaded = false;
let assetCatalogLoading = null;
let assetCatalogVersion = 0;
let currentFinding = null;
let currentEditingAssetId = null;
let findingAssetFilterId = null;
let csvImportType = null;
let csvImportValidatedFile = null;
let csvImportRequestSequence = 0;
let csvImportBusy = false;

const CSV_IMPORT_MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024;

const elements = {
    loginPanel: document.querySelector("#login-panel"),
    loginButton: document.querySelector("#login-button"),
    loginMessage: document.querySelector("#login-message"),
    dashboard: document.querySelector("#dashboard"),
    navigation: document.querySelector(".navigation"),
    organizationNavigationLink: document.querySelector("#organization-navigation-link"),
    organizationAdminPanel: document.querySelector("#organizaciones"),
    connectedUser: document.querySelector("#connected-user"),
    organizationName: document.querySelector("#organization-name"),
    organizationHeading: document.querySelector("#organization-heading"),
    organizationSlug: document.querySelector("#organization-slug"),
    organizationStatus: document.querySelector("#organization-status"),
    logoutButton: document.querySelector("#logout-button"),
    createFindingButton: document.querySelector("#create-finding-button"),
    importFindingsButton: document.querySelector("#import-findings-button"),
    refreshButton: document.querySelector("#refresh-button"),
    createFindingDialog: document.querySelector("#create-finding-dialog"),
    createFindingForm: document.querySelector("#create-finding-form"),
    createFindingTitle: document.querySelector("#create-finding-name"),
    createFindingDescription: document.querySelector("#create-finding-description"),
    createFindingAsset: document.querySelector("#create-finding-asset"),
    createFindingSeverity: document.querySelector("#create-finding-severity"),
    createFindingDueAt: document.querySelector("#create-finding-due-at"),
    createFindingCancel: document.querySelector("#create-finding-cancel"),
    createFindingMessage: document.querySelector("#create-finding-message"),
    createFindingSubmitButton: document.querySelector("#create-finding-submit"),
    editFindingButton: document.querySelector("#edit-finding-button"),
    editFindingDialog: document.querySelector("#edit-finding-dialog"),
    editFindingForm: document.querySelector("#edit-finding-form"),
    editFindingTitle: document.querySelector("#edit-finding-title"),
    editFindingDescription: document.querySelector("#edit-finding-description"),
    editFindingSeverity: document.querySelector("#edit-finding-severity"),
    editFindingDueAt: document.querySelector("#edit-finding-due-at"),
    editFindingCancel: document.querySelector("#edit-finding-cancel"),
    editFindingMessage: document.querySelector("#edit-finding-message"),
    editFindingSubmitButton: document.querySelector("#edit-finding-submit"),
    pageMessage: document.querySelector("#page-message"),
    totalFindings: document.querySelector("#total-findings"),
    openFindings: document.querySelector("#open-findings"),
    inProgressFindings: document.querySelector("#in-progress-findings"),
    resolvedFindings: document.querySelector("#resolved-findings"),
    severityChart: document.querySelector("#severity-chart"),
    findingTrendForm: document.querySelector("#finding-trend-form"),
    findingTrendFrom: document.querySelector("#finding-trend-from"),
    findingTrendTo: document.querySelector("#finding-trend-to"),
    findingTrendInterval: document.querySelector("#finding-trend-interval"),
    findingTrendAsset: document.querySelector("#finding-trend-asset"),
    findingTrendCaption: document.querySelector("#finding-trend-caption"),
    findingTrendChart: document.querySelector("#finding-trend-chart"),
    findingTrendLegend: document.querySelector("#finding-trend-legend"),
    findingTrendDataBody: document.querySelector("#finding-trend-data-body"),
    findingTrendMessage: document.querySelector("#finding-trend-message"),
    overdueTotal: document.querySelector("#overdue-total"),
    overdueStatusSummary: document.querySelector("#overdue-status-summary"),
    overdueSeveritySummary: document.querySelector("#overdue-severity-summary"),
    overdueCaption: document.querySelector("#overdue-caption"),
    overdueSeverityFilter: document.querySelector("#overdue-severity-filter"),
    overdueAssetFilter: document.querySelector("#overdue-asset-filter"),
    overdueRefreshButton: document.querySelector("#overdue-refresh-button"),
    overdueExportButton: document.querySelector("#overdue-export-button"),
    overdueTableBody: document.querySelector("#overdue-table-body"),
    overduePageLabel: document.querySelector("#overdue-page-label"),
    overduePreviousPage: document.querySelector("#overdue-previous-page"),
    overdueNextPage: document.querySelector("#overdue-next-page"),
    overdueMessage: document.querySelector("#overdue-message"),
    dueSoonDays: document.querySelector("#due-soon-days"),
    dueSoonSeverityFilter: document.querySelector("#due-soon-severity-filter"),
    dueSoonAssetFilter: document.querySelector("#due-soon-asset-filter"),
    dueSoonRefresh: document.querySelector("#due-soon-refresh"),
    dueSoonExportButton: document.querySelector("#due-soon-export-button"),
    dueSoonTotal: document.querySelector("#due-soon-total"),
    dueSoonOpen: document.querySelector("#due-soon-open"),
    dueSoonInProgress: document.querySelector("#due-soon-in-progress"),
    dueSoonList: document.querySelector("#due-soon-list"),
    dueSoonMessage: document.querySelector("#due-soon-message"),
    dueSoonCaption: document.querySelector("#due-soon-caption"),
    dueSoonPageLabel: document.querySelector("#due-soon-page-label"),
    dueSoonPreviousPage: document.querySelector("#due-soon-previous-page"),
    dueSoonNextPage: document.querySelector("#due-soon-next-page"),
    assetDialog: document.querySelector("#asset-dialog"),
    assetForm: document.querySelector("#asset-form"),
    assetDialogEyebrow: document.querySelector("#asset-dialog-eyebrow"),
    assetDialogHeading: document.querySelector("#asset-dialog-heading"),
    assetName: document.querySelector("#asset-name"),
    assetIdentifier: document.querySelector("#asset-identifier"),
    assetType: document.querySelector("#asset-type"),
    assetEnvironment: document.querySelector("#asset-environment"),
    assetCriticality: document.querySelector("#asset-criticality"),
    assetStatus: document.querySelector("#asset-status"),
    assetStatusField: document.querySelector("#asset-status-field"),
    assetFormMessage: document.querySelector("#asset-form-message"),
    assetFormCancel: document.querySelector("#asset-form-cancel"),
    assetFormSubmit: document.querySelector("#asset-form-submit"),
    csvImportDialog: document.querySelector("#csv-import-dialog"),
    csvImportForm: document.querySelector("#csv-import-form"),
    csvImportHeading: document.querySelector("#csv-import-heading"),
    csvImportDescription: document.querySelector("#csv-import-description"),
    csvImportFile: document.querySelector("#csv-import-file"),
    csvImportTemplateButton: document.querySelector("#csv-import-template-button"),
    csvImportSummary: document.querySelector("#csv-import-summary"),
    csvImportErrors: document.querySelector("#csv-import-errors"),
    csvImportErrorsList: document.querySelector("#csv-import-errors-list"),
    csvImportMessage: document.querySelector("#csv-import-message"),
    csvImportCancelButton: document.querySelector("#csv-import-cancel"),
    csvImportValidateButton: document.querySelector("#csv-import-validate"),
    csvImportCommitButton: document.querySelector("#csv-import-commit"),
    createAssetButton: document.querySelector("#create-asset-button"),
    importAssetsButton: document.querySelector("#import-assets-button"),
    assetsReadOnlyNote: document.querySelector("#assets-read-only-note"),
    assetsSummaryFiltersForm: document.querySelector("#assets-summary-filters-form"),
    assetsSummaryCreatedFrom: document.querySelector("#assets-summary-created-from"),
    assetsSummaryCreatedTo: document.querySelector("#assets-summary-created-to"),
    assetsSummaryCaption: document.querySelector("#assets-summary-caption"),
    assetsSummaryMessage: document.querySelector("#assets-summary-message"),
    assetsSummaryClearButton: document.querySelector("#assets-summary-clear-button"),
    assetsFiltersForm: document.querySelector("#assets-filters-form"),
    assetsSearch: document.querySelector("#assets-search"),
    assetsTypeFilter: document.querySelector("#assets-type-filter"),
    assetsEnvironmentFilter: document.querySelector("#assets-environment-filter"),
    assetsCriticalityFilter: document.querySelector("#assets-criticality-filter"),
    assetsStatusFilter: document.querySelector("#assets-status-filter"),
    assetsExportButton: document.querySelector("#assets-export-button"),
    assetsSelectionHeader: document.querySelector("#assets-selection-header"),
    selectAllAssets: document.querySelector("#select-all-assets"),
    bulkAssetActionsToolbar: document.querySelector("#bulk-asset-actions-toolbar"),
    bulkAssetSelectionCount: document.querySelector("#bulk-asset-selection-count"),
    bulkAssetSelectionLimit: document.querySelector("#bulk-asset-selection-limit"),
    bulkArchiveAssetsButton: document.querySelector("#bulk-archive-assets-button"),
    bulkActivateAssetsButton: document.querySelector("#bulk-activate-assets-button"),
    clearBulkAssetSelectionButton: document.querySelector("#clear-bulk-asset-selection-button"),
    assetsTableBody: document.querySelector("#assets-table-body"),
    assetsPaginationLabel: document.querySelector("#assets-pagination-label"),
    assetsPreviousPage: document.querySelector("#assets-previous-page"),
    assetsNextPage: document.querySelector("#assets-next-page"),
    assetsTotal: document.querySelector("#assets-total"),
    assetsActive: document.querySelector("#assets-active"),
    assetsArchived: document.querySelector("#assets-archived"),
    assetsMessage: document.querySelector("#assets-message"),
    assetAuditFiltersForm: document.querySelector("#asset-audit-filters-form"),
    assetAuditSection: document.querySelector("#asset-audit-section"),
    assetAuditHeading: document.querySelector("#asset-audit-heading"),
    assetAuditDescription: document.querySelector("#asset-audit-description"),
    assetAuditScope: document.querySelector("#asset-audit-scope"),
    assetAuditGlobalButton: document.querySelector("#asset-audit-global-button"),
    assetAuditActionFilter: document.querySelector("#asset-audit-action-filter"),
    assetAuditActorFilter: document.querySelector("#asset-audit-actor-filter"),
    assetAuditRequestIdFilter: document.querySelector("#asset-audit-request-id-filter"),
    assetAuditOccurredFrom: document.querySelector("#asset-audit-occurred-from"),
    assetAuditOccurredTo: document.querySelector("#asset-audit-occurred-to"),
    assetAuditRefreshButton: document.querySelector("#asset-audit-refresh-button"),
    assetAuditExportButton: document.querySelector("#asset-audit-export-button"),
    assetAuditTableBody: document.querySelector("#asset-audit-table-body"),
    assetAuditPaginationLabel: document.querySelector("#asset-audit-pagination-label"),
    assetAuditPreviousPage: document.querySelector("#asset-audit-previous-page"),
    assetAuditNextPage: document.querySelector("#asset-audit-next-page"),
    assetAuditMessage: document.querySelector("#asset-audit-message"),
    organizationAuditFiltersForm: document.querySelector("#organization-audit-filters-form"),
    organizationAuditActionFilter: document.querySelector("#organization-audit-action-filter"),
    organizationAuditActorFilter: document.querySelector("#organization-audit-actor-filter"),
    organizationAuditRequestIdFilter: document.querySelector("#organization-audit-request-id-filter"),
    organizationAuditOccurredFrom: document.querySelector("#organization-audit-occurred-from"),
    organizationAuditOccurredTo: document.querySelector("#organization-audit-occurred-to"),
    organizationAuditRefreshButton: document.querySelector("#organization-audit-refresh-button"),
    organizationAuditExportButton: document.querySelector("#organization-audit-export-button"),
    organizationAuditTableBody: document.querySelector("#organization-audit-table-body"),
    organizationAuditPaginationLabel: document.querySelector("#organization-audit-pagination-label"),
    organizationAuditPreviousPage: document.querySelector("#organization-audit-previous-page"),
    organizationAuditNextPage: document.querySelector("#organization-audit-next-page"),
    organizationAuditMessage: document.querySelector("#organization-audit-message"),
    organizationDirectoryFiltersForm: document.querySelector("#organization-directory-filters-form"),
    organizationDirectorySearch: document.querySelector("#organization-directory-search"),
    organizationCreateButton: document.querySelector("#organization-create-button"),
    organizationDirectoryRefreshButton: document.querySelector("#organization-directory-refresh-button"),
    organizationDirectoryTableBody: document.querySelector("#organization-directory-table-body"),
    organizationDirectoryPaginationLabel: document.querySelector("#organization-directory-pagination-label"),
    organizationDirectoryPreviousPage: document.querySelector("#organization-directory-previous-page"),
    organizationDirectoryNextPage: document.querySelector("#organization-directory-next-page"),
    organizationDirectoryMessage: document.querySelector("#organization-directory-message"),
    organizationCreateDialog: document.querySelector("#organization-create-dialog"),
    organizationCreateForm: document.querySelector("#organization-create-form"),
    organizationCreateName: document.querySelector("#organization-create-name"),
    organizationCreateSlug: document.querySelector("#organization-create-slug"),
    organizationCreateMessage: document.querySelector("#organization-create-message"),
    organizationCreateCancelButton: document.querySelector("#organization-create-cancel"),
    organizationCreateSubmitButton: document.querySelector("#organization-create-submit"),
    organizationDeleteDialog: document.querySelector("#organization-delete-dialog"),
    organizationDeleteForm: document.querySelector("#organization-delete-form"),
    organizationDeleteDescription: document.querySelector("#organization-delete-description"),
    organizationDeleteOrganization: document.querySelector("#organization-delete-organization"),
    organizationDeleteConfirmation: document.querySelector("#organization-delete-confirmation"),
    organizationDeleteMessage: document.querySelector("#organization-delete-message"),
    organizationDeleteCancelButton: document.querySelector("#organization-delete-cancel"),
    organizationDeleteSubmitButton: document.querySelector("#organization-delete-submit"),
    organizationNameDialog: document.querySelector("#organization-name-dialog"),
    organizationNameForm: document.querySelector("#organization-name-form"),
    organizationNameInput: document.querySelector("#organization-name-input"),
    organizationNameMessage: document.querySelector("#organization-name-message"),
    organizationNameCancelButton: document.querySelector("#organization-name-cancel"),
    organizationNameSubmitButton: document.querySelector("#organization-name-submit"),
    organizationStatusDialog: document.querySelector("#organization-status-dialog"),
    organizationStatusForm: document.querySelector("#organization-status-form"),
    organizationStatusDialogHeading: document.querySelector("#organization-status-dialog-heading"),
    organizationStatusDialogDescription: document.querySelector("#organization-status-dialog-description"),
    organizationStatusReason: document.querySelector("#organization-status-reason"),
    organizationStatusMessage: document.querySelector("#organization-status-message"),
    organizationStatusCancelButton: document.querySelector("#organization-status-cancel"),
    organizationStatusSubmitButton: document.querySelector("#organization-status-submit"),
    organizationStatusAuditDialog: document.querySelector("#organization-status-audit-dialog"),
    organizationStatusAuditHeading: document.querySelector("#organization-status-audit-heading"),
    organizationStatusAuditOrganization: document.querySelector("#organization-status-audit-organization"),
    organizationStatusAuditCloseButton: document.querySelector("#organization-status-audit-close"),
    organizationStatusAuditFiltersForm: document.querySelector("#organization-status-audit-filters-form"),
    organizationStatusAuditActionFilter: document.querySelector("#organization-status-audit-action-filter"),
    organizationStatusAuditActorFilter: document.querySelector("#organization-status-audit-actor-filter"),
    organizationStatusAuditRequestIdFilter: document.querySelector("#organization-status-audit-request-id-filter"),
    organizationStatusAuditOccurredFrom: document.querySelector("#organization-status-audit-occurred-from"),
    organizationStatusAuditOccurredTo: document.querySelector("#organization-status-audit-occurred-to"),
    organizationStatusAuditRefreshButton: document.querySelector("#organization-status-audit-refresh-button"),
    organizationStatusAuditExportButton: document.querySelector("#organization-status-audit-export-button"),
    organizationStatusAuditTableBody: document.querySelector("#organization-status-audit-table-body"),
    organizationStatusAuditPaginationLabel: document.querySelector("#organization-status-audit-pagination-label"),
    organizationStatusAuditPreviousPage: document.querySelector("#organization-status-audit-previous-page"),
    organizationStatusAuditNextPage: document.querySelector("#organization-status-audit-next-page"),
    organizationStatusAuditMessage: document.querySelector("#organization-status-audit-message"),
    bulkAssetDialog: document.querySelector("#bulk-asset-dialog"),
    bulkAssetForm: document.querySelector("#bulk-asset-form"),
    bulkAssetDialogHeading: document.querySelector("#bulk-asset-dialog-heading"),
    bulkAssetDialogDescription: document.querySelector("#bulk-asset-dialog-description"),
    bulkAssetMessage: document.querySelector("#bulk-asset-message"),
    bulkAssetCancel: document.querySelector("#bulk-asset-cancel"),
    bulkAssetSubmitButton: document.querySelector("#bulk-asset-submit"),
    riskRankingFiltersForm: document.querySelector("#risk-ranking-filters-form"),
    riskRankingEnvironment: document.querySelector("#risk-ranking-environment"),
    riskRankingCriticality: document.querySelector("#risk-ranking-criticality"),
    riskRankingTableBody: document.querySelector("#risk-ranking-table-body"),
    riskRankingPageLabel: document.querySelector("#risk-ranking-page-label"),
    riskRankingPreviousPage: document.querySelector("#risk-ranking-previous-page"),
    riskRankingNextPage: document.querySelector("#risk-ranking-next-page"),
    riskRankingExportButton: document.querySelector("#risk-ranking-export-button"),
    riskRankingMessage: document.querySelector("#risk-ranking-message"),
    findingAssetFilter: document.querySelector("#finding-asset-filter"),
    findingAssetFilterName: document.querySelector("#finding-asset-filter-name"),
    clearFindingAssetFilter: document.querySelector("#clear-finding-asset-filter"),
    filtersForm: document.querySelector("#filters-form"),
    searchInput: document.querySelector("#search-input"),
    severityFilter: document.querySelector("#severity-filter"),
    statusFilter: document.querySelector("#status-filter"),
    createdFromFilter: document.querySelector("#created-from-filter"),
    createdToFilter: document.querySelector("#created-to-filter"),
    dueAtFromFilter: document.querySelector("#due-at-from-filter"),
    dueAtToFilter: document.querySelector("#due-at-to-filter"),
    findingsSortBy: document.querySelector("#findings-sort-by"),
    findingsSortDirection: document.querySelector("#findings-sort-direction"),
    findingsExportButton: document.querySelector("#findings-export-button"),
    findingsSelectionHeader: document.querySelector("#findings-selection-header"),
    selectAllFindings: document.querySelector("#select-all-findings"),
    bulkActionsToolbar: document.querySelector("#bulk-actions-toolbar"),
    bulkSelectionCount: document.querySelector("#bulk-selection-count"),
    bulkSelectionLimit: document.querySelector("#bulk-selection-limit"),
    bulkStatusButton: document.querySelector("#bulk-status-button"),
    bulkSeverityButton: document.querySelector("#bulk-severity-button"),
    bulkDueDateButton: document.querySelector("#bulk-due-date-button"),
    bulkAssetButton: document.querySelector("#bulk-asset-button"),
    bulkDeleteFindingsButton: document.querySelector("#bulk-delete-findings-button"),
    clearBulkSelectionButton: document.querySelector("#clear-bulk-selection-button"),
    findingsTableBody: document.querySelector("#findings-table-body"),
    bulkFindingDialog: document.querySelector("#bulk-finding-dialog"),
    bulkFindingForm: document.querySelector("#bulk-finding-form"),
    bulkFindingDialogHeading: document.querySelector("#bulk-finding-dialog-heading"),
    bulkFindingDialogDescription: document.querySelector("#bulk-finding-dialog-description"),
    bulkFindingStatusField: document.querySelector("#bulk-finding-status-field"),
    bulkFindingStatus: document.querySelector("#bulk-finding-status"),
    bulkFindingSeverityField: document.querySelector("#bulk-finding-severity-field"),
    bulkFindingSeverity: document.querySelector("#bulk-finding-severity"),
    bulkFindingReasonField: document.querySelector("#bulk-finding-reason-field"),
    bulkFindingReason: document.querySelector("#bulk-finding-reason"),
    bulkFindingDueAtField: document.querySelector("#bulk-finding-due-at-field"),
    bulkFindingDueAt: document.querySelector("#bulk-finding-due-at"),
    bulkFindingClearDueAtOption: document.querySelector("#bulk-finding-clear-due-at-option"),
    bulkFindingClearDueAt: document.querySelector("#bulk-finding-clear-due-at"),
    bulkFindingAssetField: document.querySelector("#bulk-finding-asset-field"),
    bulkFindingAsset: document.querySelector("#bulk-finding-asset"),
    bulkFindingClearAssetOption: document.querySelector("#bulk-finding-clear-asset-option"),
    bulkFindingClearAsset: document.querySelector("#bulk-finding-clear-asset"),
    bulkFindingMessage: document.querySelector("#bulk-finding-message"),
    bulkFindingCancel: document.querySelector("#bulk-finding-cancel"),
    bulkFindingSubmitButton: document.querySelector("#bulk-finding-submit"),
    bulkDeleteFindingDialog: document.querySelector("#bulk-delete-finding-dialog"),
    bulkDeleteFindingForm: document.querySelector("#bulk-delete-finding-form"),
    bulkDeleteFindingDescription: document.querySelector("#bulk-delete-finding-description"),
    bulkDeleteFindingConfirmation: document.querySelector("#bulk-delete-finding-confirmation"),
    bulkDeleteFindingMessage: document.querySelector("#bulk-delete-finding-message"),
    bulkDeleteFindingCancel: document.querySelector("#bulk-delete-finding-cancel"),
    bulkDeleteFindingSubmitButton: document.querySelector("#bulk-delete-finding-submit"),
    paginationLabel: document.querySelector("#pagination-label"),
    previousPage: document.querySelector("#previous-page"),
    nextPage: document.querySelector("#next-page"),
    findingDetail: document.querySelector("#finding-detail"),
    detailBackButton: document.querySelector("#detail-back-button"),
    detailMessage: document.querySelector("#detail-message"),
    detailTitle: document.querySelector("#detail-title"),
    detailBadges: document.querySelector("#detail-badges"),
    detailCreatedAt: document.querySelector("#detail-created-at"),
    detailUpdatedAt: document.querySelector("#detail-updated-at"),
    detailDueAt: document.querySelector("#detail-due-at"),
    detailAssetId: document.querySelector("#detail-asset-id"),
    detailDescription: document.querySelector("#detail-description"),
    assetLinkForm: document.querySelector("#asset-link-form"),
    assetLinkSelect: document.querySelector("#asset-link-select"),
    assetLinkMessage: document.querySelector("#asset-link-message"),
    assetLinkSubmitButton: document.querySelector("#asset-link-submit"),
    auditList: document.querySelector("#audit-list"),
    auditPreviousPage: document.querySelector("#audit-previous-page"),
    auditNextPage: document.querySelector("#audit-next-page"),
    auditPageLabel: document.querySelector("#audit-page-label"),
    commentsPreviousPage: document.querySelector("#comments-previous-page"),
    commentsNextPage: document.querySelector("#comments-next-page"),
    commentsPageLabel: document.querySelector("#comments-page-label"),
    commentsCount: document.querySelector("#comments-count"),
    commentsList: document.querySelector("#comments-list"),
    commentHistoryDialog: document.querySelector("#comment-history-dialog"),
    commentHistoryCaption: document.querySelector("#comment-history-caption"),
    commentHistoryList: document.querySelector("#comment-history-list"),
    commentHistoryMessage: document.querySelector("#comment-history-message"),
    commentHistoryExportButton: document.querySelector("#comment-history-export-button"),
    commentHistoryCloseButton: document.querySelector("#comment-history-close"),
    commentHistoryPageLabel: document.querySelector("#comment-history-page-label"),
    commentHistoryPreviousPage: document.querySelector("#comment-history-previous-page"),
    commentHistoryNextPage: document.querySelector("#comment-history-next-page"),
    commentForm: document.querySelector("#comment-form"),
    commentInput: document.querySelector("#comment-input"),
    commentMessage: document.querySelector("#comment-message"),
    commentSubmitButton: document.querySelector("#comment-submit-button"),
    statusForm: document.querySelector("#status-form"),
    statusSelect: document.querySelector("#status-select"),
    statusReason: document.querySelector("#status-reason"),
    statusMessage: document.querySelector("#status-message"),
    statusSubmitButton: document.querySelector("#status-submit-button")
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

const findingTrendSeverityOrder = ["CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO"];
const findingTrendColors = {
    CRITICAL: "#ff6f7d",
    HIGH: "#f18a72",
    MEDIUM: "#f2bd61",
    LOW: "#55b8ff",
    INFO: "#9b8cff"
};
const findingTrendIntervalLabels = {
    DAY: "día",
    WEEK: "semana",
    MONTH: "mes"
};
const findingTrendDateFormatter = new Intl.DateTimeFormat("es-ES", {
    day: "2-digit",
    month: "2-digit",
    year: "2-digit",
    timeZone: "UTC"
});

const statusLabels = {
    OPEN: "Abierto",
    IN_PROGRESS: "En curso",
    RESOLVED: "Resuelto",
    FALSE_POSITIVE: "Falso positivo"
};

const assetTypeLabels = {
    APPLICATION: "Aplicación",
    API: "API",
    SERVER: "Servidor",
    DATABASE: "Base de datos",
    REPOSITORY: "Repositorio",
    OTHER: "Otro"
};

const assetEnvironmentLabels = {
    PRODUCTION: "Producción",
    STAGING: "Preproducción",
    TEST: "Pruebas",
    DEVELOPMENT: "Desarrollo",
    OTHER: "Otro"
};

const assetCriticalityLabels = {
    CRITICAL: "Crítica",
    HIGH: "Alta",
    MEDIUM: "Media",
    LOW: "Baja"
};

const assetStatusLabels = {
    ACTIVE: "Activo",
    ARCHIVED: "Archivado"
};

const assetAuditActionLabels = {
    CREATED: "Activo creado",
    UPDATED: "Activo actualizado",
    ARCHIVED: "Activo archivado",
    RESTORED: "Activo reactivado",
    DELETED: "Activo eliminado"
};

const allowedStatusTransitions = {
    OPEN: ["IN_PROGRESS", "RESOLVED", "FALSE_POSITIVE"],
    IN_PROGRESS: ["OPEN", "RESOLVED", "FALSE_POSITIVE"],
    RESOLVED: ["OPEN"],
    FALSE_POSITIVE: ["OPEN"]
};

const auditActionLabels = {
    CREATED: "Hallazgo creado",
    UPDATED: "Hallazgo actualizado",
    STATUS_CHANGED: "Estado actualizado",
    SEVERITY_CHANGED: "Severidad actualizada",
    DUE_DATE_CHANGED: "Fecha límite actualizada",
    ASSET_LINK_CHANGED: "Activo asociado actualizado",
    DELETED: "Hallazgo eliminado",
    COMMENTED: "Comentario añadido",
    COMMENT_EDITED: "Comentario editado"
};

const overviewSections = [
    document.querySelector("#resumen"),
    document.querySelector(".summary-grid"),
    document.querySelector("#finding-trends-panel"),
    document.querySelector("#overdue-panel"),
    document.querySelector("#due-soon-panel"),
    document.querySelector(".content-grid"),
    document.querySelector("#hallazgos"),
    document.querySelector("#activos"),
    document.querySelector(".page-footer")
];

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

function hasRealmRole(role) {
    const roles = currentAccessTokenPayload()?.realm_access?.roles;
    return Array.isArray(roles) && roles.includes(role);
}

function currentAccessTokenPayload() {
    if (!accessToken) {
        return null;
    }

    try {
        const payloadPart = accessToken.split(".")[1];
        const base64 = payloadPart.replaceAll("-", "+").replaceAll("_", "/");
        const paddedBase64 = base64 + "=".repeat((4 - base64.length % 4) % 4);
        const decoded = atob(paddedBase64);
        const bytes = Uint8Array.from(decoded, (character) => character.charCodeAt(0));
        return JSON.parse(new TextDecoder().decode(bytes));
    } catch {
        return null;
    }
}

function currentActorUsername() {
    const username = currentAccessTokenPayload()?.preferred_username;
    return typeof username === "string" && username.trim() ? username : null;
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
    csvImportRequestSequence += 1;
    csvImportType = null;
    csvImportValidatedFile = null;
    csvImportBusy = false;
    selectedFindingId = null;
    selectedFindingIds.clear();
    bulkFindingAction = null;
    bulkFindingBusy = false;
    selectedAssetIds.clear();
    bulkAssetAction = null;
    bulkAssetBusy = false;
    assetCatalogVersion += 1;
    assetCatalogLoading = null;
    assetCatalogLoaded = false;
    assetsById = new Map();
    elements.overdueSeverityFilter.value = "";
    elements.overdueAssetFilter.replaceChildren(new Option("Todos los activos", ""));
    currentFinding = null;
    currentEditingAssetId = null;
    findingAssetFilterId = null;
    assetRequestSequence += 1;
    assetSummaryRequestSequence += 1;
    assetAuditRequestSequence += 1;
    assetAuditCurrentPage = 0;
    assetAuditTotalPages = 0;
    assetAuditAssetId = null;
    assetAuditAssetName = null;
    assetsCurrentPage = 0;
    assetsTotalPages = 0;
    organizationDirectoryRequestSequence += 1;
    organizationDirectoryPage = 0;
    organizationDirectoryTotalPages = 0;
    organizationStatusAuditRequestSequence += 1;
    organizationStatusAuditOrganizationId = null;
    organizationStatusAuditOrganizationName = null;
    organizationStatusAuditCurrentPage = 0;
    organizationStatusAuditTotalPages = 0;
    editingOrganization = null;
    changingOrganizationStatus = null;
    organizationCreateBusy = false;
    organizationCreateSlugManuallyEdited = false;
    deletingOrganization = null;
    organizationDeleteBusy = false;

    elements.dashboard.hidden = true;
    elements.connectedUser.hidden = true;
    elements.loginPanel.hidden = false;
    elements.organizationNavigationLink.hidden = true;
    elements.organizationAdminPanel.hidden = true;
    if (elements.createFindingDialog.open) {
        elements.createFindingDialog.close();
    }
    if (elements.editFindingDialog.open) {
        elements.editFindingDialog.close();
    }
    if (elements.assetDialog.open) {
        elements.assetDialog.close();
    }
    if (elements.csvImportDialog.open) {
        elements.csvImportDialog.close();
    }
    if (elements.bulkFindingDialog.open) {
        elements.bulkFindingDialog.close();
    }
    if (elements.bulkDeleteFindingDialog.open) {
        elements.bulkDeleteFindingDialog.close();
    }
    if (elements.bulkAssetDialog.open) {
        elements.bulkAssetDialog.close();
    }
    if (elements.organizationNameDialog.open) {
        elements.organizationNameDialog.close();
    }
    if (elements.organizationStatusDialog.open) {
        elements.organizationStatusDialog.close();
    }
    if (elements.organizationStatusAuditDialog.open) {
        elements.organizationStatusAuditDialog.close();
    }
    if (elements.organizationCreateDialog.open) {
        elements.organizationCreateDialog.close();
    }
    if (elements.organizationDeleteDialog.open) {
        elements.organizationDeleteDialog.close();
    }
    closeCommentHistoryDialog();
    elements.createFindingForm.reset();
    elements.createFindingMessage.textContent = "";
    elements.editFindingForm.reset();
    elements.editFindingMessage.textContent = "";
    elements.editFindingButton.disabled = true;
    elements.assetForm.reset();
    elements.assetFormMessage.textContent = "";
    elements.csvImportForm.reset();
    elements.csvImportSummary.hidden = true;
    elements.csvImportErrors.hidden = true;
    elements.csvImportErrorsList.replaceChildren();
    elements.csvImportMessage.textContent = "";
    elements.csvImportMessage.classList.remove("error");
    elements.csvImportCommitButton.hidden = true;
    elements.csvImportCommitButton.disabled = false;
    elements.csvImportFile.disabled = false;
    elements.csvImportTemplateButton.disabled = false;
    elements.csvImportValidateButton.disabled = false;
    elements.csvImportCancelButton.disabled = false;
    elements.bulkFindingForm.reset();
    setMessage(elements.bulkFindingMessage, "");
    elements.bulkFindingCancel.disabled = false;
    elements.bulkDeleteFindingForm.reset();
    setMessage(elements.bulkDeleteFindingMessage, "");
    elements.bulkDeleteFindingCancel.disabled = false;
    elements.bulkDeleteFindingSubmitButton.disabled = true;
    updateBulkFindingSelection();
    elements.bulkAssetForm.reset();
    setMessage(elements.bulkAssetMessage, "");
    elements.bulkAssetCancel.disabled = false;
    updateBulkAssetSelection();

    elements.organizationName.textContent = "Organización";
    elements.organizationHeading.textContent = "—";
    elements.organizationSlug.textContent = "—";
    elements.organizationStatus.textContent = "—";
    elements.totalFindings.textContent = "—";
    elements.openFindings.textContent = "—";
    elements.inProgressFindings.textContent = "—";
    elements.resolvedFindings.textContent = "—";
    elements.severityChart.replaceChildren();
    findingTrendsRequestSequence += 1;
    resetFindingTrendPanel();
    overdueRequestSequence += 1;
    overduePage = 0;
    overdueTotalPages = 0;
    elements.overdueTotal.textContent = "—";
    elements.overdueStatusSummary.replaceChildren();
    elements.overdueSeveritySummary.replaceChildren();
    elements.overdueCaption.textContent = [
        "Hallazgos abiertos o en curso con fecha límite alcanzada o superada.",
        "La exportación CSV admite hasta 1000 filas."
    ].join(" ");
    elements.overdueRefreshButton.disabled = false;
    elements.overdueExportButton.disabled = false;
    renderOverduePlaceholder("Inicia sesión para consultar los hallazgos vencidos.");
    elements.overduePageLabel.textContent = "Página 1 de 1";
    elements.overduePreviousPage.disabled = true;
    elements.overdueNextPage.disabled = true;
    setMessage(elements.overdueMessage, "");
    dueSoonRequestSequence += 1;
    dueSoonPage = 0;
    dueSoonTotalPages = 0;
    elements.dueSoonDays.value = "7";
    elements.dueSoonSeverityFilter.value = "";
    elements.dueSoonAssetFilter.replaceChildren(new Option("Todos los activos", ""));
    elements.dueSoonDays.disabled = false;
    elements.dueSoonRefresh.disabled = false;
    elements.dueSoonExportButton.disabled = false;
    elements.dueSoonTotal.textContent = "—";
    elements.dueSoonOpen.textContent = "Abiertos: —";
    elements.dueSoonInProgress.textContent = "En curso: —";
    elements.dueSoonCaption.textContent = "Hallazgos abiertos o en curso con fecha límite durante los próximos 7 días.";
    elements.dueSoonList.replaceChildren();
    elements.dueSoonMessage.textContent = "";
    elements.dueSoonPageLabel.textContent = "Página 1 de 1";
    elements.dueSoonPreviousPage.disabled = true;
    elements.dueSoonNextPage.disabled = true;
    elements.findingsExportButton.disabled = false;
    elements.findingsTableBody.replaceChildren();
    elements.assetsTableBody.replaceChildren();
    elements.assetsTotal.textContent = "—";
    elements.assetsActive.textContent = "—";
    elements.assetsArchived.textContent = "—";
    elements.assetsSummaryFiltersForm.reset();
    elements.assetsSummaryCaption.textContent =
        "El resumen abarca todas las fechas de creación. El rango no modifica el listado.";
    setMessage(elements.assetsSummaryMessage, "");
    elements.assetsPaginationLabel.textContent = "Página 1 de 1";
    elements.assetsPreviousPage.disabled = true;
    elements.assetsNextPage.disabled = true;
    elements.assetsMessage.textContent = "";
    elements.assetsExportButton.disabled = false;
    elements.assetsSearch.value = "";
    elements.assetsTypeFilter.value = "";
    elements.assetsEnvironmentFilter.value = "";
    elements.assetsCriticalityFilter.value = "";
    elements.assetsStatusFilter.value = "";
    elements.assetAuditFiltersForm.reset();
    elements.assetAuditHeading.textContent = "Auditoría del inventario";
    elements.assetAuditDescription.hidden = false;
    elements.assetAuditScope.textContent = "";
    elements.assetAuditScope.hidden = true;
    elements.assetAuditGlobalButton.hidden = true;
    elements.assetAuditExportButton.hidden = false;
    renderAssetAuditPlaceholder("Pulsa «Consultar historial» para cargar los eventos.");
    elements.assetAuditPaginationLabel.textContent = "Página 1 de 1";
    elements.assetAuditPreviousPage.disabled = true;
    elements.assetAuditNextPage.disabled = true;
    elements.assetAuditRefreshButton.disabled = false;
    elements.assetAuditExportButton.disabled = false;
    setMessage(elements.assetAuditMessage, "");
    organizationAuditRequestSequence += 1;
    organizationAuditCurrentPage = 0;
    organizationAuditTotalPages = 0;
    elements.organizationAuditFiltersForm.reset();
    renderOrganizationAuditPlaceholder("Pulsa «Consultar historial» para cargar los eventos.");
    elements.organizationAuditPaginationLabel.textContent = "Página 1 de 1";
    elements.organizationAuditPreviousPage.disabled = true;
    elements.organizationAuditNextPage.disabled = true;
    elements.organizationAuditRefreshButton.disabled = false;
    elements.organizationAuditExportButton.disabled = false;
    setMessage(elements.organizationAuditMessage, "");
    elements.organizationDirectoryFiltersForm.reset();
    renderOrganizationDirectoryPlaceholder("Pulsa «Actualizar» para consultar el directorio.");
    elements.organizationDirectoryPaginationLabel.textContent = "Página 1 de 1";
    elements.organizationDirectoryPreviousPage.disabled = true;
    elements.organizationDirectoryNextPage.disabled = true;
    elements.organizationDirectoryRefreshButton.disabled = false;
    setMessage(elements.organizationDirectoryMessage, "");
    elements.organizationCreateForm.reset();
    setMessage(elements.organizationCreateMessage, "");
    elements.organizationCreateButton.disabled = false;
    elements.organizationCreateSubmitButton.disabled = false;
    elements.organizationCreateCancelButton.disabled = false;
    elements.organizationDeleteForm.reset();
    setMessage(elements.organizationDeleteMessage, "");
    elements.organizationDeleteSubmitButton.disabled = false;
    elements.organizationDeleteCancelButton.disabled = false;
    elements.organizationNameForm.reset();
    setMessage(elements.organizationNameMessage, "");
    elements.organizationNameSubmitButton.disabled = false;
    elements.organizationNameCancelButton.disabled = false;
    elements.organizationStatusForm.reset();
    setMessage(elements.organizationStatusMessage, "");
    elements.organizationStatusSubmitButton.disabled = false;
    elements.organizationStatusCancelButton.disabled = false;
    elements.organizationStatusAuditFiltersForm.reset();
    renderOrganizationStatusAuditPlaceholder("Selecciona una organización para consultar la auditoría.");
    elements.organizationStatusAuditPaginationLabel.textContent = "Página 1 de 1";
    elements.organizationStatusAuditPreviousPage.disabled = true;
    elements.organizationStatusAuditNextPage.disabled = true;
    elements.organizationStatusAuditRefreshButton.disabled = false;
    elements.organizationStatusAuditExportButton.disabled = false;
    setMessage(elements.organizationStatusAuditMessage, "");
    riskRankingRequestSequence += 1;
    riskRankingPage = 0;
    riskRankingTotalPages = 0;
    elements.riskRankingEnvironment.value = "";
    elements.riskRankingCriticality.value = "";
    elements.riskRankingTableBody.replaceChildren();
    elements.riskRankingPageLabel.textContent = "Página 1 de 1";
    elements.riskRankingPreviousPage.disabled = true;
    elements.riskRankingNextPage.disabled = true;
    elements.riskRankingExportButton.disabled = false;
    elements.riskRankingMessage.textContent = "";
    elements.createAssetButton.hidden = true;
    elements.importFindingsButton.hidden = true;
    elements.importAssetsButton.hidden = true;
    elements.assetsReadOnlyNote.hidden = true;
    elements.findingAssetFilter.hidden = true;
    elements.findingAssetFilterName.textContent = "";
    elements.findingDetail.hidden = true;
    elements.detailTitle.textContent = "—";
    elements.detailDescription.textContent = "";
    elements.detailCreatedAt.textContent = "—";
    elements.detailUpdatedAt.textContent = "—";
    elements.detailDueAt.textContent = "—";
    elements.detailAssetId.textContent = "—";
    elements.detailBadges.replaceChildren();
    elements.auditList.replaceChildren();
    elements.commentsList.replaceChildren();
    elements.auditPageLabel.textContent = "Página 1 de 1";
    elements.commentsPageLabel.textContent = "Página 1 de 1";
    elements.auditPreviousPage.disabled = true;
    elements.auditNextPage.disabled = true;
    elements.commentsPreviousPage.disabled = true;
    elements.commentsNextPage.disabled = true;
    auditCurrentPage = 0;
    auditTotalPages = 0;
    commentsCurrentPage = 0;
    commentsTotalPages = 0;
    elements.commentsCount.textContent = "0 comentarios";
    elements.commentInput.value = "";
    elements.statusSelect.replaceChildren();
    elements.statusReason.value = "";
    elements.statusMessage.textContent = "";
    elements.statusSubmitButton.disabled = true;
    elements.assetLinkSelect.replaceChildren(new Option("Sin activo asociado", ""));
    elements.assetLinkSelect.disabled = true;
    elements.assetLinkMessage.textContent = "";
    elements.assetLinkSubmitButton.disabled = true;
    elements.detailMessage.textContent = "";
    elements.commentMessage.textContent = "";
    findingListNeedsRefresh = false;

    overviewSections.forEach((section) => {
        if (section) {
            section.hidden = false;
        }
    });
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

async function apiRequest(
    path,
    { method = "GET", body, acceptedErrorStatuses = [] } = {}
) {
    if (!accessToken) {
        throw new Error("La sesión ha terminado. Inicia sesión de nuevo.");
    }

    if (tokenExpiresAt > 0 && Date.now() >= tokenExpiresAt - 5000) {
        clearLocalSession();
        throw new Error("El token ha caducado. Inicia sesión de nuevo.");
    }

    const headers = {
        Accept: "application/json",
        Authorization: `Bearer ${accessToken}`
    };

    const requestOptions = {
        method,
        cache: "no-store",
        headers
    };

    if (body !== undefined) {
        if (body instanceof FormData) {
            requestOptions.body = body;
        } else {
            headers["Content-Type"] = "application/json";
            requestOptions.body = JSON.stringify(body);
        }
    }

    const response = await fetch(path, requestOptions);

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

    let responseBody = null;
    const contentType = response.headers.get("Content-Type") || "";

    if (response.status !== 204 && contentType.includes("json")) {
        try {
            responseBody = await response.json();
        } catch {
            responseBody = null;
        }
    }

    if (!response.ok && !acceptedErrorStatuses.includes(response.status)) {
        throw new Error(
            responseBody?.message || `La API respondió con HTTP ${response.status}.`
        );
    }

    return responseBody;
}

function apiGet(path) {
    return apiRequest(path);
}

function apiPost(path, body) {
    return apiRequest(path, { method: "POST", body });
}

function apiPut(path, body) {
    return apiRequest(path, { method: "PUT", body });
}

function apiDelete(path, body) {
    return apiRequest(path, { method: "DELETE", body });
}

function csvImportConfig(type = csvImportType) {
    if (type === "findings") {
        return {
            type,
            label: "hallazgos",
            apiPath: "/api/v1/findings",
            templatePath: "/api/v1/findings/import/template",
            templateName: "findings-import-template.csv",
            description: "Carga hallazgos nuevos. Descarga la plantilla para consultar las columnas y valores aceptados."
        };
    }

    if (type === "assets") {
        return {
            type,
            label: "activos",
            apiPath: "/api/v1/assets",
            templatePath: "/api/v1/assets/import/template",
            templateName: "assets-import-template.csv",
            description: "Carga activos en el inventario de tu organización. Descarga la plantilla para consultar las columnas y valores aceptados."
        };
    }

    return null;
}

function canImportCsv(config) {
    if (!config) {
        return false;
    }

    if (config.type === "assets") {
        return hasRealmRole("ADMIN");
    }

    return hasRealmRole("ANALYST") || hasRealmRole("ADMIN");
}

function canManageBulkFindingActions() {
    return hasRealmRole("ANALYST") || hasRealmRole("ADMIN");
}

function updateBulkFindingSelection() {
    const canManage = canManageBulkFindingActions();
    const selectedCount = selectedFindingIds.size;
    const visibleCheckboxes = Array.from(
        elements.findingsTableBody.querySelectorAll("[data-select-finding-id]")
    );

    elements.findingsSelectionHeader.hidden = !canManage;
    elements.bulkActionsToolbar.hidden = !canManage || selectedCount === 0;
    elements.bulkSelectionCount.textContent =
        `${formatNumber(selectedCount)} ${selectedCount === 1 ? "hallazgo seleccionado" : "hallazgos seleccionados"}`;
    elements.bulkSelectionLimit.hidden = selectedCount < BULK_FINDINGS_MAX_ITEMS;

    visibleCheckboxes.forEach((checkbox) => {
        const findingId = checkbox.dataset.selectFindingId;
        const isSelected = selectedFindingIds.has(findingId);
        checkbox.checked = isSelected;
        checkbox.disabled = !canManage
            || bulkFindingBusy
            || !findingId
            || (!isSelected && selectedCount >= BULK_FINDINGS_MAX_ITEMS);
    });

    const selectedOnPage = visibleCheckboxes.filter((checkbox) => checkbox.checked).length;
    elements.selectAllFindings.checked = visibleCheckboxes.length > 0
        && selectedOnPage === visibleCheckboxes.length;
    elements.selectAllFindings.indeterminate = selectedOnPage > 0
        && selectedOnPage < visibleCheckboxes.length;
    elements.selectAllFindings.disabled = !canManage
        || bulkFindingBusy
        || visibleCheckboxes.length === 0;
    elements.bulkStatusButton.disabled = bulkFindingBusy;
    elements.bulkSeverityButton.disabled = bulkFindingBusy;
    elements.bulkDueDateButton.disabled = bulkFindingBusy;
    elements.bulkAssetButton.disabled = bulkFindingBusy;
    elements.bulkDeleteFindingsButton.hidden = !hasRealmRole("ADMIN");
    elements.bulkDeleteFindingsButton.disabled = bulkFindingBusy;
    elements.clearBulkSelectionButton.disabled = bulkFindingBusy;
}

function configureBulkFindingStatusOptions() {
    const selectedFindings = Array.from(selectedFindingIds.values());
    const availableStatuses = Object.keys(statusLabels).filter((status) =>
        selectedFindings.length > 0
        && selectedFindings.every((finding) =>
            (allowedStatusTransitions[finding.status] || []).includes(status)
        )
    );
    const placeholder = new Option(
        availableStatuses.length
            ? "Selecciona un estado"
            : "No hay un estado común permitido para esta selección",
        "",
        true,
        true
    );

    placeholder.disabled = true;
    elements.bulkFindingStatus.replaceChildren(placeholder);

    availableStatuses.forEach((status) => {
        elements.bulkFindingStatus.append(new Option(statusLabels[status], status));
    });
}

function updateBulkFindingSubmitButton() {
    const hasSelection = selectedFindingIds.size > 0
        && selectedFindingIds.size <= BULK_FINDINGS_MAX_ITEMS;
    let actionIsReady = false;
    if (bulkFindingAction === "status") {
        actionIsReady = Boolean(elements.bulkFindingStatus.value);
    } else if (bulkFindingAction === "severity") {
        actionIsReady = Boolean(elements.bulkFindingSeverity.value);
    } else if (bulkFindingAction === "dueAt") {
        actionIsReady = elements.bulkFindingClearDueAt.checked
            || elements.bulkFindingDueAt.validity.valid;
    } else if (bulkFindingAction === "asset") {
        actionIsReady = elements.bulkFindingClearAsset.checked
            || Boolean(elements.bulkFindingAsset.value);
    }

    elements.bulkFindingSubmitButton.disabled = bulkFindingBusy
        || !canManageBulkFindingActions()
        || !hasSelection
        || !actionIsReady;
}

function configureBulkFindingAssetOptions() {
    const selectedAssetId = elements.bulkFindingAsset.value;
    const activeAssets = [...assetsById.values()]
        .filter((asset) => asset?.id && asset.status === "ACTIVE")
        .sort((left, right) => {
            const nameOrder = String(left.name || "").localeCompare(String(right.name || ""), "es");
            return nameOrder || String(left.identifier || "").localeCompare(String(right.identifier || ""), "es");
        });
    const placeholder = new Option(
        activeAssets.length ? "Selecciona un activo" : "No hay activos activos disponibles",
        "",
        true,
        true
    );

    placeholder.disabled = true;
    const options = [placeholder];
    activeAssets.forEach((asset) => {
        const label = asset.identifier
            ? `${asset.name || "Activo"} · ${asset.identifier}`
            : asset.name || "Activo";
        options.push(new Option(label, String(asset.id)));
    });

    elements.bulkFindingAsset.replaceChildren(...options);
    elements.bulkFindingAsset.value = activeAssets.some((asset) => String(asset.id) === selectedAssetId)
        ? selectedAssetId
        : "";
    elements.bulkFindingAsset.disabled = activeAssets.length === 0
        || elements.bulkFindingClearAsset.checked;
    elements.bulkFindingAsset.required = activeAssets.length > 0
        && !elements.bulkFindingClearAsset.checked;
    updateBulkFindingSubmitButton();
}

async function openBulkFindingDialog(action) {
    if (!canManageBulkFindingActions()) {
        setPageMessage("Solo ANALYST y ADMIN pueden modificar hallazgos.", true);
        return;
    }

    if (selectedFindingIds.size === 0 || selectedFindingIds.size > BULK_FINDINGS_MAX_ITEMS) {
        setPageMessage("Selecciona entre 1 y 100 hallazgos para continuar.", true);
        return;
    }

    bulkFindingAction = action;
    elements.bulkFindingForm.reset();
    setMessage(elements.bulkFindingMessage, "");
    elements.bulkFindingStatusField.hidden = action !== "status";
    elements.bulkFindingSeverityField.hidden = action !== "severity";
    elements.bulkFindingReasonField.hidden = action !== "status";
    elements.bulkFindingDueAtField.hidden = action !== "dueAt";
    elements.bulkFindingClearDueAtOption.hidden = action !== "dueAt";
    elements.bulkFindingAssetField.hidden = action !== "asset";
    elements.bulkFindingClearAssetOption.hidden = action !== "asset";
    elements.bulkFindingDueAt.disabled = false;
    elements.bulkFindingClearDueAt.checked = false;
    elements.bulkFindingDueAt.required = action === "dueAt";
    elements.bulkFindingAsset.disabled = action !== "asset";
    elements.bulkFindingClearAsset.checked = false;
    elements.bulkFindingAsset.required = action === "asset";
    elements.bulkFindingSeverity.disabled = action !== "severity";
    elements.bulkFindingSeverity.required = action === "severity";

    if (action === "status") {
        elements.bulkFindingDialogHeading.textContent = "Cambiar estado en lote";
        elements.bulkFindingDialogDescription.textContent =
            `Selecciona el nuevo estado para ${selectedFindingIds.size} hallazgos. El servidor valida todas las transiciones antes de aplicar el cambio.`;
        configureBulkFindingStatusOptions();
    } else if (action === "dueAt") {
        elements.bulkFindingDialogHeading.textContent = "Actualizar fecha límite en lote";
        elements.bulkFindingDialogDescription.textContent =
            `Puedes asignar una fecha límite o quitarla de ${selectedFindingIds.size} hallazgos. La operación es atómica y queda registrada en auditoría.`;
    } else if (action === "asset") {
        elements.bulkFindingDialogHeading.textContent = "Actualizar activo asociado en lote";
        elements.bulkFindingDialogDescription.textContent =
            `Puedes asociar un activo disponible o quitar la asociación de ${selectedFindingIds.size} hallazgos. La operación es atómica y queda registrada en auditoría.`;
        elements.bulkFindingAsset.disabled = true;
        elements.bulkFindingAsset.replaceChildren(new Option("Cargando activos…", ""));
    } else if (action === "severity") {
        elements.bulkFindingDialogHeading.textContent = "Actualizar severidad en lote";
        elements.bulkFindingDialogDescription.textContent =
            `Selecciona la nueva severidad para ${selectedFindingIds.size} hallazgos. La operación es atómica y queda registrada en auditoría.`;
    } else {
        setPageMessage("Selecciona una acción válida para los hallazgos.", true);
        return;
    }

    updateBulkFindingSubmitButton();
    elements.bulkFindingDialog.showModal();
    if (action === "status") {
        elements.bulkFindingStatus.focus();
    } else if (action === "severity") {
        elements.bulkFindingSeverity.focus();
    } else if (action === "dueAt") {
        elements.bulkFindingDueAt.focus();
    } else {
        elements.bulkFindingClearAsset.focus();
        try {
            await ensureAssetCatalogLoaded();
            if (elements.bulkFindingDialog.open) {
                configureBulkFindingAssetOptions();
                if (!elements.bulkFindingClearAsset.checked) {
                    elements.bulkFindingAsset.focus();
                }
            }
        } catch (error) {
            if (elements.bulkFindingDialog.open) {
                setMessage(
                    elements.bulkFindingMessage,
                    error.message || "No se pudieron cargar los activos.",
                    true
                );
            }
        }
    }
}

function clearBulkFindingSelection() {
    selectedFindingIds.clear();
    updateBulkFindingSelection();
}

async function submitBulkFindingAction(event) {
    event.preventDefault();

    if (!canManageBulkFindingActions()) {
        setMessage(elements.bulkFindingMessage, "Tu usuario no tiene permisos para modificar hallazgos.", true);
        return;
    }

    const findingIds = Array.from(selectedFindingIds.keys());
    if (findingIds.length === 0 || findingIds.length > BULK_FINDINGS_MAX_ITEMS) {
        setMessage(elements.bulkFindingMessage, "Selecciona entre 1 y 100 hallazgos para continuar.", true);
        return;
    }

    let path;
    let body;
    let successMessage;

    if (bulkFindingAction === "status") {
        const reason = elements.bulkFindingReason.value.trim();
        const reasonLength = Array.from(reason).length;

        if (reasonLength > 0 && (reasonLength < 10 || reasonLength > 500)) {
            setMessage(
                elements.bulkFindingMessage,
                "El motivo debe tener entre 10 y 500 caracteres si se indica.",
                true
            );
            elements.bulkFindingReason.focus();
            return;
        }

        path = "/api/v1/findings/status/bulk";
        body = {
            findingIds,
            status: elements.bulkFindingStatus.value
        };
        if (reason) {
            body.reason = reason;
        }
        successMessage = `Se actualizó el estado de ${findingIds.length} ${findingIds.length === 1 ? "hallazgo" : "hallazgos"}.`;
    } else if (bulkFindingAction === "dueAt") {
        const clearDueAt = elements.bulkFindingClearDueAt.checked;
        let dueAt = null;
        if (!clearDueAt) {
            const selectedDueAt = new Date(elements.bulkFindingDueAt.value);
            if (!elements.bulkFindingDueAt.value || Number.isNaN(selectedDueAt.getTime())) {
                setMessage(elements.bulkFindingMessage, "Indica una fecha límite válida o marca la opción para quitarla.", true);
                elements.bulkFindingDueAt.focus();
                return;
            }
            dueAt = selectedDueAt.toISOString();
        }
        path = "/api/v1/findings/due-at/bulk";
        body = {
            findingIds,
            dueAt
        };
        successMessage = clearDueAt
            ? `Se quitó la fecha límite a ${findingIds.length} ${findingIds.length === 1 ? "hallazgo" : "hallazgos"}.`
            : `Se asignó la nueva fecha límite a ${findingIds.length} ${findingIds.length === 1 ? "hallazgo" : "hallazgos"}.`;
    } else if (bulkFindingAction === "severity") {
        const severity = elements.bulkFindingSeverity.value;
        if (!severity) {
            setMessage(elements.bulkFindingMessage, "Selecciona una severidad.", true);
            elements.bulkFindingSeverity.focus();
            return;
        }

        path = "/api/v1/findings/severity/bulk";
        body = { findingIds, severity };
        successMessage = `Se actualizó la severidad de ${findingIds.length} ${findingIds.length === 1 ? "hallazgo" : "hallazgos"}.`;
    } else if (bulkFindingAction === "asset") {
        const clearAsset = elements.bulkFindingClearAsset.checked;
        const assetId = clearAsset ? null : elements.bulkFindingAsset.value || null;
        if (!clearAsset && !assetId) {
            setMessage(elements.bulkFindingMessage, "Selecciona un activo o marca la opción para quitarlo.", true);
            elements.bulkFindingAsset.focus();
            return;
        }

        path = "/api/v1/findings/asset/bulk";
        body = { findingIds, assetId };
        successMessage = clearAsset
            ? `Se desvinculó el activo de ${findingIds.length} ${findingIds.length === 1 ? "hallazgo" : "hallazgos"}.`
            : `Se asoció el activo a ${findingIds.length} ${findingIds.length === 1 ? "hallazgo" : "hallazgos"}.`;
    } else {
        setMessage(elements.bulkFindingMessage, "Selecciona una acción válida.", true);
        return;
    }

    bulkFindingBusy = true;
    elements.bulkFindingCancel.disabled = true;
    updateBulkFindingSubmitButton();
    updateBulkFindingSelection();

    try {
        const response = await apiPatch(path, body);
        const updatedCount = Number(response?.updatedCount);
        if (!Number.isInteger(updatedCount) || updatedCount !== findingIds.length) {
            throw new Error("La API no confirmó la actualización de todos los hallazgos.");
        }

        elements.bulkFindingDialog.close();
        elements.bulkFindingForm.reset();
        bulkFindingAction = null;
        selectedFindingIds.clear();
        currentPage = 0;
        updateBulkFindingSelection();

        try {
            const summary = await apiGet("/api/v1/findings/summary");
            renderSummary(summary);
            await Promise.all([
                loadFindings(),
                loadOverdue(),
                loadDueSoon(),
                loadFindingTrends()
            ]);
            setPageMessage(successMessage);
        } catch (error) {
            setPageMessage(
                `${successMessage} No se pudo actualizar toda la vista. ${error.message || "Actualiza el panel para ver los datos recientes."}`,
                true
            );
        }
    } catch (error) {
        setMessage(
            elements.bulkFindingMessage,
            error.message || "No se pudo completar la actualización en lote.",
            true
        );
    } finally {
        bulkFindingBusy = false;
        elements.bulkFindingCancel.disabled = false;
        updateBulkFindingSubmitButton();
        updateBulkFindingSelection();
    }
}

function updateBulkFindingDeleteSubmitButton() {
    const hasSelection = selectedFindingIds.size > 0
        && selectedFindingIds.size <= BULK_FINDINGS_MAX_ITEMS;
    const isConfirmed = elements.bulkDeleteFindingConfirmation.value.trim() === "ELIMINAR";

    elements.bulkDeleteFindingSubmitButton.disabled = bulkFindingBusy
        || !hasRealmRole("ADMIN")
        || !hasSelection
        || !isConfirmed;
}

function openBulkFindingDeleteDialog() {
    if (!hasRealmRole("ADMIN")) {
        setPageMessage("Solo ADMIN puede eliminar hallazgos.", true);
        return;
    }

    if (selectedFindingIds.size === 0 || selectedFindingIds.size > BULK_FINDINGS_MAX_ITEMS) {
        setPageMessage("Selecciona entre 1 y 100 hallazgos para continuar.", true);
        return;
    }

    elements.bulkDeleteFindingForm.reset();
    setMessage(elements.bulkDeleteFindingMessage, "");
    elements.bulkDeleteFindingDescription.textContent =
        `Se eliminarán permanentemente ${formatNumber(selectedFindingIds.size)} hallazgos y sus comentarios. Los eventos de auditoría se conservarán. Esta operación no se puede deshacer.`;
    updateBulkFindingDeleteSubmitButton();
    elements.bulkDeleteFindingDialog.showModal();
    elements.bulkDeleteFindingConfirmation.focus();
}

async function submitBulkFindingDeletion(event) {
    event.preventDefault();

    if (!hasRealmRole("ADMIN")) {
        setMessage(elements.bulkDeleteFindingMessage, "Solo ADMIN puede eliminar hallazgos.", true);
        return;
    }

    const findingIds = Array.from(selectedFindingIds.keys());
    if (findingIds.length === 0 || findingIds.length > BULK_FINDINGS_MAX_ITEMS) {
        setMessage(elements.bulkDeleteFindingMessage, "Selecciona entre 1 y 100 hallazgos para continuar.", true);
        return;
    }

    if (elements.bulkDeleteFindingConfirmation.value.trim() !== "ELIMINAR") {
        setMessage(elements.bulkDeleteFindingMessage, "Escribe ELIMINAR para confirmar la operación.", true);
        elements.bulkDeleteFindingConfirmation.focus();
        return;
    }

    bulkFindingBusy = true;
    elements.bulkDeleteFindingCancel.disabled = true;
    updateBulkFindingDeleteSubmitButton();
    updateBulkFindingSelection();

    const successMessage = `Se eliminaron ${findingIds.length} ${findingIds.length === 1 ? "hallazgo" : "hallazgos"}.`;
    try {
        const response = await apiDelete("/api/v1/findings/bulk", { findingIds });
        const deletedCount = Number(response?.deletedCount);
        if (!Number.isInteger(deletedCount) || deletedCount !== findingIds.length) {
            throw new Error("La API no confirmó la eliminación de todos los hallazgos.");
        }

        elements.bulkDeleteFindingDialog.close();
        elements.bulkDeleteFindingForm.reset();
        selectedFindingIds.clear();
        currentPage = 0;
        updateBulkFindingSelection();

        try {
            const summary = await apiGet("/api/v1/findings/summary");
            renderSummary(summary);
            await loadFindings();
            await loadOverdue();
            await loadDueSoon();
            setPageMessage(successMessage);
        } catch (error) {
            setPageMessage(
                `${successMessage} No se pudo actualizar toda la vista. ${error.message || "Actualiza el panel para consultar los datos recientes."}`,
                true
            );
        }
    } catch (error) {
        setMessage(
            elements.bulkDeleteFindingMessage,
            error.message || "No se pudo completar la eliminación en lote.",
            true
        );
    } finally {
        bulkFindingBusy = false;
        elements.bulkDeleteFindingCancel.disabled = false;
        updateBulkFindingDeleteSubmitButton();
        updateBulkFindingSelection();
    }
}

function updateBulkAssetSelection() {
    const canManage = hasRealmRole("ADMIN");
    const selectedCount = selectedAssetIds.size;
    const visibleCheckboxes = Array.from(
        elements.assetsTableBody.querySelectorAll("[data-select-asset-id]")
    );
    const selectedAssets = Array.from(selectedAssetIds.values());

    elements.assetsSelectionHeader.hidden = !canManage;
    elements.bulkAssetActionsToolbar.hidden = !canManage || selectedCount === 0;
    elements.bulkAssetSelectionCount.textContent =
        `${formatNumber(selectedCount)} ${selectedCount === 1 ? "activo seleccionado" : "activos seleccionados"}`;
    elements.bulkAssetSelectionLimit.hidden = selectedCount < BULK_ASSETS_MAX_ITEMS;

    visibleCheckboxes.forEach((checkbox) => {
        const assetId = checkbox.dataset.selectAssetId;
        const isSelected = selectedAssetIds.has(assetId);
        checkbox.checked = isSelected;
        checkbox.disabled = !canManage
            || bulkAssetBusy
            || !assetId
            || (!isSelected && selectedCount >= BULK_ASSETS_MAX_ITEMS);
    });

    const selectedOnPage = visibleCheckboxes.filter((checkbox) => checkbox.checked).length;
    elements.selectAllAssets.checked = visibleCheckboxes.length > 0
        && selectedOnPage === visibleCheckboxes.length;
    elements.selectAllAssets.indeterminate = selectedOnPage > 0
        && selectedOnPage < visibleCheckboxes.length;
    elements.selectAllAssets.disabled = !canManage
        || bulkAssetBusy
        || visibleCheckboxes.length === 0;
    elements.bulkArchiveAssetsButton.disabled = bulkAssetBusy
        || !canManage
        || !selectedAssets.some((asset) => asset.status !== "ARCHIVED");
    elements.bulkActivateAssetsButton.disabled = bulkAssetBusy
        || !canManage
        || !selectedAssets.some((asset) => asset.status !== "ACTIVE");
    elements.clearBulkAssetSelectionButton.disabled = bulkAssetBusy;
}

function updateBulkAssetSubmitButton() {
    const selectedAssets = Array.from(selectedAssetIds.values());
    const hasChange = bulkAssetAction === "ARCHIVED"
        ? selectedAssets.some((asset) => asset.status !== "ARCHIVED")
        : bulkAssetAction === "ACTIVE"
            ? selectedAssets.some((asset) => asset.status !== "ACTIVE")
            : false;

    elements.bulkAssetSubmitButton.disabled = bulkAssetBusy
        || !hasRealmRole("ADMIN")
        || selectedAssets.length === 0
        || selectedAssets.length > BULK_ASSETS_MAX_ITEMS
        || !hasChange;
}

function openBulkAssetStatusDialog(targetStatus) {
    if (!hasRealmRole("ADMIN")) {
        setMessage(elements.assetsMessage, "Solo ADMIN puede cambiar el estado de los activos.", true);
        return;
    }

    if (selectedAssetIds.size === 0 || selectedAssetIds.size > BULK_ASSETS_MAX_ITEMS) {
        setMessage(elements.assetsMessage, "Selecciona entre 1 y 100 activos para continuar.", true);
        return;
    }

    if (targetStatus !== "ACTIVE" && targetStatus !== "ARCHIVED") {
        setMessage(elements.assetsMessage, "Selecciona un estado válido para los activos.", true);
        return;
    }

    bulkAssetAction = targetStatus;
    elements.bulkAssetForm.reset();
    setMessage(elements.bulkAssetMessage, "");
    const statusLabel = targetStatus === "ARCHIVED" ? "Archivado" : "Activo";
    const assetLabel = selectedAssetIds.size === 1 ? "activo" : "activos";
    elements.bulkAssetDialogHeading.textContent = targetStatus === "ARCHIVED"
        ? "Archivar activos seleccionados"
        : "Reactivar activos seleccionados";
    elements.bulkAssetDialogDescription.textContent =
        `Se cambiará el estado de ${selectedAssetIds.size} ${assetLabel} a ${statusLabel}. `
        + (targetStatus === "ARCHIVED"
            ? "Los activos archivados no se podrán asociar a hallazgos nuevos. Las asociaciones existentes se conservan. "
            : "Los activos volverán a estar disponibles para nuevas asociaciones. ")
        + "El lote se procesa de forma atómica y los cambios quedan registrados en auditoría.";

    updateBulkAssetSubmitButton();
    elements.bulkAssetDialog.showModal();
    elements.bulkAssetSubmitButton.focus();
}

function clearBulkAssetSelection() {
    selectedAssetIds.clear();
    updateBulkAssetSelection();
}

function formatBulkAssetStatusMessage(status, updatedCount, unchangedCount) {
    const changedMessage = updatedCount === 0
        ? "No hubo cambios."
        : status === "ARCHIVED"
            ? updatedCount === 1
                ? "Se archivó 1 activo."
                : `Se archivaron ${updatedCount} activos.`
            : updatedCount === 1
                ? "Se reactivó 1 activo."
                : `Se reactivaron ${updatedCount} activos.`;
    const unchangedState = status === "ARCHIVED"
        ? unchangedCount === 1 ? "ya estaba archivado." : "ya estaban archivados."
        : unchangedCount === 1 ? "ya estaba activo." : "ya estaban activos.";
    const unchangedMessage = unchangedCount > 0
        ? ` ${unchangedCount} ${unchangedCount === 1 ? "activo" : "activos"} ${unchangedState}`
        : "";

    return `${changedMessage}${unchangedMessage}`;
}

async function submitBulkAssetStatus(event) {
    event.preventDefault();

    if (!hasRealmRole("ADMIN")) {
        setMessage(elements.bulkAssetMessage, "Solo ADMIN puede cambiar el estado de los activos.", true);
        return;
    }

    const assetIds = Array.from(selectedAssetIds.keys());
    const targetStatus = bulkAssetAction;
    if (assetIds.length === 0 || assetIds.length > BULK_ASSETS_MAX_ITEMS) {
        setMessage(elements.bulkAssetMessage, "Selecciona entre 1 y 100 activos para continuar.", true);
        return;
    }
    if (targetStatus !== "ACTIVE" && targetStatus !== "ARCHIVED") {
        setMessage(elements.bulkAssetMessage, "Selecciona un estado válido para los activos.", true);
        return;
    }

    bulkAssetBusy = true;
    elements.bulkAssetCancel.disabled = true;
    updateBulkAssetSubmitButton();
    updateBulkAssetSelection();

    try {
        const response = await apiPatch("/api/v1/assets/status/bulk", {
            assetIds,
            status: targetStatus
        });
        const requestedCount = Number(response?.requestedCount);
        const updatedCount = Number(response?.updatedCount);
        const unchangedCount = Number(response?.unchangedCount);
        if (!Number.isInteger(requestedCount)
            || !Number.isInteger(updatedCount)
            || !Number.isInteger(unchangedCount)
            || requestedCount !== assetIds.length
            || updatedCount + unchangedCount !== assetIds.length) {
            throw new Error("La API no confirmó el resultado de todos los activos seleccionados.");
        }

        assetIds.forEach((assetId) => {
            const asset = assetsById.get(assetId);
            if (asset) {
                assetsById.set(assetId, { ...asset, status: targetStatus });
            }
        });
        invalidateAssetCatalog();
        selectedAssetIds.clear();
        bulkAssetAction = null;
        assetsCurrentPage = 0;
        elements.bulkAssetDialog.close();
        elements.bulkAssetForm.reset();
        updateBulkAssetSelection();

        const successMessage = formatBulkAssetStatusMessage(
            targetStatus,
            updatedCount,
            unchangedCount
        );
        await Promise.all([loadAssets(), loadAssetRiskRanking()]);
        const refreshFailed = elements.assetsMessage.classList.contains("error")
            || elements.riskRankingMessage.classList.contains("error");
        setMessage(
            elements.assetsMessage,
            refreshFailed
                ? `${successMessage} No se pudo refrescar toda la vista. Vuelve a cargar el inventario para ver los datos recientes.`
                : successMessage,
            refreshFailed
        );
    } catch (error) {
        setMessage(
            elements.bulkAssetMessage,
            error.message || "No se pudo actualizar el estado de los activos.",
            true
        );
    } finally {
        bulkAssetBusy = false;
        elements.bulkAssetCancel.disabled = false;
        updateBulkAssetSubmitButton();
        updateBulkAssetSelection();
    }
}

function openCsvImportDialog(type) {
    const config = csvImportConfig(type);

    if (!canImportCsv(config)) {
        setPageMessage("Tu usuario no tiene permisos para importar este recurso.", true);
        return;
    }

    csvImportRequestSequence += 1;
    csvImportType = type;
    csvImportValidatedFile = null;
    elements.csvImportForm.reset();
    elements.csvImportHeading.textContent = `Importar ${config.label} desde CSV`;
    elements.csvImportDescription.textContent = config.description;
    elements.csvImportSummary.hidden = true;
    elements.csvImportErrors.hidden = true;
    elements.csvImportErrorsList.replaceChildren();
    elements.csvImportCommitButton.hidden = true;
    elements.csvImportCommitButton.disabled = false;
    elements.csvImportValidateButton.hidden = false;
    elements.csvImportValidateButton.disabled = false;
    elements.csvImportFile.disabled = false;
    elements.csvImportTemplateButton.disabled = false;
    elements.csvImportCancelButton.disabled = false;
    setMessage(elements.csvImportMessage, "");
    csvImportBusy = false;
    elements.csvImportDialog.showModal();
    elements.csvImportFile.focus();
}

function resetCsvImportValidation() {
    csvImportRequestSequence += 1;
    csvImportValidatedFile = null;
    elements.csvImportSummary.hidden = true;
    elements.csvImportErrors.hidden = true;
    elements.csvImportErrorsList.replaceChildren();
    elements.csvImportCommitButton.hidden = true;
    setMessage(elements.csvImportMessage, "");
}

function setCsvImportBusy(isBusy) {
    csvImportBusy = isBusy;
    elements.csvImportFile.disabled = isBusy;
    elements.csvImportTemplateButton.disabled = isBusy;
    elements.csvImportValidateButton.disabled = isBusy;
    elements.csvImportCancelButton.disabled = isBusy;
    elements.csvImportCommitButton.disabled = isBusy;
}

function csvImportErrorFieldLabel(field) {
    const labels = {
        file: "archivo",
        header: "cabecera",
        columns: "columnas",
        title: "título",
        description: "descripción",
        severity: "severidad",
        assetId: "activo",
        dueAt: "fecha límite",
        name: "nombre",
        identifier: "identificador",
        type: "tipo",
        environment: "entorno",
        criticality: "criticidad"
    };

    return labels[field] || field || "archivo";
}

function renderCsvImportResponse(response) {
    const errors = Array.isArray(response?.errors) ? response.errors : [];
    elements.csvImportErrorsList.replaceChildren();
    elements.csvImportCommitButton.hidden = true;
    csvImportValidatedFile = null;

    if (errors.length > 0) {
        errors.forEach((error) => {
            const item = document.createElement("li");
            const rowNumber = Number(error?.rowNumber);
            const rowLabel = Number.isInteger(rowNumber) && rowNumber > 0
                ? `Fila ${rowNumber}`
                : "Archivo";
            const fieldLabel = csvImportErrorFieldLabel(error?.field);
            item.textContent = `${rowLabel} · ${fieldLabel}: ${error?.message || "Error de validación"}`;
            elements.csvImportErrorsList.append(item);
        });

        elements.csvImportSummary.hidden = true;
        elements.csvImportErrors.hidden = false;
        setMessage(
            elements.csvImportMessage,
            `Se han encontrado ${formatNumber(errors.length)} errores. Corrige el CSV y vuelve a validarlo.`,
            true
        );
        return false;
    }

    const validatedCount = Number(response?.validatedCount) || 0;
    const importedCount = Number(response?.importedCount) || 0;
    elements.csvImportSummary.textContent = response?.dryRun
        ? `Validación correcta. ${formatNumber(validatedCount)} filas listas para importar. Todavía no se ha guardado ningún registro.`
        : `Importación completada. Se han creado ${formatNumber(importedCount)} registros.`;
    elements.csvImportSummary.hidden = false;
    elements.csvImportErrors.hidden = true;
    setMessage(elements.csvImportMessage, "");

    return response?.dryRun === true && validatedCount > 0;
}

function createCsvImportFormData(file) {
    const formData = new FormData();
    formData.append("file", file, file.name);
    return formData;
}

async function submitCsvImport(file, dryRun) {
    const config = csvImportConfig();

    if (!canImportCsv(config)) {
        throw new Error("Tu usuario no tiene permisos para importar este recurso.");
    }

    const query = new URLSearchParams({ dryRun: String(dryRun) });
    const response = await apiRequest(
        `${config.apiPath}/import?${query}`,
        {
            method: "POST",
            body: createCsvImportFormData(file),
            acceptedErrorStatuses: [422]
        }
    );

    if (!response || !Array.isArray(response.errors)) {
        throw new Error("La API devolvió una respuesta de importación no válida.");
    }

    return response;
}

async function validateCsvImport(event) {
    event.preventDefault();

    const config = csvImportConfig();
    const file = elements.csvImportFile.files?.[0];

    if (!canImportCsv(config)) {
        setMessage(elements.csvImportMessage, "Tu usuario no tiene permisos para importar este recurso.", true);
        return;
    }

    if (!file) {
        setMessage(elements.csvImportMessage, "Selecciona un fichero CSV.", true);
        return;
    }

    if (file.size > CSV_IMPORT_MAX_FILE_SIZE_BYTES) {
        setMessage(elements.csvImportMessage, "El fichero supera el límite de 5 MiB.", true);
        return;
    }

    csvImportValidatedFile = null;
    elements.csvImportCommitButton.hidden = true;
    elements.csvImportSummary.hidden = true;
    elements.csvImportErrors.hidden = true;
    elements.csvImportErrorsList.replaceChildren();

    const requestSequence = ++csvImportRequestSequence;
    setCsvImportBusy(true);
    setMessage(elements.csvImportMessage, "Validando el archivo sin guardar cambios…");

    try {
        const response = await submitCsvImport(file, true);

        if (requestSequence !== csvImportRequestSequence || !elements.csvImportDialog.open) {
            return;
        }

        if (response.dryRun !== true) {
            throw new Error("La API no confirmó la validación previa.");
        }

        if (renderCsvImportResponse(response)) {
            csvImportValidatedFile = file;
            elements.csvImportCommitButton.hidden = false;
        } else if (response.errors.length === 0) {
            setMessage(elements.csvImportMessage, "El archivo no contiene filas para importar.", true);
        }
    } catch (error) {
        if (requestSequence === csvImportRequestSequence && elements.csvImportDialog.open) {
            setMessage(
                elements.csvImportMessage,
                error.message || "No se pudo validar el fichero CSV.",
                true
            );
        } else if (!accessToken) {
            setLoginMessage(error.message || "La sesión ha caducado. Inicia sesión de nuevo.", true);
        }
    } finally {
        if (requestSequence === csvImportRequestSequence) {
            setCsvImportBusy(false);
        }
    }
}

async function commitCsvImport() {
    const config = csvImportConfig();
    const file = elements.csvImportFile.files?.[0];

    if (!canImportCsv(config)) {
        setMessage(elements.csvImportMessage, "Tu usuario no tiene permisos para importar este recurso.", true);
        return;
    }

    if (!file || file !== csvImportValidatedFile) {
        setMessage(elements.csvImportMessage, "Vuelve a validar el fichero antes de importarlo.", true);
        elements.csvImportCommitButton.hidden = true;
        return;
    }

    const requestSequence = ++csvImportRequestSequence;
    setCsvImportBusy(true);
    setMessage(elements.csvImportMessage, "Importando filas validadas…");

    try {
        const response = await submitCsvImport(file, false);

        if (requestSequence !== csvImportRequestSequence || !elements.csvImportDialog.open) {
            return;
        }

        if (response.errors.length > 0) {
            renderCsvImportResponse(response);
            return;
        }

        if (response.dryRun !== false || Number(response.importedCount) < 1) {
            throw new Error("La API no confirmó la creación de registros.");
        }

        const importedCount = Number(response.importedCount) || 0;
        const importedType = config.type;
        elements.csvImportDialog.close();

        if (importedType === "findings") {
            currentPage = 0;
            await loadDashboard();
            const refreshFailed = elements.pageMessage.classList.contains("error");
            const refreshDetail = refreshFailed
                ? ` El panel no se ha podido actualizar. ${elements.pageMessage.textContent}`
                : "";
            setPageMessage(
                `Se han importado ${formatNumber(importedCount)} hallazgos.${refreshDetail}`,
                refreshFailed
            );
        } else {
            assetsCurrentPage = 0;
            riskRankingPage = 0;
            invalidateAssetCatalog();
            await Promise.all([loadAssets(), loadAssetRiskRanking()]);
            try {
                await ensureAssetCatalogLoaded();
            } catch {
                // El inventario sigue disponible aunque no se pueda actualizar el catálogo completo.
            }
            populateFindingTrendAssets();
            populateOverdueAssetFilter();
            populateDueSoonAssetFilter();
            setPageMessage(`Se han importado ${formatNumber(importedCount)} activos.`);
        }
    } catch (error) {
        if (requestSequence === csvImportRequestSequence && elements.csvImportDialog.open) {
            setMessage(
                elements.csvImportMessage,
                error.message || "No se pudo completar la importación.",
                true
            );
        } else if (!accessToken) {
            setLoginMessage(error.message || "La sesión ha caducado. Inicia sesión de nuevo.", true);
        }
    } finally {
        if (requestSequence === csvImportRequestSequence) {
            setCsvImportBusy(false);
        }
    }
}

async function downloadCsvImportTemplate() {
    const config = csvImportConfig();

    if (!canImportCsv(config)) {
        setMessage(elements.csvImportMessage, "Tu usuario no tiene permisos para descargar esta plantilla.", true);
        return;
    }

    if (!accessToken) {
        setMessage(elements.csvImportMessage, "La sesión ha terminado. Inicia sesión de nuevo.", true);
        return;
    }

    if (tokenExpiresAt > 0 && Date.now() >= tokenExpiresAt - 5000) {
        clearLocalSession();
        setLoginMessage("El token ha caducado. Inicia sesión de nuevo.", true);
        return;
    }

    const requestSequence = ++csvImportRequestSequence;
    elements.csvImportTemplateButton.disabled = true;
    setMessage(elements.csvImportMessage, "Preparando la plantilla…");

    try {
        const response = await fetch(config.templatePath, {
            method: "GET",
            cache: "no-store",
            headers: {
                Accept: "text/csv",
                Authorization: `Bearer ${accessToken}`
            }
        });

        if (response.status === 401) {
            clearLocalSession();
            throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
        }

        if (response.status === 403) {
            throw new Error("Tu usuario no tiene permisos para descargar esta plantilla.");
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

        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = objectUrl;
        link.download = config.templateName;
        link.hidden = true;
        document.body.append(link);
        link.click();
        link.remove();
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);

        if (requestSequence === csvImportRequestSequence && elements.csvImportDialog.open) {
            setMessage(elements.csvImportMessage, "Plantilla descargada.");
        }
    } catch (error) {
        if (elements.csvImportDialog.open) {
            setMessage(
                elements.csvImportMessage,
                error.message || "No se pudo descargar la plantilla CSV.",
                true
            );
        } else if (!accessToken) {
            setLoginMessage(error.message || "La sesión ha caducado. Inicia sesión de nuevo.", true);
        }
    } finally {
        elements.csvImportTemplateButton.disabled = false;
    }
}

function renderCreateFindingAssetOptions() {
    const noAssetOption = document.createElement("option");
    noAssetOption.value = "";
    noAssetOption.textContent = "Sin activo asociado";

    const activeAssets = [...assetsById.values()]
        .filter((asset) => asset.status === "ACTIVE")
        .sort((left, right) => left.name.localeCompare(right.name, "es"));

    if (activeAssets.length === 0) {
        noAssetOption.textContent = "No hay activos activos disponibles";
    }

    const options = [noAssetOption];
    activeAssets.forEach((asset) => {
        const option = document.createElement("option");
        option.value = asset.id;
        option.textContent = asset.identifier
            ? `${asset.name} · ${asset.identifier}`
            : asset.name;
        options.push(option);
    });

    elements.createFindingAsset.replaceChildren(...options);
}

async function loadAssetCatalog() {
    const requestVersion = assetCatalogVersion;
    const loadedAssets = new Map();
    let page = 0;
    let totalPages = 1;

    while (page < totalPages) {
        const response = await apiGet(`/api/v1/assets?page=${page}&size=100`);
        if (!Array.isArray(response.content)) {
            throw new Error("La API devolvió un formato de activos no válido.");
        }

        response.content.forEach((asset) => {
            if (asset?.id) {
                loadedAssets.set(asset.id, asset);
            }
        });

        totalPages = Number(response.totalPages) || 0;
        page += 1;
    }

    if (requestVersion !== assetCatalogVersion) {
        return;
    }

    assetsById = loadedAssets;
    assetCatalogLoaded = true;
}

function invalidateAssetCatalog() {
    assetCatalogVersion += 1;
    assetCatalogLoading = null;
    assetCatalogLoaded = false;
}

async function ensureAssetCatalogLoaded() {
    if (assetCatalogLoaded) {
        return;
    }

    if (!assetCatalogLoading) {
        assetCatalogLoading = loadAssetCatalog();
    }

    const loading = assetCatalogLoading;
    try {
        await loading;
    } finally {
        if (assetCatalogLoading === loading) {
            assetCatalogLoading = null;
        }
    }
}

async function openCreateFindingDialog() {
    elements.createFindingForm.reset();
    elements.createFindingMessage.textContent = "";
    elements.createFindingMessage.classList.remove("error");
    elements.createFindingSubmitButton.disabled = false;
    elements.createFindingAsset.disabled = true;
    elements.createFindingAsset.replaceChildren(new Option("Cargando activos…", ""));
    elements.createFindingDialog.showModal();
    elements.createFindingTitle.focus();

    try {
        await ensureAssetCatalogLoaded();
        renderCreateFindingAssetOptions();
    } catch (error) {
        renderCreateFindingAssetOptions();
        setMessage(
            elements.createFindingMessage,
            error.message || "No se pudieron cargar los activos; puedes continuar sin asociar uno.",
            true
        );
    } finally {
        elements.createFindingAsset.disabled = false;
    }
}

async function submitFindingCreation(event) {
    event.preventDefault();

    const title = elements.createFindingTitle.value.trim();
    const description = elements.createFindingDescription.value.trim();
    const assetId = elements.createFindingAsset.value || null;
    const severity = elements.createFindingSeverity.value;
    const dueAtValue = elements.createFindingDueAt.value;

    if (!title || !description) {
        setMessage(elements.createFindingMessage, "El título y la descripción son obligatorios.", true);
        return;
    }

    let dueAt = null;
    if (dueAtValue) {
        const dueDate = new Date(dueAtValue);
        if (Number.isNaN(dueDate.getTime())) {
            setMessage(elements.createFindingMessage, "La fecha límite no es válida.", true);
            return;
        }
        dueAt = dueDate.toISOString();
    }

    elements.createFindingSubmitButton.disabled = true;
    elements.createFindingCancel.disabled = true;
    setMessage(elements.createFindingMessage, "Creando hallazgo…");

    try {
        const finding = await apiPost("/api/v1/findings", {
            title,
            description,
            severity,
            assetId,
            dueAt
        });

        if (!finding?.id) {
            throw new Error("La API creó el hallazgo pero no devolvió su identificador.");
        }

        elements.createFindingDialog.close();
        elements.createFindingForm.reset();
        elements.filtersForm.reset();
        currentPage = 0;

        await loadDashboard();
        await openFindingDetail(finding.id);
        setMessage(elements.detailMessage, "Hallazgo creado correctamente.");
    } catch (error) {
        setMessage(
            elements.createFindingMessage,
            error.message || "No se pudo crear el hallazgo.",
            true
        );
    } finally {
        elements.createFindingSubmitButton.disabled = false;
        elements.createFindingCancel.disabled = false;
    }
}

function openEditFindingDialog() {
    if (!currentFinding) {
        return;
    }

    elements.editFindingForm.reset();
    elements.editFindingTitle.value = currentFinding.title || "";
    elements.editFindingDescription.value = currentFinding.description || "";
    elements.editFindingSeverity.value = currentFinding.severity || "MEDIUM";
    elements.editFindingDueAt.value = toLocalDateTimeInput(currentFinding.dueAt);
    elements.editFindingMessage.textContent = "";
    elements.editFindingMessage.classList.remove("error");
    elements.editFindingSubmitButton.disabled = false;
    elements.editFindingDialog.showModal();
    elements.editFindingTitle.focus();
}

async function submitFindingEdit(event) {
    event.preventDefault();

    const findingId = selectedFindingId;
    const title = elements.editFindingTitle.value.trim();
    const description = elements.editFindingDescription.value.trim();
    const severity = elements.editFindingSeverity.value;
    const dueAtValue = elements.editFindingDueAt.value;

    if (!findingId || !title || !description) {
        setMessage(elements.editFindingMessage, "El título y la descripción son obligatorios.", true);
        return;
    }

    let dueAt = null;
    if (dueAtValue) {
        const dueDate = new Date(dueAtValue);
        if (Number.isNaN(dueDate.getTime())) {
            setMessage(elements.editFindingMessage, "La fecha límite no es válida.", true);
            return;
        }
        dueAt = dueDate.toISOString();
    }

    elements.editFindingSubmitButton.disabled = true;
    elements.editFindingCancel.disabled = true;
    setMessage(elements.editFindingMessage, "Guardando cambios…");

    try {
        const updatedFinding = await apiPut(
            `/api/v1/findings/${encodeURIComponent(findingId)}`,
            { title, description, severity, dueAt }
        );

        if (!updatedFinding?.id) {
            throw new Error("La API actualizó el hallazgo pero no devolvió su identificador.");
        }

        findingListNeedsRefresh = true;
        elements.editFindingDialog.close();
        elements.editFindingForm.reset();
        await openFindingDetail(updatedFinding.id);
        setMessage(elements.detailMessage, "Hallazgo actualizado y registrado en la auditoría.");
    } catch (error) {
        setMessage(
            elements.editFindingMessage,
            error.message || "No se pudo actualizar el hallazgo.",
            true
        );
    } finally {
        elements.editFindingSubmitButton.disabled = false;
        elements.editFindingCancel.disabled = false;
    }
}

function apiPatch(path, body) {
    return apiRequest(path, { method: "PATCH", body });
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

function toLocalDateTimeInput(value) {
    if (!value) {
        return "";
    }

    const parsedDate = new Date(value);
    if (Number.isNaN(parsedDate.getTime())) {
        return "";
    }

    const localDate = new Date(
        parsedDate.getTime() - parsedDate.getTimezoneOffset() * 60_000
    );
    return localDate.toISOString().slice(0, 16);
}

function normalizedClass(value) {
    return String(value || "")
        .toLowerCase()
        .replace(/[^a-z0-9_-]/g, "");
}

function createBadge(value, labels, prefix) {
    const badge = document.createElement("span");
    const classSuffix = normalizedClass(value);
    const variantClass = prefix
        ? `badge-${prefix}-${classSuffix}`
        : `badge-${classSuffix}`;
    badge.className = `badge ${variantClass}`;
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

function parseFindingTrendDate(value) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value || "")) {
        return null;
    }

    const timestamp = Date.parse(`${value}T00:00:00.000Z`);
    if (!Number.isFinite(timestamp) || new Date(timestamp).toISOString().slice(0, 10) !== value) {
        return null;
    }

    return timestamp;
}

function setDefaultFindingTrendRange() {
    const now = new Date();
    const todayUtc = Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate());
    const fromUtc = todayUtc - 29 * FINDING_TREND_DAY_MILLISECONDS;
    elements.findingTrendFrom.value = new Date(fromUtc).toISOString().slice(0, 10);
    elements.findingTrendTo.value = new Date(todayUtc).toISOString().slice(0, 10);
}

function populateFindingTrendAssets() {
    const selectedAssetId = elements.findingTrendAsset.value;
    const options = [document.createElement("option")];
    options[0].value = "";
    options[0].textContent = "Todos los activos";

    [...assetsById.values()]
        .filter((asset) => asset?.id)
        .sort((left, right) => {
            const nameOrder = String(left.name || "").localeCompare(String(right.name || ""), "es");
            return nameOrder || String(left.identifier || "").localeCompare(String(right.identifier || ""), "es");
        })
        .forEach((asset) => {
            const option = document.createElement("option");
            option.value = String(asset.id);
            option.textContent = asset.identifier
                ? `${asset.name || "Activo"} · ${asset.identifier}`
                : asset.name || "Activo";
            options.push(option);
        });

    elements.findingTrendAsset.replaceChildren(...options);
    elements.findingTrendAsset.value = assetsById.has(selectedAssetId) ? selectedAssetId : "";
}

function populateOverdueAssetFilter() {
    const selectedAssetId = elements.overdueAssetFilter.value;
    const options = [new Option("Todos los activos", "")];

    [...assetsById.values()]
        .filter((asset) => asset?.id)
        .sort((left, right) => {
            const nameOrder = String(left.name || "").localeCompare(String(right.name || ""), "es");
            return nameOrder || String(left.identifier || "").localeCompare(String(right.identifier || ""), "es");
        })
        .forEach((asset) => {
            const label = asset.identifier
                ? `${asset.name || "Activo"} · ${asset.identifier}`
                : asset.name || "Activo";
            options.push(new Option(label, String(asset.id)));
        });

    elements.overdueAssetFilter.replaceChildren(...options);
    elements.overdueAssetFilter.value = assetsById.has(selectedAssetId) ? selectedAssetId : "";
}

function populateDueSoonAssetFilter() {
    const selectedAssetId = elements.dueSoonAssetFilter.value;
    const options = [new Option("Todos los activos", "")];

    [...assetsById.values()]
        .filter((asset) => asset?.id)
        .sort((left, right) => {
            const nameOrder = String(left.name || "").localeCompare(String(right.name || ""), "es");
            return nameOrder || String(left.identifier || "").localeCompare(String(right.identifier || ""), "es");
        })
        .forEach((asset) => {
            const label = asset.identifier
                ? `${asset.name || "Activo"} · ${asset.identifier}`
                : asset.name || "Activo";
            options.push(new Option(label, String(asset.id)));
        });

    elements.dueSoonAssetFilter.replaceChildren(...options);
    elements.dueSoonAssetFilter.value = assetsById.has(selectedAssetId) ? selectedAssetId : "";
}

function currentDueSoonFilterQuery() {
    const query = new URLSearchParams();
    const severity = elements.dueSoonSeverityFilter.value;
    const assetId = elements.dueSoonAssetFilter.value;

    if (severity) {
        query.set("severity", severity);
    }
    if (assetId) {
        query.set("assetId", assetId);
    }

    return query;
}

function currentOverdueFilterQuery() {
    const query = new URLSearchParams();
    const severity = elements.overdueSeverityFilter.value;
    const assetId = elements.overdueAssetFilter.value;

    if (severity) {
        query.set("severity", severity);
    }
    if (assetId) {
        query.set("assetId", assetId);
    }

    return query;
}

function currentFindingTrendFilters() {
    const fromValue = elements.findingTrendFrom.value;
    const toValue = elements.findingTrendTo.value;
    const from = parseFindingTrendDate(fromValue);
    const inclusiveTo = parseFindingTrendDate(toValue);

    if (from === null || inclusiveTo === null) {
        throw new Error("Selecciona fechas válidas para consultar la tendencia.");
    }
    if (from > inclusiveTo) {
        throw new Error("La fecha inicial debe ser anterior o igual a la fecha final.");
    }

    const exclusiveTo = inclusiveTo + FINDING_TREND_DAY_MILLISECONDS;
    const rangeDays = (exclusiveTo - from) / FINDING_TREND_DAY_MILLISECONDS;
    if (rangeDays > FINDING_TREND_MAX_DAYS) {
        throw new Error("El intervalo máximo de consulta es de 366 días.");
    }

    const interval = elements.findingTrendInterval.value;
    if (!Object.prototype.hasOwnProperty.call(findingTrendIntervalLabels, interval)) {
        throw new Error("Selecciona un intervalo de agrupación válido.");
    }

    const assetId = elements.findingTrendAsset.value;
    if (assetId && !assetsById.has(assetId)) {
        throw new Error("Selecciona un activo disponible en la organización.");
    }

    const query = new URLSearchParams({
        from: new Date(from).toISOString(),
        to: new Date(exclusiveTo).toISOString(),
        interval
    });
    if (assetId) {
        query.set("assetId", assetId);
    }

    return query;
}

function setFindingTrendControlsDisabled(disabled) {
    elements.findingTrendForm.querySelectorAll("input, select, button").forEach((control) => {
        control.disabled = disabled;
    });
}

function renderFindingTrendPlaceholder(message) {
    const placeholder = document.createElement("p");
    placeholder.className = "finding-trend-empty";
    placeholder.textContent = message;
    elements.findingTrendChart.replaceChildren(placeholder);
    elements.findingTrendLegend.replaceChildren();

    const row = document.createElement("tr");
    const cell = document.createElement("td");
    cell.colSpan = 7;
    cell.className = "table-empty";
    cell.textContent = message;
    row.append(cell);
    elements.findingTrendDataBody.replaceChildren(row);
}

function formatFindingTrendBucket(value) {
    const parsedDate = new Date(value);
    return Number.isNaN(parsedDate.getTime())
        ? "—"
        : findingTrendDateFormatter.format(parsedDate);
}

function createFindingTrendSvgElement(name, attributes = {}) {
    const element = document.createElementNS("http://www.w3.org/2000/svg", name);
    Object.entries(attributes).forEach(([attribute, value]) => {
        element.setAttribute(attribute, String(value));
    });
    return element;
}

function renderFindingTrendLegend() {
    elements.findingTrendLegend.replaceChildren();
    findingTrendSeverityOrder.forEach((severity) => {
        const item = document.createElement("span");
        item.className = "trend-legend-item";
        const swatch = document.createElement("span");
        swatch.className = "trend-legend-swatch";
        swatch.style.setProperty("--trend-color", findingTrendColors[severity]);
        const label = document.createElement("span");
        label.textContent = severityLabels[severity];
        item.append(swatch, label);
        elements.findingTrendLegend.append(item);
    });
}

function renderFindingTrendChart(points) {
    if (points.length === 0) {
        renderFindingTrendPlaceholder("La API no devolvió periodos para el rango seleccionado.");
        return;
    }

    const width = 960;
    const height = 330;
    const margin = { top: 20, right: 24, bottom: 42, left: 58 };
    const plotWidth = width - margin.left - margin.right;
    const plotHeight = height - margin.top - margin.bottom;
    const maximum = Math.max(
        1,
        ...points.map((point) => Math.max(
            Number(point.total) || 0,
            ...findingTrendSeverityOrder.map((severity) => Number(point.bySeverity?.[severity]) || 0)
        ))
    );
    const xFor = (index) => points.length === 1
        ? margin.left + plotWidth / 2
        : margin.left + (index / (points.length - 1)) * plotWidth;
    const yFor = (value) => margin.top + plotHeight - (value / maximum) * plotHeight;
    const svg = createFindingTrendSvgElement("svg", {
        class: "finding-trend-svg",
        viewBox: `0 0 ${width} ${height}`,
        role: "img",
        "aria-labelledby": "finding-trend-svg-title finding-trend-svg-description"
    });
    const title = createFindingTrendSvgElement("title", { id: "finding-trend-svg-title" });
    title.textContent = "Hallazgos creados por periodo y severidad";
    const description = createFindingTrendSvgElement("desc", {
        id: "finding-trend-svg-description"
    });
    description.textContent =
        `${formatNumber(points.length)} periodos agrupados en UTC. Los datos detallados aparecen en la tabla inferior.`;
    svg.append(title, description);

    for (let tick = 0; tick <= 4; tick += 1) {
        const value = Math.round(maximum * (4 - tick) / 4);
        const y = margin.top + tick * plotHeight / 4;
        const line = createFindingTrendSvgElement("line", {
            class: "trend-grid-line",
            x1: margin.left,
            x2: width - margin.right,
            y1: y,
            y2: y
        });
        const label = createFindingTrendSvgElement("text", {
            class: "trend-axis-label",
            x: margin.left - 10,
            y: y + 4,
            "text-anchor": "end"
        });
        label.textContent = formatNumber(value);
        svg.append(line, label);
    }

    const tickCount = Math.min(6, points.length);
    const tickIndexes = new Set(Array.from(
        { length: tickCount },
        (_, index) => Math.round(index * (points.length - 1) / Math.max(1, tickCount - 1))
    ));
    tickIndexes.forEach((index) => {
        const x = xFor(index);
        const label = createFindingTrendSvgElement("text", {
            class: "trend-axis-label",
            x,
            y: height - 12,
            "text-anchor": "middle"
        });
        label.textContent = formatFindingTrendBucket(points[index].bucketStart);
        svg.append(label);
    });

    findingTrendSeverityOrder.forEach((severity) => {
        const pathData = points.map((point, index) => {
            const value = Number(point.bySeverity?.[severity]) || 0;
            return `${index === 0 ? "M" : "L"} ${xFor(index).toFixed(2)} ${yFor(value).toFixed(2)}`;
        }).join(" ");
        const path = createFindingTrendSvgElement("path", {
            class: "trend-series-line",
            d: pathData,
            stroke: findingTrendColors[severity]
        });
        svg.append(path);

        tickIndexes.forEach((index) => {
            const value = Number(points[index].bySeverity?.[severity]) || 0;
            const circle = createFindingTrendSvgElement("circle", {
                cx: xFor(index),
                cy: yFor(value),
                r: 3.2,
                fill: findingTrendColors[severity],
                stroke: "#101927",
                "stroke-width": 1.5
            });
            const pointTitle = createFindingTrendSvgElement("title");
            pointTitle.textContent = `${formatFindingTrendBucket(points[index].bucketStart)} · ${severityLabels[severity]}: ${formatNumber(value)}`;
            circle.append(pointTitle);
            svg.append(circle);
        });
    });

    elements.findingTrendChart.replaceChildren(svg);
}

function renderFindingTrendTable(points) {
    elements.findingTrendDataBody.replaceChildren();
    points.forEach((point) => {
        const row = document.createElement("tr");
        const cells = [
            formatFindingTrendBucket(point.bucketStart),
            formatNumber(point.total),
            ...findingTrendSeverityOrder.map((severity) => formatNumber(point.bySeverity?.[severity]))
        ];
        row.append(...cells.map((value) => createTextCell(value)));
        elements.findingTrendDataBody.append(row);
    });
}

function renderFindingTrend(trend) {
    const points = Array.isArray(trend.points)
        ? trend.points.filter((point) => point && point.bucketStart)
        : [];
    const interval = findingTrendIntervalLabels[trend.interval]
        ? trend.interval
        : elements.findingTrendInterval.value;
    const selectedAsset = assetsById.get(elements.findingTrendAsset.value);
    const captionParts = [
        `Agrupado por ${findingTrendIntervalLabels[interval]} en UTC.`,
        `${formatNumber(points.length)} periodos.`,
        selectedAsset ? `Activo: ${selectedAsset.name || selectedAsset.identifier}.` : ""
    ].filter(Boolean);

    elements.findingTrendCaption.textContent = captionParts.join(" ");
    renderFindingTrendLegend();
    if (points.length === 0) {
        renderFindingTrendPlaceholder("La API no devolvió periodos para el rango seleccionado.");
    } else {
        renderFindingTrendChart(points);
        renderFindingTrendTable(points);
    }
    setMessage(elements.findingTrendMessage, "");
}

function resetFindingTrendPanel() {
    elements.findingTrendForm.reset();
    elements.findingTrendInterval.value = "DAY";
    setDefaultFindingTrendRange();
    populateFindingTrendAssets();
    setFindingTrendControlsDisabled(false);
    elements.findingTrendCaption.textContent = "Las fechas seleccionadas se interpretan en UTC.";
    renderFindingTrendPlaceholder("Inicia sesión para consultar la tendencia.");
    setMessage(elements.findingTrendMessage, "");
}

function renderOrganization(organization) {
    const name = organization.name || "Organización";
    elements.organizationName.textContent = name;
    elements.organizationHeading.textContent = name;
    elements.organizationSlug.textContent = organization.slug || "—";
    elements.organizationStatus.textContent = organization.status || "—";
}

function renderOrganizationDirectoryPlaceholder(message) {
    const row = document.createElement("tr");
    const cell = document.createElement("td");
    cell.colSpan = 4;
    cell.className = "table-empty";
    cell.textContent = message;
    row.append(cell);
    elements.organizationDirectoryTableBody.replaceChildren(row);
}

function currentOrganizationDirectoryQuery() {
    const query = new URLSearchParams({
        page: String(organizationDirectoryPage),
        size: String(ORGANIZATION_DIRECTORY_PAGE_SIZE)
    });
    const search = elements.organizationDirectorySearch.value.trim();

    if (search.length > 100) {
        throw new Error("La búsqueda no puede superar los 100 caracteres.");
    }
    if (search) {
        query.set("q", search);
    }

    return query;
}

function suggestedOrganizationSlug(name) {
    return String(name || "")
        .normalize("NFD")
        .replace(/[\u0300-\u036f]/g, "")
        .toLowerCase()
        .replace(/[^a-z0-9]+/g, "-")
        .replace(/^-+|-+$/g, "")
        .slice(0, 100)
        .replace(/-+$/g, "");
}

function openOrganizationCreateDialog() {
    if (!hasRealmRole("ADMIN")) {
        setMessage(elements.organizationDirectoryMessage, "Solo ADMIN puede crear organizaciones.", true);
        return;
    }
    if (organizationCreateBusy) {
        return;
    }

    elements.organizationCreateForm.reset();
    organizationCreateSlugManuallyEdited = false;
    setMessage(elements.organizationCreateMessage, "");
    elements.organizationCreateDialog.showModal();
    elements.organizationCreateName.focus();
}

async function submitOrganizationCreation(event) {
    event.preventDefault();
    if (!hasRealmRole("ADMIN")) {
        setMessage(elements.organizationCreateMessage, "Solo ADMIN puede crear organizaciones.", true);
        return;
    }
    if (organizationCreateBusy) {
        return;
    }

    const name = elements.organizationCreateName.value.trim();
    const slug = elements.organizationCreateSlug.value.trim();
    if (!name || name.length > 150) {
        setMessage(elements.organizationCreateMessage, "El nombre es obligatorio y admite hasta 150 caracteres.", true);
        return;
    }
    if (!slug || slug.length > 100 || !/^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(slug)) {
        setMessage(
            elements.organizationCreateMessage,
            "El slug admite hasta 100 caracteres y solo letras minúsculas, números y guiones simples entre segmentos.",
            true
        );
        return;
    }

    organizationCreateBusy = true;
    elements.organizationCreateButton.disabled = true;
    elements.organizationCreateSubmitButton.disabled = true;
    elements.organizationCreateCancelButton.disabled = true;
    setMessage(elements.organizationCreateMessage, "Creando organización…");

    try {
        await apiRequest("/api/v1/organizations", {
            method: "POST",
            body: { name, slug }
        });
        elements.organizationCreateDialog.close();
        elements.organizationCreateForm.reset();
        organizationCreateSlugManuallyEdited = false;
        elements.organizationDirectorySearch.value = slug;
        organizationDirectoryPage = 0;
        await loadOrganizationDirectory();

        if (elements.organizationDirectoryMessage.classList.contains("error")) {
            setMessage(
                elements.organizationDirectoryMessage,
                `Organización creada, pero no se pudo actualizar el directorio. ${elements.organizationDirectoryMessage.textContent}`,
                true
            );
        } else {
            setMessage(elements.organizationDirectoryMessage, "Organización creada.");
        }
    } catch (error) {
        setMessage(
            elements.organizationCreateMessage,
            error.message || "No se pudo crear la organización.",
            true
        );
    } finally {
        organizationCreateBusy = false;
        elements.organizationCreateButton.disabled = false;
        elements.organizationCreateSubmitButton.disabled = false;
        elements.organizationCreateCancelButton.disabled = false;
    }
}

function openOrganizationDeleteDialog(organization) {
    if (!hasRealmRole("ADMIN")) {
        setMessage(elements.organizationDirectoryMessage, "Solo ADMIN puede eliminar organizaciones.", true);
        return;
    }
    if (!organization?.id || !organization?.slug || organizationDeleteBusy) {
        setMessage(elements.organizationDirectoryMessage, "No se pudo preparar la confirmación de borrado.", true);
        return;
    }

    deletingOrganization = {
        id: String(organization.id),
        name: organization.name || organization.slug,
        slug: String(organization.slug)
    };
    elements.organizationDeleteForm.reset();
    setMessage(elements.organizationDeleteMessage, "");
    elements.organizationDeleteOrganization.textContent =
        `Organización «${deletingOrganization.name}» · slug ${deletingOrganization.slug}`;
    elements.organizationDeleteDialog.showModal();
    elements.organizationDeleteConfirmation.focus();
}

async function submitOrganizationDelete(event) {
    event.preventDefault();
    if (!hasRealmRole("ADMIN") || !deletingOrganization?.id) {
        setMessage(elements.organizationDeleteMessage, "Solo ADMIN puede eliminar organizaciones.", true);
        return;
    }
    if (organizationDeleteBusy) {
        return;
    }

    const confirmation = elements.organizationDeleteConfirmation.value.trim();
    if (confirmation !== deletingOrganization.slug) {
        setMessage(
            elements.organizationDeleteMessage,
            "El slug escrito no coincide. Comprueba el valor y vuelve a intentarlo.",
            true
        );
        return;
    }

    const organizationId = deletingOrganization.id;
    const organizationName = deletingOrganization.name;
    organizationDeleteBusy = true;
    elements.organizationDeleteSubmitButton.disabled = true;
    elements.organizationDeleteCancelButton.disabled = true;
    setMessage(elements.organizationDeleteMessage, "Comprobando datos asociados y eliminando organización…");

    try {
        await apiDelete(`/api/v1/organizations/${encodeURIComponent(organizationId)}`);
        elements.organizationDeleteDialog.close();
        elements.organizationDeleteForm.reset();
        deletingOrganization = null;
        organizationDirectoryPage = 0;
        await loadOrganizationDirectory();

        if (elements.organizationDirectoryMessage.classList.contains("error")) {
            setMessage(
                elements.organizationDirectoryMessage,
                `Organización eliminada, pero no se pudo actualizar el directorio. ${elements.organizationDirectoryMessage.textContent}`,
                true
            );
        } else {
            setMessage(elements.organizationDirectoryMessage, `Organización «${organizationName}» eliminada.`);
        }
    } catch (error) {
        setMessage(
            elements.organizationDeleteMessage,
            error.message || "No se pudo eliminar la organización.",
            true
        );
    } finally {
        organizationDeleteBusy = false;
        elements.organizationDeleteSubmitButton.disabled = false;
        elements.organizationDeleteCancelButton.disabled = false;
    }
}

function createOrganizationActionButton(label, className, action) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = className;
    button.textContent = label;
    button.addEventListener("click", action);
    return button;
}

function renderOrganizationDirectory(pageResponse) {
    const organizations = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    organizationDirectoryPage = Number(pageResponse.page) || 0;
    organizationDirectoryTotalPages = Number(pageResponse.totalPages) || 0;
    elements.organizationDirectoryTableBody.replaceChildren();

    if (organizations.length === 0) {
        renderOrganizationDirectoryPlaceholder("No hay organizaciones que coincidan con la búsqueda.");
    } else {
        organizations.forEach((organization) => {
            const organizationId = String(organization.id || "");
            const row = document.createElement("tr");
            const organizationCell = document.createElement("td");
            const name = document.createElement("strong");
            name.className = "organization-admin-name";
            name.textContent = organization.name || "Organización sin nombre";
            const slug = document.createElement("span");
            slug.className = "organization-admin-slug";
            slug.textContent = organization.slug || "—";
            organizationCell.append(name, slug);
            organizationCell.title = organizationId;

            const createdAtCell = createTextCell(formatDate(organization.createdAt));
            const statusCell = document.createElement("td");
            const status = document.createElement("span");
            status.className = "organization-admin-status";
            const isActive = organization.status === "ACTIVE";
            status.classList.add(isActive ? "organization-admin-status-active" : "organization-admin-status-suspended");
            status.textContent = isActive ? "Activa" : organization.status === "SUSPENDED" ? "Suspendida" : organization.status || "Desconocido";
            statusCell.append(status);

            const actionsCell = document.createElement("td");
            actionsCell.className = "organization-admin-actions";
            const deleteButton = createOrganizationActionButton(
                "Eliminar",
                "button button-quiet organization-admin-action organization-admin-delete",
                () => openOrganizationDeleteDialog(organization)
            );
            deleteButton.setAttribute(
                "aria-label",
                `Eliminar organización ${organization.name || organization.slug || "sin nombre"}`
            );
            actionsCell.append(
                createOrganizationActionButton(
                    "Editar nombre",
                    "button button-quiet organization-admin-action",
                    () => openOrganizationNameDialog(organization)
                ),
                createOrganizationActionButton(
                    isActive ? "Suspender" : "Reactivar",
                    isActive
                        ? "button button-quiet organization-admin-action organization-admin-suspend"
                        : "button button-quiet organization-admin-action organization-admin-reactivate",
                    () => openOrganizationStatusDialog(organization)
                ),
                createOrganizationActionButton(
                    "Ver auditoría",
                    "button button-quiet organization-admin-action",
                    () => openOrganizationStatusAudit(organization)
                ),
                deleteButton
            );

            row.append(organizationCell, createdAtCell, statusCell, actionsCell);
            elements.organizationDirectoryTableBody.append(row);
        });
    }

    const visibleTotalPages = Math.max(1, organizationDirectoryTotalPages);
    elements.organizationDirectoryPaginationLabel.textContent =
        `Página ${organizationDirectoryPage + 1} de ${visibleTotalPages} · `
        + `${formatNumber(pageResponse.totalElements)} organizaciones`;
    elements.organizationDirectoryPreviousPage.disabled = organizationDirectoryPage <= 0;
    elements.organizationDirectoryNextPage.disabled = organizationDirectoryTotalPages === 0
        || organizationDirectoryPage + 1 >= organizationDirectoryTotalPages;
    setMessage(elements.organizationDirectoryMessage, "");
}

async function loadOrganizationDirectory() {
    if (!hasRealmRole("ADMIN")) {
        elements.organizationAdminPanel.hidden = true;
        setMessage(elements.organizationDirectoryMessage, "Solo ADMIN puede consultar el directorio global.", true);
        return;
    }

    const requestSequence = ++organizationDirectoryRequestSequence;
    let query;
    try {
        query = currentOrganizationDirectoryQuery();
    } catch (error) {
        elements.organizationDirectoryRefreshButton.disabled = false;
        elements.organizationDirectoryPreviousPage.disabled = organizationDirectoryPage <= 0;
        elements.organizationDirectoryNextPage.disabled = organizationDirectoryTotalPages === 0
            || organizationDirectoryPage + 1 >= organizationDirectoryTotalPages;
        setMessage(elements.organizationDirectoryMessage, error.message, true);
        return;
    }

    renderOrganizationDirectoryPlaceholder("Cargando organizaciones…");
    elements.organizationDirectoryRefreshButton.disabled = true;
    elements.organizationDirectoryPreviousPage.disabled = true;
    elements.organizationDirectoryNextPage.disabled = true;
    setMessage(elements.organizationDirectoryMessage, "");

    try {
        const pageResponse = await apiGet("/api/v1/organizations?" + query);
        if (requestSequence !== organizationDirectoryRequestSequence) {
            return;
        }
        renderOrganizationDirectory(pageResponse);
    } catch (error) {
        if (requestSequence === organizationDirectoryRequestSequence) {
            renderOrganizationDirectoryPlaceholder("No se pudo cargar el directorio de organizaciones.");
            organizationDirectoryPage = 0;
            organizationDirectoryTotalPages = 0;
            elements.organizationDirectoryPaginationLabel.textContent = "Página 1 de 1";
            setMessage(
                elements.organizationDirectoryMessage,
                error.message || "No se pudo cargar el directorio de organizaciones.",
                true
            );
        }
    } finally {
        if (requestSequence === organizationDirectoryRequestSequence) {
            elements.organizationDirectoryRefreshButton.disabled = false;
            elements.organizationDirectoryPreviousPage.disabled = organizationDirectoryPage <= 0;
            elements.organizationDirectoryNextPage.disabled = organizationDirectoryTotalPages === 0
                || organizationDirectoryPage + 1 >= organizationDirectoryTotalPages;
        }
    }
}

function openOrganizationNameDialog(organization) {
    if (!hasRealmRole("ADMIN") || !organization?.id) {
        setMessage(elements.organizationDirectoryMessage, "Solo ADMIN puede editar organizaciones.", true);
        return;
    }

    editingOrganization = organization;
    elements.organizationNameForm.reset();
    elements.organizationNameInput.value = organization.name || "";
    setMessage(elements.organizationNameMessage, "");
    elements.organizationNameDialog.showModal();
    elements.organizationNameInput.focus();
    elements.organizationNameInput.select();
}

async function submitOrganizationName(event) {
    event.preventDefault();
    if (!hasRealmRole("ADMIN") || !editingOrganization?.id) {
        setMessage(elements.organizationNameMessage, "Solo ADMIN puede editar organizaciones.", true);
        return;
    }

    const name = elements.organizationNameInput.value.trim();
    if (!name || name.length > 150) {
        setMessage(elements.organizationNameMessage, "El nombre es obligatorio y admite hasta 150 caracteres.", true);
        return;
    }

    const organizationId = String(editingOrganization.id);
    elements.organizationNameSubmitButton.disabled = true;
    elements.organizationNameCancelButton.disabled = true;
    setMessage(elements.organizationNameMessage, "Guardando nombre…");

    try {
        await apiRequest(`/api/v1/organizations/${encodeURIComponent(organizationId)}`, {
            method: "PATCH",
            body: { name }
        });
        elements.organizationNameDialog.close();
        editingOrganization = null;
        await loadOrganizationDirectory();
        setMessage(elements.organizationDirectoryMessage, "Nombre de organización actualizado.");
        if (organizationStatusAuditOrganizationId === organizationId) {
            organizationStatusAuditOrganizationName = name;
            elements.organizationStatusAuditOrganization.textContent = name;
        }
    } catch (error) {
        setMessage(
            elements.organizationNameMessage,
            error.message || "No se pudo actualizar el nombre de la organización.",
            true
        );
    } finally {
        elements.organizationNameSubmitButton.disabled = false;
        elements.organizationNameCancelButton.disabled = false;
    }
}

function openOrganizationStatusDialog(organization) {
    if (!hasRealmRole("ADMIN") || !organization?.id) {
        setMessage(elements.organizationDirectoryMessage, "Solo ADMIN puede cambiar el estado de organizaciones.", true);
        return;
    }

    const targetStatus = organization.status === "ACTIVE" ? "SUSPENDED" : "ACTIVE";
    changingOrganizationStatus = { id: String(organization.id), targetStatus };
    elements.organizationStatusForm.reset();
    setMessage(elements.organizationStatusMessage, "");
    const targetLabel = targetStatus === "SUSPENDED" ? "suspender" : "reactivar";
    elements.organizationStatusDialogHeading.textContent = targetStatus === "SUSPENDED"
        ? "Suspender organización"
        : "Reactivar organización";
    elements.organizationStatusDialogDescription.textContent =
        `Vas a ${targetLabel} «${organization.name || organization.slug || "esta organización"}». `
        + "Sus datos se conservarán y el cambio quedará registrado en la auditoría.";
    elements.organizationStatusDialog.showModal();
    elements.organizationStatusReason.focus();
}

async function submitOrganizationStatusChange(event) {
    event.preventDefault();
    if (!hasRealmRole("ADMIN") || !changingOrganizationStatus?.id) {
        setMessage(elements.organizationStatusMessage, "Solo ADMIN puede cambiar el estado de organizaciones.", true);
        return;
    }

    const reason = elements.organizationStatusReason.value.trim();
    const reasonLength = Array.from(reason).length;
    if (reasonLength < 10 || reasonLength > 500) {
        setMessage(elements.organizationStatusMessage, "El motivo debe tener entre 10 y 500 caracteres.", true);
        return;
    }

    const { id: organizationId, targetStatus } = changingOrganizationStatus;
    elements.organizationStatusSubmitButton.disabled = true;
    elements.organizationStatusCancelButton.disabled = true;
    setMessage(elements.organizationStatusMessage, "Guardando cambio de estado…");

    try {
        await apiRequest(
            `/api/v1/organizations/${encodeURIComponent(organizationId)}/status`,
            { method: "PATCH", body: { status: targetStatus, reason } }
        );
        elements.organizationStatusDialog.close();
        changingOrganizationStatus = null;
        await loadOrganizationDirectory();
        setMessage(
            elements.organizationDirectoryMessage,
            targetStatus === "SUSPENDED" ? "Organización suspendida." : "Organización reactivada."
        );
        if (organizationStatusAuditOrganizationId === organizationId
            && elements.organizationStatusAuditDialog.open) {
            loadOrganizationStatusAudit();
        }
    } catch (error) {
        setMessage(
            elements.organizationStatusMessage,
            error.message || "No se pudo cambiar el estado de la organización.",
            true
        );
    } finally {
        elements.organizationStatusSubmitButton.disabled = false;
        elements.organizationStatusCancelButton.disabled = false;
    }
}

function openOrganizationStatusAudit(organization) {
    if (!hasRealmRole("ADMIN") || !organization?.id) {
        setMessage(elements.organizationDirectoryMessage, "Solo ADMIN puede consultar esta auditoría.", true);
        return;
    }

    organizationStatusAuditOrganizationId = String(organization.id);
    organizationStatusAuditOrganizationName = organization.name || organization.slug || organizationStatusAuditOrganizationId;
    organizationStatusAuditCurrentPage = 0;
    organizationStatusAuditTotalPages = 0;
    elements.organizationStatusAuditFiltersForm.reset();
    elements.organizationStatusAuditHeading.textContent = "Auditoría de estado";
    elements.organizationStatusAuditOrganization.textContent = organizationStatusAuditOrganizationName;
    elements.organizationStatusAuditPaginationLabel.textContent = "Página 1 de 1";
    elements.organizationStatusAuditPreviousPage.disabled = true;
    elements.organizationStatusAuditNextPage.disabled = true;
    renderOrganizationStatusAuditPlaceholder("Cargando auditoría…");
    setMessage(elements.organizationStatusAuditMessage, "");
    elements.organizationStatusAuditDialog.showModal();
    loadOrganizationStatusAudit();
}

function currentOrganizationStatusAuditFilters(includePage = true) {
    if (!organizationStatusAuditOrganizationId) {
        throw new Error("Selecciona una organización para consultar la auditoría.");
    }

    const query = new URLSearchParams();
    if (includePage) {
        query.set("page", String(organizationStatusAuditCurrentPage));
        query.set("size", String(ORGANIZATION_STATUS_AUDIT_PAGE_SIZE));
    }

    const action = elements.organizationStatusAuditActionFilter.value;
    const actor = elements.organizationStatusAuditActorFilter.value.trim();
    const requestId = elements.organizationStatusAuditRequestIdFilter.value.trim();
    const occurredFromValue = elements.organizationStatusAuditOccurredFrom.value;
    const occurredToValue = elements.organizationStatusAuditOccurredTo.value;
    const occurredFrom = occurredFromValue ? new Date(occurredFromValue) : null;
    const occurredTo = occurredToValue ? new Date(occurredToValue) : null;

    if (action) {
        if (action !== "SUSPENDED" && action !== "REACTIVATED") {
            throw new Error("Selecciona una acción de auditoría válida.");
        }
        query.set("action", action);
    }
    if (actor) {
        if (actor.length > 255) {
            throw new Error("El actor no puede superar los 255 caracteres.");
        }
        query.set("actor", actor);
    }
    if (requestId) {
        if (!/^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$/.test(requestId)) {
            throw new Error("El identificador de petición debe tener entre 1 y 64 caracteres válidos.");
        }
        query.set("requestId", requestId);
    }
    if (occurredFrom && Number.isNaN(occurredFrom.getTime())) {
        throw new Error("La fecha inicial no es válida.");
    }
    if (occurredTo && Number.isNaN(occurredTo.getTime())) {
        throw new Error("La fecha final no es válida.");
    }
    if (occurredFrom && occurredTo && occurredFrom > occurredTo) {
        throw new Error("La fecha inicial debe ser anterior o igual a la fecha final.");
    }
    if (occurredFrom) {
        query.set("occurredFrom", occurredFrom.toISOString());
    }
    if (occurredTo) {
        query.set("occurredTo", occurredTo.toISOString());
    }

    return query;
}

function renderOrganizationStatusAuditPlaceholder(message) {
    const row = document.createElement("tr");
    const cell = document.createElement("td");
    cell.colSpan = 5;
    cell.className = "table-empty";
    cell.textContent = message;
    row.append(cell);
    elements.organizationStatusAuditTableBody.replaceChildren(row);
}

function renderOrganizationStatusAuditPage(pageResponse) {
    const entries = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    organizationStatusAuditCurrentPage = Number(pageResponse.page) || 0;
    organizationStatusAuditTotalPages = Number(pageResponse.totalPages) || 0;
    elements.organizationStatusAuditTableBody.replaceChildren();

    if (entries.length === 0) {
        renderOrganizationStatusAuditPlaceholder("No hay eventos que coincidan con los filtros.");
    } else {
        entries.forEach((entry) => {
            const actionLabel = entry.action === "SUSPENDED"
                ? "Organización suspendida"
                : entry.action === "REACTIVATED"
                    ? "Organización reactivada"
                    : entry.action || "Evento";
            const occurredAtCell = createTextCell(formatDate(entry.occurredAt));
            const actionCell = createTextCell(actionLabel);
            const actorCell = createTextCell(entry.actor || "Sistema");
            const requestIdCell = createTextCell(entry.requestId || "—", "organization-status-audit-request-id");
            if (entry.requestId) {
                requestIdCell.title = entry.requestId;
            }
            const reasonCell = createTextCell(entry.reason || "—", "organization-status-audit-reason");
            const row = document.createElement("tr");
            row.append(occurredAtCell, actionCell, actorCell, requestIdCell, reasonCell);
            elements.organizationStatusAuditTableBody.append(row);
        });
    }

    elements.organizationStatusAuditPaginationLabel.textContent =
        `Página ${organizationStatusAuditCurrentPage + 1} de `
        + `${Math.max(1, organizationStatusAuditTotalPages)} · `
        + `${formatNumber(pageResponse.totalElements)} eventos`;
    elements.organizationStatusAuditPreviousPage.disabled = organizationStatusAuditCurrentPage <= 0;
    elements.organizationStatusAuditNextPage.disabled = organizationStatusAuditTotalPages === 0
        || organizationStatusAuditCurrentPage + 1 >= organizationStatusAuditTotalPages;
    setMessage(elements.organizationStatusAuditMessage, "");
}

async function loadOrganizationStatusAudit() {
    if (!hasRealmRole("ADMIN")) {
        setMessage(elements.organizationStatusAuditMessage, "Solo ADMIN puede consultar esta auditoría.", true);
        return;
    }

    const requestSequence = ++organizationStatusAuditRequestSequence;
    let query;
    try {
        query = currentOrganizationStatusAuditFilters();
    } catch (error) {
        elements.organizationStatusAuditRefreshButton.disabled = false;
        elements.organizationStatusAuditExportButton.disabled = false;
        elements.organizationStatusAuditPreviousPage.disabled = organizationStatusAuditCurrentPage <= 0;
        elements.organizationStatusAuditNextPage.disabled = organizationStatusAuditTotalPages === 0
            || organizationStatusAuditCurrentPage + 1 >= organizationStatusAuditTotalPages;
        setMessage(elements.organizationStatusAuditMessage, error.message, true);
        return;
    }

    elements.organizationStatusAuditRefreshButton.disabled = true;
    elements.organizationStatusAuditExportButton.disabled = true;
    elements.organizationStatusAuditPreviousPage.disabled = true;
    elements.organizationStatusAuditNextPage.disabled = true;
    setMessage(elements.organizationStatusAuditMessage, "");

    try {
        const path = `/api/v1/organizations/${encodeURIComponent(organizationStatusAuditOrganizationId)}/status-audit?${query}`;
        const pageResponse = await apiGet(path);
        if (requestSequence !== organizationStatusAuditRequestSequence
            || !elements.organizationStatusAuditDialog.open) {
            return;
        }
        renderOrganizationStatusAuditPage(pageResponse);
    } catch (error) {
        if (requestSequence === organizationStatusAuditRequestSequence) {
            renderOrganizationStatusAuditPlaceholder("No se pudo cargar la auditoría de estado.");
            organizationStatusAuditCurrentPage = 0;
            organizationStatusAuditTotalPages = 0;
            elements.organizationStatusAuditPaginationLabel.textContent = "Página 1 de 1";
            setMessage(
                elements.organizationStatusAuditMessage,
                error.message || "No se pudo cargar la auditoría de estado.",
                true
            );
        }
    } finally {
        if (requestSequence === organizationStatusAuditRequestSequence) {
            elements.organizationStatusAuditRefreshButton.disabled = false;
            elements.organizationStatusAuditExportButton.disabled = false;
            elements.organizationStatusAuditPreviousPage.disabled = organizationStatusAuditCurrentPage <= 0;
            elements.organizationStatusAuditNextPage.disabled = organizationStatusAuditTotalPages === 0
                || organizationStatusAuditCurrentPage + 1 >= organizationStatusAuditTotalPages;
        }
    }
}

async function exportOrganizationStatusAudit() {
    let query;
    try {
        if (!hasRealmRole("ADMIN")) {
            throw new Error("Solo ADMIN puede exportar esta auditoría.");
        }
        query = currentOrganizationStatusAuditFilters(false);
    } catch (error) {
        setMessage(elements.organizationStatusAuditMessage, error.message, true);
        return;
    }

    const path = `/api/v1/organizations/${encodeURIComponent(organizationStatusAuditOrganizationId)}`
        + `/status-audit/export?${query}`;
    elements.organizationStatusAuditExportButton.disabled = true;
    setMessage(elements.organizationStatusAuditMessage, "Preparando la exportación CSV…");

    try {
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
                Accept: "text/csv",
                Authorization: "Bearer " + accessToken
            }
        });

        if (response.status === 401) {
            clearLocalSession();
            throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
        }
        if (response.status === 403) {
            throw new Error("Tu usuario no tiene permisos para exportar esta auditoría.");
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
            let responseBody = null;
            try {
                responseBody = await response.json();
            } catch {
                responseBody = null;
            }
            throw new Error(responseBody?.message || `La API respondió con HTTP ${response.status}.`);
        }

        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = objectUrl;
        link.download = "securefindings-organization-status-audit.csv";
        link.hidden = true;
        document.body.append(link);
        link.click();
        link.remove();
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        setMessage(elements.organizationStatusAuditMessage, "CSV de auditoría descargado.");
    } catch (error) {
        setMessage(
            elements.organizationStatusAuditMessage,
            error.message || "No se pudo exportar la auditoría de estado.",
            true
        );
    } finally {
        elements.organizationStatusAuditExportButton.disabled = false;
    }
}

function formatDueSoonDate(value) {
    const parsedDate = new Date(value);
    if (Number.isNaN(parsedDate.getTime())) {
        return formatDate(value);
    }

    const today = new Date();
    const todayUtc = Date.UTC(today.getFullYear(), today.getMonth(), today.getDate());
    const dueDayUtc = Date.UTC(
        parsedDate.getFullYear(),
        parsedDate.getMonth(),
        parsedDate.getDate()
    );
    const daysUntil = Math.round((dueDayUtc - todayUtc) / 86_400_000);

    if (daysUntil <= 0) {
        return `Vence hoy · ${formatDate(value)}`;
    }
    if (daysUntil === 1) {
        return `Mañana · ${formatDate(value)}`;
    }
    return `En ${daysUntil} días · ${formatDate(value)}`;
}

function renderDueSoon(summary, pageResponse, days) {
    const byStatus = summary.byStatus || {};
    const findings = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    dueSoonPage = Number(pageResponse.page) || 0;
    dueSoonTotalPages = Number(pageResponse.totalPages) || 0;

    elements.dueSoonTotal.textContent = formatNumber(summary.total);
    elements.dueSoonOpen.textContent = `Abiertos: ${formatNumber(byStatus.OPEN)}`;
    elements.dueSoonInProgress.textContent = `En curso: ${formatNumber(byStatus.IN_PROGRESS)}`;
    elements.dueSoonCaption.textContent =
        `Hallazgos abiertos o en curso con fecha límite durante los próximos ${days} días.`;
    elements.dueSoonPageLabel.textContent =
        `Página ${dueSoonPage + 1} de ${Math.max(1, dueSoonTotalPages)}`;
    elements.dueSoonPreviousPage.disabled = dueSoonPage <= 0;
    elements.dueSoonNextPage.disabled =
        dueSoonTotalPages === 0 || dueSoonPage + 1 >= dueSoonTotalPages;
    elements.dueSoonMessage.textContent = "";
    elements.dueSoonMessage.classList.remove("error");
    elements.dueSoonList.replaceChildren();

    if (findings.length === 0) {
        const empty = document.createElement("li");
        empty.className = "due-soon-empty";
        empty.textContent = "No hay hallazgos próximos a vencer en este periodo.";
        elements.dueSoonList.append(empty);
        return;
    }

    findings.forEach((finding) => {
        const item = document.createElement("li");
        item.className = "due-soon-item";

        const openButton = document.createElement("button");
        openButton.type = "button";
        openButton.className = "due-soon-open-button";
        openButton.dataset.dueFindingId = String(finding.id || "");
        openButton.disabled = !finding.id;
        openButton.setAttribute(
            "aria-label",
            `Abrir ${finding.title || "hallazgo"}, con fecha límite ${formatDate(finding.dueAt)}`
        );

        const title = document.createElement("strong");
        title.textContent = finding.title || "Sin título";
        const dueDate = document.createElement("span");
        dueDate.className = "due-soon-date";
        dueDate.textContent = formatDueSoonDate(finding.dueAt);
        openButton.append(title, dueDate);

        const linkedAsset = finding.assetId ? assetsById.get(finding.assetId) : null;
        const asset = document.createElement("span");
        asset.className = "due-soon-asset muted";
        asset.textContent = linkedAsset?.name || (finding.assetId ? "Activo asociado" : "Sin activo asociado");

        const badges = document.createElement("div");
        badges.className = "due-soon-badges";
        badges.append(
            createBadge(finding.severity, severityLabels, ""),
            createBadge(finding.status, statusLabels, "")
        );

        item.append(openButton, asset, badges);
        elements.dueSoonList.append(item);
    });

    if (Number(pageResponse.totalElements) > findings.length) {
        const more = document.createElement("li");
        more.className = "due-soon-more muted";
        more.textContent = `${formatNumber(pageResponse.totalElements)} hallazgos en total · 5 por página.`;
        elements.dueSoonList.append(more);
    }
}

function renderOverduePlaceholder(message) {
    const row = document.createElement("tr");
    const cell = document.createElement("td");
    cell.colSpan = 5;
    cell.className = "table-empty";
    cell.textContent = message;
    row.append(cell);
    elements.overdueTableBody.replaceChildren(row);
}

function renderOverdue(summary, pageResponse) {
    const findings = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    const byStatus = summary.byStatus || {};
    const bySeverity = summary.bySeverity || {};
    const severityOrder = ["CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO"];

    overduePage = Number(pageResponse.page) || 0;
    overdueTotalPages = Number(pageResponse.totalPages) || 0;
    elements.overdueTotal.textContent = formatNumber(summary.total);
    elements.overdueStatusSummary.replaceChildren(
        ...[
            ["OPEN", "Abiertos"],
            ["IN_PROGRESS", "En curso"]
        ].map(([status, label]) => {
            const item = document.createElement("span");
            item.textContent = `${label}: ${formatNumber(byStatus[status])}`;
            return item;
        })
    );
    elements.overdueSeveritySummary.replaceChildren(
        ...severityOrder.map((severity) => {
            const item = document.createElement("span");
            item.textContent = `${severityLabels[severity]}: ${formatNumber(bySeverity[severity])}`;
            return item;
        })
    );
    const summaryCutoff = summary.asOf
        ? `Corte del resumen: ${formatDate(summary.asOf)}.`
        : "";
    elements.overdueCaption.textContent = [
        "Hallazgos abiertos o en curso con fecha límite alcanzada o superada.",
        summaryCutoff,
        "La exportación CSV admite hasta 1000 filas."
    ].filter(Boolean).join(" ");
    elements.overduePageLabel.textContent =
        `Página ${overduePage + 1} de ${Math.max(1, overdueTotalPages)} · `
        + `${formatNumber(pageResponse.totalElements)} resultados`;
    elements.overduePreviousPage.disabled = overduePage <= 0;
    elements.overdueNextPage.disabled = overdueTotalPages === 0
        || overduePage + 1 >= overdueTotalPages;
    setMessage(elements.overdueMessage, "");
    elements.overdueTableBody.replaceChildren();

    if (findings.length === 0) {
        renderOverduePlaceholder("No hay hallazgos vencidos abiertos o en curso.");
        return;
    }

    findings.forEach((finding) => {
        const row = document.createElement("tr");
        const titleCell = document.createElement("td");
        const openButton = document.createElement("button");
        openButton.type = "button";
        openButton.className = "finding-open-button";
        openButton.dataset.overdueFindingId = String(finding.id || "");
        openButton.disabled = !finding.id;
        openButton.setAttribute(
            "aria-label",
            `Abrir detalle del hallazgo vencido: ${finding.title || "Sin título"}`
        );
        const title = document.createElement("span");
        title.className = "finding-title";
        title.textContent = finding.title || "Sin título";
        openButton.append(title);
        titleCell.append(openButton);

        const linkedAsset = finding.assetId ? assetsById.get(finding.assetId) : null;
        const assetCell = createTextCell(
            linkedAsset?.name || (finding.assetId ? String(finding.assetId).slice(0, 8) : "Sin activo")
        );
        if (finding.assetId) {
            assetCell.title = linkedAsset?.identifier
                ? `${linkedAsset.name} · ${linkedAsset.identifier} · ${finding.assetId}`
                : finding.assetId;
        }

        const dueDateCell = createTextCell(
            `Vencido desde ${formatDate(finding.dueAt)}`,
            "overdue-date"
        );
        const severityCell = document.createElement("td");
        severityCell.append(createBadge(finding.severity, severityLabels, ""));
        const statusCell = document.createElement("td");
        statusCell.append(createBadge(finding.status, statusLabels, ""));
        row.append(titleCell, assetCell, dueDateCell, severityCell, statusCell);
        elements.overdueTableBody.append(row);
    });
}

function createTextCell(value, className = "") {
    const cell = document.createElement("td");
    cell.textContent = value || "—";

    if (className) {
        cell.className = className;
    }

    return cell;
}

function renderAssetSummary(summary, filters) {
    const byStatus = summary.byStatus || {};
    elements.assetsTotal.textContent = formatNumber(summary.total);
    elements.assetsActive.textContent = formatNumber(byStatus.ACTIVE);
    elements.assetsArchived.textContent = formatNumber(byStatus.ARCHIVED);
    elements.assetsSummaryCaption.textContent = currentAssetSummaryCaption(filters);
    setMessage(elements.assetsSummaryMessage, "");
}

function currentAssetSummaryCaption(filters) {
    const createdFromValue = filters.get("createdFrom");
    const createdToValue = filters.get("createdTo");
    const range = [];

    if (createdFromValue) {
        range.push(`desde ${formatDate(new Date(createdFromValue).toISOString())}`);
    }
    if (createdToValue) {
        range.push(`hasta ${formatDate(new Date(createdToValue).toISOString())}`);
    }

    return range.length > 0
        ? `Tarjetas para activos creados ${range.join(" ")}. El listado mantiene sus filtros.`
        : "El resumen abarca todas las fechas de creación. El rango no modifica el listado.";
}

function renderAssets(pageResponse) {
    const assets = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    const isAdmin = hasRealmRole("ADMIN");

    elements.createAssetButton.hidden = !isAdmin;
    elements.importAssetsButton.hidden = !isAdmin;
    elements.assetsReadOnlyNote.hidden = isAdmin;
    elements.assetsTableBody.replaceChildren();

    if (assets.length === 0) {
        const row = document.createElement("tr");
        const cell = document.createElement("td");
        cell.colSpan = isAdmin ? 8 : 7;
        cell.className = "table-empty";
        cell.textContent = "No hay activos que coincidan con los filtros.";
        row.append(cell);
        elements.assetsTableBody.append(row);
    } else {
        assets.forEach((asset) => {
            if (asset?.id) {
                assetsById.set(asset.id, asset);
                if (selectedAssetIds.has(asset.id)) {
                    selectedAssetIds.set(asset.id, {
                        status: asset.status || ""
                    });
                }
            }

            const row = document.createElement("tr");
            const assetId = String(asset.id || "");
            const selectionCell = document.createElement("td");
            selectionCell.className = "asset-selection-cell";
            selectionCell.hidden = !isAdmin;

            const selectionCheckbox = document.createElement("input");
            selectionCheckbox.type = "checkbox";
            selectionCheckbox.className = "asset-selection-checkbox";
            selectionCheckbox.dataset.selectAssetId = assetId;
            selectionCheckbox.dataset.assetStatus = String(asset.status || "");
            selectionCheckbox.checked = selectedAssetIds.has(assetId);
            selectionCheckbox.disabled = !assetId;
            selectionCheckbox.setAttribute(
                "aria-label",
                `Seleccionar activo: ${asset.name || asset.identifier || "sin nombre"}`
            );
            selectionCell.append(selectionCheckbox);

            const nameCell = document.createElement("td");
            const name = document.createElement("strong");
            name.className = "asset-name";
            name.textContent = asset.name || "Sin nombre";
            const identifier = document.createElement("div");
            identifier.className = "asset-identifier muted";
            identifier.textContent = asset.identifier || "Sin identificador";
            nameCell.append(name, identifier);

            const typeCell = createTextCell(assetTypeLabels[asset.type] || asset.type);
            const environmentCell = createTextCell(
                assetEnvironmentLabels[asset.environment] || asset.environment
            );

            const criticalityCell = document.createElement("td");
            criticalityCell.append(
                createBadge(asset.criticality, assetCriticalityLabels, "")
            );

            const statusCell = document.createElement("td");
            statusCell.append(
                createBadge(asset.status, assetStatusLabels, "")
            );

            const updatedCell = createTextCell(formatDate(asset.updatedAt));
            const actionsCell = document.createElement("td");
            actionsCell.className = "asset-actions-cell";

            const findingsButton = document.createElement("button");
            findingsButton.type = "button";
            findingsButton.className = "button button-quiet asset-action-button";
            findingsButton.dataset.assetAction = "findings";
            findingsButton.dataset.assetId = String(asset.id || "");
            findingsButton.disabled = !asset.id;
            findingsButton.textContent = "Hallazgos";
            findingsButton.setAttribute(
                "aria-label",
                `Ver hallazgos del activo ${asset.name || asset.identifier || "sin nombre"}`
            );
            actionsCell.append(findingsButton);

            if (hasRealmRole("ANALYST") || isAdmin) {
                const auditButton = document.createElement("button");
                auditButton.type = "button";
                auditButton.className = "button button-quiet asset-action-button";
                auditButton.dataset.assetAction = "audit";
                auditButton.dataset.assetId = assetId;
                auditButton.disabled = !assetId;
                auditButton.textContent = "Auditoría";
                auditButton.setAttribute(
                    "aria-label",
                    `Ver auditoría del activo ${asset.name || asset.identifier || "sin nombre"}`
                );
                actionsCell.append(auditButton);
            }

            if (isAdmin) {
                const editButton = document.createElement("button");
                editButton.type = "button";
                editButton.className = "button button-quiet asset-action-button";
                editButton.dataset.assetAction = "edit";
                editButton.dataset.assetId = String(asset.id || "");
                editButton.disabled = !asset.id;
                editButton.textContent = "Editar";
                editButton.setAttribute(
                    "aria-label",
                    `Editar el activo ${asset.name || asset.identifier || "sin nombre"}`
                );
                actionsCell.append(editButton);
            }

            row.append(
                selectionCell,
                nameCell,
                typeCell,
                environmentCell,
                criticalityCell,
                statusCell,
                updatedCell,
                actionsCell
            );
            elements.assetsTableBody.append(row);
        });
    }

    assetsCurrentPage = Number(pageResponse.page) || 0;
    assetsTotalPages = Number(pageResponse.totalPages) || 0;
    elements.assetsPaginationLabel.textContent =
        `Página ${assetsCurrentPage + 1} de ${Math.max(1, assetsTotalPages)} · `
        + `${formatNumber(pageResponse.totalElements)} resultados`;
    elements.assetsPreviousPage.disabled = assetsCurrentPage <= 0;
    elements.assetsNextPage.disabled =
        assetsTotalPages === 0 || assetsCurrentPage + 1 >= assetsTotalPages;
    elements.assetsMessage.textContent = "";
    elements.assetsMessage.classList.remove("error");
    updateBulkAssetSelection();
}

function currentAssetFilters(includePagination = true) {
    const query = new URLSearchParams();
    if (includePagination) {
        query.set("page", String(assetsCurrentPage));
        query.set("size", String(PAGE_SIZE));
    }

    const filters = [
        ["q", elements.assetsSearch.value.trim()],
        ["type", elements.assetsTypeFilter.value],
        ["environment", elements.assetsEnvironmentFilter.value],
        ["criticality", elements.assetsCriticalityFilter.value],
        ["status", elements.assetsStatusFilter.value]
    ];

    filters.forEach(([name, value]) => {
        if (value) {
            query.set(name, value);
        }
    });

    return query;
}

function currentAssetSummaryFilters() {
    const query = new URLSearchParams();
    const createdFromValue = elements.assetsSummaryCreatedFrom.value;
    const createdToValue = elements.assetsSummaryCreatedTo.value;
    const createdFrom = createdFromValue ? new Date(createdFromValue) : null;
    const createdTo = createdToValue ? new Date(createdToValue) : null;

    if (createdFrom && Number.isNaN(createdFrom.getTime())) {
        throw new Error("La fecha inicial de creación no es válida.");
    }
    if (createdTo && Number.isNaN(createdTo.getTime())) {
        throw new Error("La fecha final de creación no es válida.");
    }
    if (createdFrom && createdTo && createdFrom > createdTo) {
        throw new Error("La fecha inicial debe ser anterior o igual a la fecha final.");
    }
    if (createdFrom) {
        query.set("createdFrom", createdFrom.toISOString());
    }
    if (createdTo) {
        query.set("createdTo", createdTo.toISOString());
    }

    return query;
}

async function loadAssetSummary() {
    const requestSequence = ++assetSummaryRequestSequence;
    let filters;

    try {
        filters = currentAssetSummaryFilters();
    } catch (error) {
        setMessage(elements.assetsSummaryMessage, error.message, true);
        return;
    }

    const queryString = filters.toString();
    const endpoint = queryString
        ? `/api/v1/assets/summary?${queryString}`
        : "/api/v1/assets/summary";
    setMessage(elements.assetsSummaryMessage, "Actualizando resumen…");

    try {
        const summary = await apiGet(endpoint);
        if (requestSequence !== assetSummaryRequestSequence) {
            return;
        }
        renderAssetSummary(summary, filters);
    } catch (error) {
        if (requestSequence === assetSummaryRequestSequence) {
            setMessage(
                elements.assetsSummaryMessage,
                error.message || "No se pudo cargar el resumen del inventario.",
                true
            );
        }
    }
}

async function loadAssets() {
    const requestSequence = ++assetRequestSequence;
    const query = currentAssetFilters();

    elements.assetsTableBody.replaceChildren();
    const loadingRow = document.createElement("tr");
    const loadingCell = document.createElement("td");
    loadingCell.colSpan = hasRealmRole("ADMIN") ? 8 : 7;
    loadingCell.className = "table-empty";
    loadingCell.textContent = "Cargando inventario…";
    loadingRow.append(loadingCell);
    elements.assetsTableBody.append(loadingRow);
    elements.assetsMessage.textContent = "";
    elements.assetsPreviousPage.disabled = true;
    elements.assetsNextPage.disabled = true;

    try {
        const [pageResponse] = await Promise.all([
            apiGet(`/api/v1/assets?${query}`),
            loadAssetSummary()
        ]);

        if (requestSequence !== assetRequestSequence) {
            return;
        }

        renderAssets(pageResponse);
    } catch (error) {
        if (requestSequence === assetRequestSequence) {
            const errorRow = document.createElement("tr");
            const errorCell = document.createElement("td");
            errorCell.colSpan = hasRealmRole("ADMIN") ? 8 : 7;
            errorCell.className = "table-empty";
            errorCell.textContent = "No se pudo cargar el inventario.";
            errorRow.append(errorCell);
            elements.assetsTableBody.replaceChildren(errorRow);
            elements.assetsTotal.textContent = "—";
            elements.assetsActive.textContent = "—";
            elements.assetsArchived.textContent = "—";
            setMessage(
                elements.assetsMessage,
                error.message || "No se pudo cargar el inventario.",
                true
            );
        }
    }
}

async function exportAssets() {
    elements.assetsExportButton.disabled = true;
    setMessage(elements.assetsMessage, "Preparando la exportación CSV…");

    try {
        if (!accessToken) {
            throw new Error("La sesión ha terminado. Inicia sesión de nuevo.");
        }
        if (tokenExpiresAt > 0 && Date.now() >= tokenExpiresAt - 5000) {
            clearLocalSession();
            throw new Error("El token ha caducado. Inicia sesión de nuevo.");
        }

        const query = currentAssetFilters(false);
        const queryString = query.toString();
        const endpoint = queryString
            ? `/api/v1/assets/export?${queryString}`
            : "/api/v1/assets/export";
        const response = await fetch(endpoint, {
            method: "GET",
            cache: "no-store",
            headers: {
                Accept: "text/csv",
                Authorization: "Bearer " + accessToken
            }
        });

        if (response.status === 401) {
            clearLocalSession();
            throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
        }
        if (response.status === 403) {
            throw new Error("Tu usuario no tiene permisos para exportar activos.");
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
            let responseBody = null;
            try {
                responseBody = await response.json();
            } catch {
                responseBody = null;
            }
            throw new Error(
                responseBody?.message || `La API respondió con HTTP ${response.status}.`
            );
        }

        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = objectUrl;
        link.download = "securefindings-assets.csv";
        link.hidden = true;
        document.body.append(link);
        link.click();
        link.remove();
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        setMessage(elements.assetsMessage, "CSV del inventario descargado.");
    } catch (error) {
        setMessage(
            elements.assetsMessage,
            error.message || "No se pudo exportar el inventario.",
            true
        );
    } finally {
        elements.assetsExportButton.disabled = false;
    }
}

function showAssetAuditForAsset(assetId) {
    const normalizedAssetId = String(assetId || "").trim();
    if (!normalizedAssetId) {
        return;
    }

    const asset = assetsById.get(normalizedAssetId);
    assetAuditAssetId = normalizedAssetId;
    assetAuditAssetName = asset?.name || asset?.identifier || null;
    assetAuditCurrentPage = 0;
    elements.assetAuditFiltersForm.reset();
    elements.assetAuditHeading.textContent = "Historial del activo";
    elements.assetAuditDescription.hidden = true;
    const assetScopeParts = [assetAuditAssetName];
    if (asset?.identifier && asset.identifier !== assetAuditAssetName) {
        assetScopeParts.push(asset.identifier);
    }
    elements.assetAuditScope.textContent = assetScopeParts.filter(Boolean).join(" · ")
        || `ID del activo: ${assetAuditAssetId}`;
    elements.assetAuditScope.hidden = false;
    elements.assetAuditGlobalButton.hidden = false;
    elements.assetAuditExportButton.hidden = false;
    setMessage(elements.assetAuditMessage, "");
    elements.assetAuditSection.scrollIntoView({ behavior: "smooth", block: "start" });
    loadAssetAudit();
}

function showGlobalAssetAudit() {
    assetAuditAssetId = null;
    assetAuditAssetName = null;
    assetAuditCurrentPage = 0;
    elements.assetAuditFiltersForm.reset();
    elements.assetAuditHeading.textContent = "Auditoría del inventario";
    elements.assetAuditDescription.hidden = false;
    elements.assetAuditScope.textContent = "";
    elements.assetAuditScope.hidden = true;
    elements.assetAuditGlobalButton.hidden = true;
    elements.assetAuditExportButton.hidden = false;
    setMessage(elements.assetAuditMessage, "");
    loadAssetAudit();
}

function currentAssetAuditFilters(includePage = true) {
    const query = new URLSearchParams();
    if (includePage) {
        query.set("page", String(assetAuditCurrentPage));
        query.set("size", String(ASSET_AUDIT_PAGE_SIZE));
    }

    const action = elements.assetAuditActionFilter.value;
    const actor = elements.assetAuditActorFilter.value.trim();
    const requestId = elements.assetAuditRequestIdFilter.value.trim();
    const occurredFromValue = elements.assetAuditOccurredFrom.value;
    const occurredToValue = elements.assetAuditOccurredTo.value;
    const occurredFrom = occurredFromValue ? new Date(occurredFromValue) : null;
    const occurredTo = occurredToValue ? new Date(occurredToValue) : null;

    if (action) {
        if (!Object.prototype.hasOwnProperty.call(assetAuditActionLabels, action)) {
            throw new Error("Selecciona una acción de auditoría válida.");
        }
        query.set("action", action);
    }

    if (actor) {
        if (actor.length > 255) {
            throw new Error("El actor no puede superar los 255 caracteres.");
        }
        query.set("actor", actor);
    }

    if (requestId) {
        if (!/^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$/.test(requestId)) {
            throw new Error("El identificador de petición debe tener entre 1 y 64 caracteres válidos.");
        }
        query.set("requestId", requestId);
    }

    if (occurredFrom && Number.isNaN(occurredFrom.getTime())) {
        throw new Error("La fecha inicial no es válida.");
    }
    if (occurredTo && Number.isNaN(occurredTo.getTime())) {
        throw new Error("La fecha final no es válida.");
    }
    if (occurredFrom && occurredTo && occurredFrom > occurredTo) {
        throw new Error("La fecha inicial debe ser anterior o igual a la fecha final.");
    }
    if (occurredFrom) {
        query.set("occurredFrom", occurredFrom.toISOString());
    }
    if (occurredTo) {
        query.set("occurredTo", occurredTo.toISOString());
    }

    return query;
}

function renderAssetAuditPlaceholder(message) {
    const row = document.createElement("tr");
    const cell = document.createElement("td");
    cell.colSpan = 5;
    cell.className = "table-empty";
    cell.textContent = message;
    row.append(cell);
    elements.assetAuditTableBody.replaceChildren(row);
}

function renderAssetAuditPage(pageResponse) {
    const entries = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    const isAssetScoped = Boolean(assetAuditAssetId);
    assetAuditCurrentPage = Number(pageResponse.page) || 0;
    assetAuditTotalPages = Number(pageResponse.totalPages) || 0;
    elements.assetAuditTableBody.replaceChildren();

    if (entries.length === 0) {
        renderAssetAuditPlaceholder("No hay eventos que coincidan con los filtros.");
    } else {
        entries.forEach((entry) => {
            const row = document.createElement("tr");
            const occurredAtCell = createTextCell(formatDate(entry.occurredAt));
            const assetCell = document.createElement("td");
            const asset = entry.assetId ? assetsById.get(entry.assetId) : null;

            if (asset && !isAssetScoped) {
                const openAuditButton = document.createElement("button");
                openAuditButton.type = "button";
                openAuditButton.className = "asset-audit-open-button";
                openAuditButton.dataset.auditAssetId = String(entry.assetId);
                openAuditButton.setAttribute(
                    "aria-label",
                    `Abrir el historial de ${asset.name || asset.identifier || "este activo"}`
                );
                const assetName = document.createElement("strong");
                assetName.className = "asset-audit-name";
                assetName.textContent = asset.name || "Activo";
                const assetIdentifier = document.createElement("div");
                assetIdentifier.className = "asset-audit-id muted";
                assetIdentifier.textContent = asset.identifier || String(entry.assetId);
                assetIdentifier.title = String(entry.assetId);
                openAuditButton.append(assetName, assetIdentifier);
                assetCell.append(openAuditButton);
            } else if (entry.assetId && !isAssetScoped) {
                const openAuditButton = document.createElement("button");
                openAuditButton.type = "button";
                openAuditButton.className = "asset-audit-open-button asset-audit-id";
                openAuditButton.dataset.auditAssetId = String(entry.assetId);
                openAuditButton.textContent = String(entry.assetId);
                openAuditButton.title = `Abrir el historial del activo ${entry.assetId}`;
                openAuditButton.setAttribute(
                    "aria-label",
                    `Abrir el historial del activo ${entry.assetId}`
                );
                assetCell.append(openAuditButton);
            } else if (asset) {
                assetCell.textContent = asset.name || asset.identifier || String(entry.assetId);
            } else if (entry.assetId) {
                assetCell.textContent = String(entry.assetId);
                assetCell.title = String(entry.assetId);
                assetCell.className = "asset-audit-id";
            } else {
                assetCell.textContent = "Activo eliminado";
            }

            const actionCell = createTextCell(
                assetAuditActionLabels[entry.action] || entry.action || "Evento"
            );
            const actorCell = createTextCell(entry.actor || "Sistema");
            const requestIdCell = createTextCell(entry.requestId || "—", "asset-audit-request-id");
            if (entry.requestId) {
                requestIdCell.title = entry.requestId;
            }

            row.append(occurredAtCell, assetCell, actionCell, actorCell, requestIdCell);
            elements.assetAuditTableBody.append(row);
        });
    }

    elements.assetAuditPaginationLabel.textContent =
        `Página ${assetAuditCurrentPage + 1} de ${Math.max(1, assetAuditTotalPages)} · `
        + `${formatNumber(pageResponse.totalElements)} eventos`;
    elements.assetAuditPreviousPage.disabled = assetAuditCurrentPage <= 0;
    elements.assetAuditNextPage.disabled = assetAuditTotalPages === 0
        || assetAuditCurrentPage + 1 >= assetAuditTotalPages;
    setMessage(elements.assetAuditMessage, "");
}

async function loadAssetAudit() {
    const requestSequence = ++assetAuditRequestSequence;
    let query;

    try {
        query = currentAssetAuditFilters();
    } catch (error) {
        setMessage(elements.assetAuditMessage, error.message, true);
        return;
    }

    const loadingRow = document.createElement("tr");
    const loadingCell = document.createElement("td");
    loadingCell.colSpan = 5;
    loadingCell.className = "table-empty";
    loadingCell.textContent = "Cargando auditoría…";
    loadingRow.append(loadingCell);
    elements.assetAuditTableBody.replaceChildren(loadingRow);
    elements.assetAuditRefreshButton.disabled = true;
    elements.assetAuditExportButton.disabled = true;
    elements.assetAuditPreviousPage.disabled = true;
    elements.assetAuditNextPage.disabled = true;
    setMessage(elements.assetAuditMessage, "");

    try {
        const endpoint = assetAuditAssetId
            ? `/api/v1/assets/${encodeURIComponent(assetAuditAssetId)}/audit`
            : "/api/v1/organizations/current/audit/assets";
        const pageResponse = await apiGet(`${endpoint}?${query}`);
        if (requestSequence !== assetAuditRequestSequence) {
            return;
        }
        renderAssetAuditPage(pageResponse);
    } catch (error) {
        if (requestSequence === assetAuditRequestSequence) {
            renderAssetAuditPlaceholder("No se pudo cargar la auditoría de activos.");
            assetAuditCurrentPage = 0;
            assetAuditTotalPages = 0;
            elements.assetAuditPaginationLabel.textContent = "Página 1 de 1";
            setMessage(
                elements.assetAuditMessage,
                error.message || "No se pudo cargar la auditoría de activos.",
                true
            );
        }
    } finally {
        if (requestSequence === assetAuditRequestSequence) {
            elements.assetAuditRefreshButton.disabled = false;
            elements.assetAuditExportButton.disabled = false;
            elements.assetAuditPreviousPage.disabled = assetAuditCurrentPage <= 0;
            elements.assetAuditNextPage.disabled = assetAuditTotalPages === 0
                || assetAuditCurrentPage + 1 >= assetAuditTotalPages;
        }
    }
}

async function exportAssetAudit() {
    const assetId = assetAuditAssetId;
    let query;
    try {
        query = currentAssetAuditFilters(false);
    } catch (error) {
        setMessage(elements.assetAuditMessage, error.message, true);
        return;
    }

    const endpoint = assetId
        ? `/api/v1/assets/${encodeURIComponent(assetId)}/audit/export`
        : "/api/v1/organizations/current/audit/assets/export";
    const queryString = query.toString();
    const path = queryString ? `${endpoint}?${queryString}` : endpoint;
    const downloadFileName = assetId
        ? `securefindings-asset-audit-${assetId}.csv`
        : "securefindings-asset-audit.csv";
    elements.assetAuditExportButton.disabled = true;
    setMessage(elements.assetAuditMessage, "Preparando la exportación CSV…");

    try {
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
                Accept: "text/csv",
                Authorization: "Bearer " + accessToken
            }
        });

        if (response.status === 401) {
            clearLocalSession();
            throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
        }
        if (response.status === 403) {
            throw new Error("Tu usuario no tiene permisos para exportar esta auditoría.");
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
            let responseBody = null;
            try {
                responseBody = await response.json();
            } catch {
                responseBody = null;
            }
            throw new Error(
                responseBody?.message || `La API respondió con HTTP ${response.status}.`
            );
        }

        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = objectUrl;
        link.download = downloadFileName;
        link.hidden = true;
        document.body.append(link);
        link.click();
        link.remove();
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        setMessage(
            elements.assetAuditMessage,
            assetId
                ? "CSV del historial del activo descargado."
                : "CSV de auditoría descargado."
        );
    } catch (error) {
        setMessage(
            elements.assetAuditMessage,
            error.message || "No se pudo exportar la auditoría de activos.",
            true
        );
    } finally {
        elements.assetAuditExportButton.disabled = false;
    }
}

function currentOrganizationAuditFilters(includePage = true) {
    const query = new URLSearchParams();
    if (includePage) {
        query.set("page", String(organizationAuditCurrentPage));
        query.set("size", String(ORGANIZATION_AUDIT_PAGE_SIZE));
    }

    const action = elements.organizationAuditActionFilter.value;
    const actor = elements.organizationAuditActorFilter.value.trim();
    const requestId = elements.organizationAuditRequestIdFilter.value.trim();
    const occurredFromValue = elements.organizationAuditOccurredFrom.value;
    const occurredToValue = elements.organizationAuditOccurredTo.value;
    const occurredFrom = occurredFromValue ? new Date(occurredFromValue) : null;
    const occurredTo = occurredToValue ? new Date(occurredToValue) : null;

    if (action) {
        if (!Object.prototype.hasOwnProperty.call(auditActionLabels, action)) {
            throw new Error("Selecciona una acción de auditoría válida.");
        }
        query.set("action", action);
    }

    if (actor) {
        if (actor.length > 255) {
            throw new Error("El actor no puede superar los 255 caracteres.");
        }
        query.set("actor", actor);
    }

    if (requestId) {
        if (!/^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$/.test(requestId)) {
            throw new Error("El identificador de petición debe tener entre 1 y 64 caracteres válidos.");
        }
        query.set("requestId", requestId);
    }

    if (occurredFrom && Number.isNaN(occurredFrom.getTime())) {
        throw new Error("La fecha inicial no es válida.");
    }
    if (occurredTo && Number.isNaN(occurredTo.getTime())) {
        throw new Error("La fecha final no es válida.");
    }
    if (occurredFrom && occurredTo && occurredFrom > occurredTo) {
        throw new Error("La fecha inicial debe ser anterior o igual a la fecha final.");
    }
    if (occurredFrom) {
        query.set("occurredFrom", occurredFrom.toISOString());
    }
    if (occurredTo) {
        query.set("occurredTo", occurredTo.toISOString());
    }

    return query;
}

function renderOrganizationAuditPlaceholder(message) {
    const row = document.createElement("tr");
    const cell = document.createElement("td");
    cell.colSpan = 6;
    cell.className = "table-empty";
    cell.textContent = message;
    row.append(cell);
    elements.organizationAuditTableBody.replaceChildren(row);
}

function renderOrganizationAuditPage(pageResponse) {
    const entries = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    organizationAuditCurrentPage = Number(pageResponse.page) || 0;
    organizationAuditTotalPages = Number(pageResponse.totalPages) || 0;
    elements.organizationAuditTableBody.replaceChildren();

    if (entries.length === 0) {
        renderOrganizationAuditPlaceholder("No hay eventos que coincidan con los filtros.");
    } else {
        entries.forEach((entry) => {
            const row = document.createElement("tr");
            const occurredAtCell = createTextCell(formatDate(entry.occurredAt));
            const findingIdCell = createTextCell(
                entry.findingId || "—",
                "organization-audit-id"
            );
            if (entry.findingId) {
                findingIdCell.title = String(entry.findingId);
            }

            const actionCell = createTextCell(
                auditActionLabels[entry.action] || entry.action || "Evento"
            );
            const actorCell = createTextCell(entry.actor || "Sistema");
            const requestIdCell = createTextCell(
                entry.requestId || "—",
                "organization-audit-request-id"
            );
            if (entry.requestId) {
                requestIdCell.title = entry.requestId;
            }

            const detailsCell = document.createElement("td");
            detailsCell.className = "organization-audit-details";
            if (entry.previousStatus || entry.newStatus) {
                const transition = document.createElement("div");
                transition.className = "organization-audit-transition";
                const previous = statusLabels[entry.previousStatus]
                    || entry.previousStatus
                    || "—";
                const next = statusLabels[entry.newStatus]
                    || entry.newStatus
                    || "—";
                transition.textContent = `${previous} → ${next}`;
                detailsCell.append(transition);
            }
            if (entry.previousSeverity || entry.newSeverity) {
                const transition = document.createElement("div");
                transition.className = "organization-audit-transition";
                const previous = severityLabels[entry.previousSeverity]
                    || entry.previousSeverity
                    || "—";
                const next = severityLabels[entry.newSeverity]
                    || entry.newSeverity
                    || "—";
                transition.textContent = `Severidad: ${previous} → ${next}`;
                detailsCell.append(transition);
            }
            if (entry.previousDueAt || entry.newDueAt) {
                const transition = document.createElement("div");
                transition.className = "organization-audit-transition";
                const previous = entry.previousDueAt
                    ? formatDate(entry.previousDueAt)
                    : "Sin fecha";
                const next = entry.newDueAt
                    ? formatDate(entry.newDueAt)
                    : "Sin fecha";
                transition.textContent = `Fecha límite: ${previous} → ${next}`;
                detailsCell.append(transition);
            }
            if (entry.previousAssetId || entry.newAssetId) {
                const transition = document.createElement("div");
                transition.className = "organization-audit-transition";
                const previous = entry.previousAssetId || "Sin activo";
                const next = entry.newAssetId || "Sin activo";
                transition.textContent = `Activo asociado: ${previous} → ${next}`;
                detailsCell.append(transition);
            }
            if (entry.reason) {
                const reason = document.createElement("p");
                reason.className = "organization-audit-reason";
                reason.textContent = entry.reason;
                detailsCell.append(reason);
            }
            if (!entry.previousStatus
                && !entry.newStatus
                && !entry.previousSeverity
                && !entry.newSeverity
                && !entry.previousDueAt
                && !entry.newDueAt
                && !entry.previousAssetId
                && !entry.newAssetId
                && !entry.reason) {
                detailsCell.textContent = "—";
            }

            row.append(
                occurredAtCell,
                findingIdCell,
                actionCell,
                actorCell,
                requestIdCell,
                detailsCell
            );
            elements.organizationAuditTableBody.append(row);
        });
    }

    elements.organizationAuditPaginationLabel.textContent =
        `Página ${organizationAuditCurrentPage + 1} de ${Math.max(1, organizationAuditTotalPages)} · `
        + `${formatNumber(pageResponse.totalElements)} eventos`;
    elements.organizationAuditPreviousPage.disabled = organizationAuditCurrentPage <= 0;
    elements.organizationAuditNextPage.disabled = organizationAuditTotalPages === 0
        || organizationAuditCurrentPage + 1 >= organizationAuditTotalPages;
    setMessage(elements.organizationAuditMessage, "");
}

async function loadOrganizationAudit() {
    const requestSequence = ++organizationAuditRequestSequence;
    let query;

    try {
        query = currentOrganizationAuditFilters();
    } catch (error) {
        setMessage(elements.organizationAuditMessage, error.message, true);
        return;
    }

    renderOrganizationAuditPlaceholder("Cargando auditoría de hallazgos…");
    elements.organizationAuditRefreshButton.disabled = true;
    elements.organizationAuditExportButton.disabled = true;
    elements.organizationAuditPreviousPage.disabled = true;
    elements.organizationAuditNextPage.disabled = true;
    setMessage(elements.organizationAuditMessage, "");

    try {
        const pageResponse = await apiGet(
            "/api/v1/organizations/current/audit?" + query
        );
        if (requestSequence !== organizationAuditRequestSequence) {
            return;
        }
        renderOrganizationAuditPage(pageResponse);
    } catch (error) {
        if (requestSequence === organizationAuditRequestSequence) {
            renderOrganizationAuditPlaceholder("No se pudo cargar la auditoría de hallazgos.");
            organizationAuditCurrentPage = 0;
            organizationAuditTotalPages = 0;
            elements.organizationAuditPaginationLabel.textContent = "Página 1 de 1";
            setMessage(
                elements.organizationAuditMessage,
                error.message || "No se pudo cargar la auditoría de hallazgos.",
                true
            );
        }
    } finally {
        if (requestSequence === organizationAuditRequestSequence) {
            elements.organizationAuditRefreshButton.disabled = false;
            elements.organizationAuditExportButton.disabled = false;
            elements.organizationAuditPreviousPage.disabled = organizationAuditCurrentPage <= 0;
            elements.organizationAuditNextPage.disabled = organizationAuditTotalPages === 0
                || organizationAuditCurrentPage + 1 >= organizationAuditTotalPages;
        }
    }
}

async function exportOrganizationAudit() {
    let query;
    try {
        query = currentOrganizationAuditFilters(false);
    } catch (error) {
        setMessage(elements.organizationAuditMessage, error.message, true);
        return;
    }

    const path = "/api/v1/organizations/current/audit/export?" + query;
    elements.organizationAuditExportButton.disabled = true;
    setMessage(elements.organizationAuditMessage, "Preparando la exportación CSV…");

    try {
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
                Accept: "text/csv",
                Authorization: "Bearer " + accessToken
            }
        });

        if (response.status === 401) {
            clearLocalSession();
            throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
        }
        if (response.status === 403) {
            throw new Error("Tu usuario no tiene permisos para exportar esta auditoría.");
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
            let responseBody = null;
            try {
                responseBody = await response.json();
            } catch {
                responseBody = null;
            }
            throw new Error(
                responseBody?.message || `La API respondió con HTTP ${response.status}.`
            );
        }

        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = objectUrl;
        link.download = "securefindings-finding-audit.csv";
        link.hidden = true;
        document.body.append(link);
        link.click();
        link.remove();
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        setMessage(elements.organizationAuditMessage, "CSV de auditoría descargado.");
    } catch (error) {
        setMessage(
            elements.organizationAuditMessage,
            error.message || "No se pudo exportar la auditoría de hallazgos.",
            true
        );
    } finally {
        elements.organizationAuditExportButton.disabled = false;
    }
}

function currentRiskRankingFilters(includePage = true) {
    const query = new URLSearchParams();

    if (includePage) {
        query.set("page", String(riskRankingPage));
        query.set("size", String(PAGE_SIZE));
    }

    if (elements.riskRankingEnvironment.value) {
        query.set("environment", elements.riskRankingEnvironment.value);
    }

    if (elements.riskRankingCriticality.value) {
        query.set("criticality", elements.riskRankingCriticality.value);
    }

    return query;
}

function renderRiskRanking(pageResponse) {
    const items = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    elements.riskRankingTableBody.replaceChildren();

    if (items.length === 0) {
        const row = document.createElement("tr");
        const cell = document.createElement("td");
        cell.colSpan = 9;
        cell.className = "table-empty";
        cell.textContent = "No hay activos con hallazgos abiertos para estos filtros.";
        row.append(cell);
        elements.riskRankingTableBody.append(row);
    } else {
        items.forEach((item) => {
            if (item?.assetId) {
                assetsById.set(item.assetId, {
                    id: item.assetId,
                    name: item.assetName,
                    identifier: item.assetIdentifier
                });
            }

            const row = document.createElement("tr");
            row.className = "risk-ranking-row";

            const position = createTextCell("#" + item.position, "risk-ranking-position");
            const assetCell = document.createElement("td");
            const assetName = document.createElement("strong");
            assetName.className = "asset-name";
            assetName.textContent = item.assetName || "Sin nombre";
            const identifier = document.createElement("div");
            identifier.className = "asset-identifier muted";
            identifier.textContent = item.assetIdentifier || "Sin identificador";
            assetCell.append(assetName, identifier);

            const criticalityCell = document.createElement("td");
            criticalityCell.append(
                createBadge(item.criticality, assetCriticalityLabels, "")
            );

            const findingsButton = document.createElement("button");
            findingsButton.type = "button";
            findingsButton.className = "button button-quiet risk-ranking-count";
            findingsButton.dataset.riskAction = "findings";
            findingsButton.dataset.assetId = String(item.assetId || "");
            findingsButton.textContent = formatNumber(item.openFindingCount);
            findingsButton.disabled = !item.assetId || Number(item.openFindingCount) === 0;
            findingsButton.setAttribute(
                "aria-label",
                "Ver " + formatNumber(item.openFindingCount)
                    + " hallazgos abiertos de " + (item.assetName || "este activo")
            );

            const openCountCell = document.createElement("td");
            openCountCell.append(findingsButton);

            const criticalCountCell = createTextCell(formatNumber(item.criticalFindingCount));
            criticalCountCell.className = "risk-count-critical";
            const highCountCell = createTextCell(formatNumber(item.highFindingCount));
            const mediumCountCell = createTextCell(formatNumber(item.mediumFindingCount));
            const lowCountCell = createTextCell(formatNumber(item.lowFindingCount));

            const actionCell = document.createElement("td");
            const viewButton = document.createElement("button");
            viewButton.type = "button";
            viewButton.className = "button button-quiet asset-action-button";
            viewButton.dataset.riskAction = "findings";
            viewButton.dataset.assetId = String(item.assetId || "");
            viewButton.disabled = !item.assetId;
            viewButton.textContent = "Ver";
            viewButton.setAttribute(
                "aria-label",
                "Ver hallazgos asociados a " + (item.assetName || "este activo")
            );
            actionCell.append(viewButton);

            row.append(
                position,
                assetCell,
                criticalityCell,
                openCountCell,
                criticalCountCell,
                highCountCell,
                mediumCountCell,
                lowCountCell,
                actionCell
            );
            elements.riskRankingTableBody.append(row);
        });
    }

    riskRankingPage = Number(pageResponse.page) || 0;
    riskRankingTotalPages = Number(pageResponse.totalPages) || 0;
    elements.riskRankingPageLabel.textContent =
        "Página " + (riskRankingPage + 1) + " de "
        + Math.max(1, riskRankingTotalPages) + " · "
        + formatNumber(pageResponse.totalElements) + " activos";
    elements.riskRankingPreviousPage.disabled = riskRankingPage <= 0;
    elements.riskRankingNextPage.disabled =
        riskRankingTotalPages === 0 || riskRankingPage + 1 >= riskRankingTotalPages;
    elements.riskRankingMessage.textContent = "";
    elements.riskRankingMessage.classList.remove("error");
}

async function loadAssetRiskRanking() {
    const requestSequence = ++riskRankingRequestSequence;
    const query = currentRiskRankingFilters();

    elements.riskRankingExportButton.disabled = true;
    elements.riskRankingPreviousPage.disabled = true;
    elements.riskRankingNextPage.disabled = true;

    const loadingRow = document.createElement("tr");
    const loadingCell = document.createElement("td");
    loadingCell.colSpan = 9;
    loadingCell.className = "table-empty";
    loadingCell.textContent = "Calculando ranking…";
    loadingRow.append(loadingCell);
    elements.riskRankingTableBody.replaceChildren(loadingRow);
    elements.riskRankingMessage.textContent = "";

    try {
        const response = await apiGet("/api/v1/assets/risk-ranking?" + query);

        if (requestSequence !== riskRankingRequestSequence) {
            return;
        }

        renderRiskRanking(response);
    } catch (error) {
        if (requestSequence === riskRankingRequestSequence) {
            const errorRow = document.createElement("tr");
            const errorCell = document.createElement("td");
            errorCell.colSpan = 9;
            errorCell.className = "table-empty";
            errorCell.textContent = "No se pudo cargar el ranking de riesgo.";
            errorRow.append(errorCell);
            elements.riskRankingTableBody.replaceChildren(errorRow);
            elements.riskRankingPageLabel.textContent = "Página 1 de 1";
            riskRankingPage = 0;
            riskRankingTotalPages = 0;
            setMessage(
                elements.riskRankingMessage,
                error.message || "No se pudo cargar el ranking de riesgo.",
                true
            );
        }
    } finally {
        if (requestSequence === riskRankingRequestSequence) {
            elements.riskRankingExportButton.disabled = false;
            elements.riskRankingPreviousPage.disabled = riskRankingPage <= 0;
            elements.riskRankingNextPage.disabled =
                riskRankingTotalPages === 0 || riskRankingPage + 1 >= riskRankingTotalPages;
        }
    }
}

async function exportAssetRiskRanking() {
    const query = currentRiskRankingFilters(false);
    const path = "/api/v1/assets/risk-ranking/export?" + query;

    elements.riskRankingExportButton.disabled = true;
    setMessage(elements.riskRankingMessage, "Preparando el CSV…");

    try {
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
                Accept: "text/csv",
                Authorization: "Bearer " + accessToken
            }
        });

        if (response.status === 401) {
            clearLocalSession();
            throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
        }

        if (response.status === 403) {
            throw new Error("Tu usuario no tiene permisos para exportar este recurso.");
        }

        if (response.status === 429) {
            const retryAfter = response.headers.get("Retry-After");
            throw new Error(
                retryAfter
                    ? "Se ha alcanzado el límite de peticiones. Espera "
                        + retryAfter + " segundos."
                    : "Se ha alcanzado el límite de peticiones. Inténtalo más tarde."
            );
        }

        if (!response.ok) {
            let responseBody = null;
            try {
                responseBody = await response.json();
            } catch {
                responseBody = null;
            }
            throw new Error(
                responseBody?.message || "La API respondió con HTTP " + response.status + "."
            );
        }

        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = objectUrl;
        link.download = "securefindings-asset-risk-ranking.csv";
        link.hidden = true;
        document.body.append(link);
        link.click();
        link.remove();
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        setMessage(elements.riskRankingMessage, "CSV descargado.");
    } catch (error) {
        setMessage(
            elements.riskRankingMessage,
            error.message || "No se pudo exportar el ranking.",
            true
        );
    } finally {
        elements.riskRankingExportButton.disabled = false;
    }
}

function openCreateAssetDialog() {
    if (!hasRealmRole("ADMIN")) {
        return;
    }

    currentEditingAssetId = null;
    elements.assetForm.reset();
    elements.assetDialogEyebrow.textContent = "INVENTARIO";
    elements.assetDialogHeading.textContent = "Crear activo";
    elements.assetFormSubmit.textContent = "Crear activo";
    elements.assetStatusField.hidden = true;
    elements.assetStatus.value = "ACTIVE";
    elements.assetFormMessage.textContent = "";
    elements.assetFormMessage.classList.remove("error");
    elements.assetFormSubmit.disabled = false;
    elements.assetFormCancel.disabled = false;
    elements.assetDialog.showModal();
    elements.assetName.focus();
}

async function openEditAssetDialog(assetId) {
    if (!hasRealmRole("ADMIN") || !assetId) {
        return;
    }

    currentEditingAssetId = assetId;
    elements.assetForm.reset();
    elements.assetDialogEyebrow.textContent = "EDICIÓN";
    elements.assetDialogHeading.textContent = "Editar activo";
    elements.assetFormSubmit.textContent = "Guardar cambios";
    elements.assetStatusField.hidden = false;
    elements.assetFormMessage.textContent = "Cargando activo…";
    elements.assetFormMessage.classList.remove("error");
    elements.assetFormSubmit.disabled = true;
    elements.assetFormCancel.disabled = true;
    elements.assetDialog.showModal();

    try {
        const asset = await apiGet(`/api/v1/assets/${encodeURIComponent(assetId)}`);
        if (currentEditingAssetId !== assetId) {
            return;
        }

        elements.assetName.value = asset.name || "";
        elements.assetIdentifier.value = asset.identifier || "";
        elements.assetType.value = asset.type || "OTHER";
        elements.assetEnvironment.value = asset.environment || "OTHER";
        elements.assetCriticality.value = asset.criticality || "MEDIUM";
        elements.assetStatus.value = asset.status || "ACTIVE";
        elements.assetFormMessage.textContent = "";
        elements.assetName.focus();
    } catch (error) {
        setMessage(
            elements.assetFormMessage,
            error.message || "No se pudo cargar el activo.",
            true
        );
    } finally {
        if (currentEditingAssetId === assetId) {
            elements.assetFormSubmit.disabled = false;
            elements.assetFormCancel.disabled = false;
        }
    }
}

async function submitAssetForm(event) {
    event.preventDefault();

    if (!hasRealmRole("ADMIN")) {
        setMessage(elements.assetFormMessage, "Solo ADMIN puede modificar activos.", true);
        return;
    }

    const editingAssetId = currentEditingAssetId;
    const request = {
        name: elements.assetName.value.trim(),
        identifier: elements.assetIdentifier.value.trim(),
        type: elements.assetType.value,
        environment: elements.assetEnvironment.value,
        criticality: elements.assetCriticality.value
    };

    if (editingAssetId) {
        request.status = elements.assetStatus.value;
    }

    elements.assetFormSubmit.disabled = true;
    elements.assetFormCancel.disabled = true;
    setMessage(elements.assetFormMessage, "Guardando activo…");

    try {
        const savedAsset = editingAssetId
            ? await apiPatch(`/api/v1/assets/${encodeURIComponent(editingAssetId)}`, request)
            : await apiPost("/api/v1/assets", request);

        if (!savedAsset?.id) {
            throw new Error("La API respondió sin devolver el identificador del activo.");
        }

        assetsById.set(savedAsset.id, savedAsset);
        populateFindingTrendAssets();
        populateOverdueAssetFilter();
        populateDueSoonAssetFilter();
        currentEditingAssetId = null;
        elements.assetDialog.close();

        if (!editingAssetId) {
            elements.assetsFiltersForm.reset();
            assetsCurrentPage = 0;
        }

        await Promise.all([loadAssets(), loadAssetRiskRanking()]);
        setMessage(
            elements.assetsMessage,
            editingAssetId ? "Activo actualizado." : "Activo creado."
        );
    } catch (error) {
        setMessage(
            elements.assetFormMessage,
            error.message || "No se pudo guardar el activo.",
            true
        );
    } finally {
        elements.assetFormSubmit.disabled = false;
        elements.assetFormCancel.disabled = false;
    }
}

async function showFindingsForAsset(assetId) {
    if (!assetId) {
        return;
    }

    findingAssetFilterId = assetId;
    const asset = assetsById.get(assetId);
    elements.findingAssetFilterName.textContent = asset?.name || asset?.identifier || assetId;
    elements.findingAssetFilter.hidden = false;
    elements.searchInput.value = "";
    elements.severityFilter.value = "";
    elements.statusFilter.value = "";
    elements.createdFromFilter.value = "";
    elements.createdToFilter.value = "";
    elements.dueAtFromFilter.value = "";
    elements.dueAtToFilter.value = "";
    elements.findingsSortBy.value = "createdAt";
    elements.findingsSortDirection.value = "DESC";
    currentPage = 0;

    const findingsLink = document.querySelector('.navigation-link[href="#hallazgos"]');
    findingsLink?.click();

    try {
        await loadFindings();
        setPageMessage("");
    } catch (error) {
        setPageMessage(error.message || "No se pudieron cargar los hallazgos del activo.", true);
    }
}

async function clearAssetFindingFilter() {
    findingAssetFilterId = null;
    elements.findingAssetFilter.hidden = true;
    elements.findingAssetFilterName.textContent = "";
    currentPage = 0;

    try {
        await loadFindings();
        setPageMessage("");
    } catch (error) {
        setPageMessage(error.message || "No se pudieron cargar los hallazgos.", true);
    }
}

function renderFindings(pageResponse) {
    const findings = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    elements.findingsTableBody.replaceChildren();

    if (findings.length === 0) {
        const row = document.createElement("tr");
        const cell = document.createElement("td");
        cell.colSpan = 6;
        cell.className = "table-empty";
        cell.textContent = "No hay hallazgos que coincidan con los filtros.";
        row.append(cell);
        elements.findingsTableBody.append(row);
    } else {
        findings.forEach((finding) => {
            const row = document.createElement("tr");
            const findingId = String(finding.id || "");
            const selectionCell = document.createElement("td");
            selectionCell.className = "finding-selection-cell";
            selectionCell.hidden = !canManageBulkFindingActions();

            const selectionCheckbox = document.createElement("input");
            selectionCheckbox.type = "checkbox";
            selectionCheckbox.className = "finding-selection-checkbox";
            selectionCheckbox.dataset.selectFindingId = findingId;
            selectionCheckbox.dataset.findingStatus = String(finding.status || "");
            selectionCheckbox.dataset.findingTitle = String(finding.title || "Sin título");
            selectionCheckbox.checked = selectedFindingIds.has(findingId);
            selectionCheckbox.disabled = !findingId;
            selectionCheckbox.setAttribute(
                "aria-label",
                `Seleccionar hallazgo: ${finding.title || "Sin título"}`
            );
            selectionCell.append(selectionCheckbox);

            const titleCell = document.createElement("td");
            const openButton = document.createElement("button");
            openButton.type = "button";
            openButton.className = "finding-open-button";
            openButton.dataset.findingId = String(finding.id || "");
            openButton.disabled = !finding.id;
            openButton.setAttribute(
                "aria-label",
                `Abrir detalle del hallazgo: ${finding.title || "Sin título"}`
            );

            const title = document.createElement("span");
            title.className = "finding-title";
            title.textContent = finding.title || "Sin título";
            openButton.append(title);

            const description = document.createElement("div");
            description.className = "finding-description";
            description.textContent = finding.description || "";
            description.title = finding.description || "";

            titleCell.append(openButton, description);

            const severityCell = document.createElement("td");
            severityCell.append(
                createBadge(finding.severity, severityLabels, "")
            );

            const statusCell = document.createElement("td");
            statusCell.append(
                createBadge(finding.status, statusLabels, "")
            );

            const createdCell = createTextCell(formatDate(finding.createdAt));
            const linkedAsset = finding.assetId ? assetsById.get(finding.assetId) : null;
            const assetCell = createTextCell(
                linkedAsset?.name || (finding.assetId ? String(finding.assetId).slice(0, 8) : "Sin activo")
            );
            if (finding.assetId) {
                assetCell.title = linkedAsset?.identifier
                    ? `${linkedAsset.name} · ${linkedAsset.identifier} · ${finding.assetId}`
                    : finding.assetId;
            }

            row.append(selectionCell, titleCell, severityCell, statusCell, createdCell, assetCell);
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
    updateBulkFindingSelection();
}


function setFindingDetailView(visible) {
    overviewSections.forEach((section) => {
        if (section) {
            section.hidden = visible;
        }
    });

    elements.findingDetail.hidden = !visible;
}

function configureStatusOptions(currentStatus) {
    const availableStatuses = allowedStatusTransitions[currentStatus] || [];
    const placeholder = document.createElement("option");

    placeholder.value = "";
    placeholder.disabled = true;
    placeholder.selected = true;
    placeholder.textContent = availableStatuses.length
        ? "Selecciona un estado"
        : "No hay transiciones disponibles";

    elements.statusSelect.replaceChildren(placeholder);

    availableStatuses.forEach((status) => {
        const option = document.createElement("option");
        option.value = status;
        option.textContent = statusLabels[status] || status;
        elements.statusSelect.append(option);
    });

    elements.statusSelect.disabled = availableStatuses.length === 0;
    elements.statusReason.disabled = availableStatuses.length === 0;
    elements.statusSubmitButton.disabled = true;
    elements.statusMessage.textContent = "";
    elements.statusMessage.classList.remove("error");
}

function updateAssetLinkButton() {
    const currentAssetId = currentFinding?.assetId || "";
    elements.assetLinkSubmitButton.disabled =
        !currentFinding || elements.assetLinkSelect.value === currentAssetId;
}

function configureAssetLinkOptions(finding) {
    const noAssetOption = new Option("Sin activo asociado", "");
    const availableAssets = [...assetsById.values()]
        .filter((asset) => asset.status === "ACTIVE" || asset.id === finding.assetId)
        .sort((left, right) => left.name.localeCompare(right.name, "es"));
    const options = [noAssetOption];

    availableAssets.forEach((asset) => {
        const archivedLabel = asset.status === "ACTIVE" ? "" : " (archivado)";
        const label = asset.identifier
            ? `${asset.name} · ${asset.identifier}${archivedLabel}`
            : `${asset.name}${archivedLabel}`;
        options.push(new Option(label, asset.id));
    });

    if (finding.assetId && !assetsById.has(finding.assetId)) {
        options.push(new Option(`Activo actual · ${finding.assetId}`, finding.assetId));
    }

    elements.assetLinkSelect.replaceChildren(...options);
    elements.assetLinkSelect.value = finding.assetId || "";
    elements.assetLinkSelect.disabled = false;
    elements.assetLinkMessage.textContent = "";
    elements.assetLinkMessage.classList.remove("error");
    updateAssetLinkButton();
}

async function submitFindingAssetChange(event) {
    event.preventDefault();

    const findingId = selectedFindingId;
    const assetId = elements.assetLinkSelect.value || null;
    const currentAssetId = currentFinding?.assetId || null;

    if (!findingId || !currentFinding || assetId === currentAssetId) {
        return;
    }

    elements.assetLinkSelect.disabled = true;
    elements.assetLinkSubmitButton.disabled = true;
    elements.detailBackButton.disabled = true;
    setMessage(elements.assetLinkMessage, "Actualizando activo asociado…");

    try {
        const path = `/api/v1/findings/${encodeURIComponent(findingId)}/asset`;
        if (assetId) {
            await apiPatch(path, { assetId });
        } else {
            await apiDelete(path);
        }

        findingListNeedsRefresh = true;
        await openFindingDetail(findingId);
        setMessage(
            elements.assetLinkMessage,
            assetId
                ? "Activo asociado y cambio registrado en la auditoría."
                : "Activo desvinculado y cambio registrado en la auditoría."
        );
    } catch (error) {
        setMessage(
            elements.assetLinkMessage,
            error.message || "No se pudo actualizar el activo asociado.",
            true
        );
    } finally {
        elements.detailBackButton.disabled = false;
        if (selectedFindingId === findingId) {
            elements.assetLinkSelect.disabled = false;
            updateAssetLinkButton();
        }
    }
}

async function submitFindingStatus(event) {
    event.preventDefault();

    const findingId = selectedFindingId;
    const status = elements.statusSelect.value;
    const reason = elements.statusReason.value.trim();
    const reasonLength = Array.from(reason).length;

    if (!findingId || !status) {
        setMessage(elements.statusMessage, "Selecciona el nuevo estado.", true);
        return;
    }

    if (reason && (reasonLength < 10 || reasonLength > 500)) {
        setMessage(
            elements.statusMessage,
            "El motivo debe tener entre 10 y 500 caracteres.",
            true
        );
        return;
    }

    elements.statusSelect.disabled = true;
    elements.statusReason.disabled = true;
    elements.statusSubmitButton.disabled = true;
    elements.detailBackButton.disabled = true;
    setMessage(elements.statusMessage, "Actualizando estado…");

    try {
        await apiPatch(
            `/api/v1/findings/${encodeURIComponent(findingId)}/status`,
            { status, reason: reason || null }
        );

        findingListNeedsRefresh = true;
        await openFindingDetail(findingId);
        setMessage(elements.statusMessage, "Estado actualizado y registrado en la auditoría.");
    } catch (error) {
        setMessage(
            elements.statusMessage,
            error.message || "No se pudo actualizar el estado.",
            true
        );
    } finally {
        elements.detailBackButton.disabled = false;
        if (selectedFindingId === findingId) {
            elements.statusSelect.disabled = false;
            elements.statusReason.disabled = false;
            elements.statusSubmitButton.disabled = !elements.statusSelect.value;
        }
    }
}

function updateDetailPaginationControls() {
    elements.auditPreviousPage.disabled = auditCurrentPage <= 0;
    elements.auditNextPage.disabled =
        auditTotalPages === 0 || auditCurrentPage + 1 >= auditTotalPages;
    elements.auditPageLabel.textContent =
        `Página ${auditCurrentPage + 1} de ${Math.max(1, auditTotalPages)} · cronológico`;

    elements.commentsPreviousPage.disabled = commentsCurrentPage <= 0;
    elements.commentsNextPage.disabled =
        commentsTotalPages === 0 || commentsCurrentPage + 1 >= commentsTotalPages;
    elements.commentsPageLabel.textContent =
        `Página ${commentsCurrentPage + 1} de ${Math.max(1, commentsTotalPages)} · cronológico`;
}

function renderAuditPage(auditPage) {
    const auditEntries = Array.isArray(auditPage.content) ? auditPage.content : [];
    auditCurrentPage = Number(auditPage.page) || 0;
    auditTotalPages = Number(auditPage.totalPages) || 0;
    elements.auditList.replaceChildren();

    if (auditEntries.length === 0) {
        const empty = document.createElement("li");
        empty.className = "activity-empty";
        empty.textContent = "Este hallazgo todavía no tiene actividad registrada.";
        elements.auditList.append(empty);
    } else {
        auditEntries.forEach((entry) => {
            const item = document.createElement("li");
            item.className = "activity-item";

            const marker = document.createElement("span");
            marker.className = "activity-marker";
            marker.setAttribute("aria-hidden", "true");

            const content = document.createElement("div");
            content.className = "activity-content";

            const heading = document.createElement("strong");
            heading.textContent = auditActionLabels[entry.action] || entry.action || "Actividad";

            const metadata = document.createElement("p");
            metadata.className = "muted";
            const actor = entry.actor || "Sistema";
            metadata.textContent = `${actor} · ${formatDate(entry.occurredAt)}`;

            content.append(heading, metadata);

            if (entry.previousStatus || entry.newStatus) {
                const transition = document.createElement("p");
                transition.className = "activity-detail";
                const previous = statusLabels[entry.previousStatus] || entry.previousStatus || "—";
                const next = statusLabels[entry.newStatus] || entry.newStatus || "—";
                transition.textContent = `Estado: ${previous} → ${next}`;
                content.append(transition);
            }

            if (entry.previousSeverity || entry.newSeverity) {
                const transition = document.createElement("p");
                transition.className = "activity-detail";
                const previous = severityLabels[entry.previousSeverity]
                    || entry.previousSeverity
                    || "—";
                const next = severityLabels[entry.newSeverity]
                    || entry.newSeverity
                    || "—";
                transition.textContent = `Severidad: ${previous} → ${next}`;
                content.append(transition);
            }

            if (entry.previousDueAt || entry.newDueAt) {
                const transition = document.createElement("p");
                transition.className = "activity-detail";
                const previous = entry.previousDueAt
                    ? formatDate(entry.previousDueAt)
                    : "Sin fecha";
                const next = entry.newDueAt
                    ? formatDate(entry.newDueAt)
                    : "Sin fecha";
                transition.textContent = `Fecha límite: ${previous} → ${next}`;
                content.append(transition);
            }

            if (entry.previousAssetId || entry.newAssetId) {
                const transition = document.createElement("p");
                transition.className = "activity-detail";
                const previous = entry.previousAssetId || "Sin activo";
                const next = entry.newAssetId || "Sin activo";
                transition.textContent = `Activo asociado: ${previous} → ${next}`;
                content.append(transition);
            }

            if (entry.reason) {
                const reason = document.createElement("p");
                reason.className = "activity-detail";
                reason.textContent = `Motivo: ${entry.reason}`;
                content.append(reason);
            }

            item.append(marker, content);
            elements.auditList.append(item);
        });
    }

    updateDetailPaginationControls();
}

function renderCommentsPage(commentsPage) {
    const comments = Array.isArray(commentsPage.content) ? commentsPage.content : [];
    commentsCurrentPage = Number(commentsPage.page) || 0;
    commentsTotalPages = Number(commentsPage.totalPages) || 0;
    const actor = currentActorUsername();
    const isAdmin = hasRealmRole("ADMIN");

    const totalComments = Number(commentsPage.totalElements) || 0;
    elements.commentsCount.textContent =
        `${formatNumber(totalComments)} ${totalComments === 1 ? "comentario" : "comentarios"}`;
    elements.commentsList.replaceChildren();

    if (comments.length === 0) {
        const empty = document.createElement("p");
        empty.className = "comments-empty muted";
        empty.textContent = "Todavía no hay comentarios para este hallazgo.";
        elements.commentsList.append(empty);
    } else {
        comments.forEach((comment) => {
            const item = document.createElement("article");
            item.className = "comment-item";

            const heading = document.createElement("div");
            heading.className = "comment-item-heading";

            const author = document.createElement("strong");
            author.textContent = comment.author || "Usuario";

            const createdAt = document.createElement("time");
            createdAt.className = "muted";
            createdAt.textContent = formatDate(comment.createdAt);
            if (comment.createdAt) {
                createdAt.dateTime = comment.createdAt;
            }

            heading.append(author, createdAt);

            const content = document.createElement("p");
            content.className = "comment-text";
            content.textContent = comment.content || "";

            item.append(heading, content);

            if (comment.updatedAt && comment.updatedAt !== comment.createdAt) {
                const updated = document.createElement("span");
                updated.className = "comment-edited muted";
                updated.textContent = `Editado: ${formatDate(comment.updatedAt)}`;
                item.append(updated);
            }

            const actions = document.createElement("div");
            actions.className = "comment-item-actions";
            const canEdit = isAdmin || !actor || comment.author === actor;

            if (canEdit) {
                const editButton = document.createElement("button");
                editButton.type = "button";
                editButton.className = "button button-quiet comment-action-button";
                editButton.textContent = "Editar";
                editButton.addEventListener("click", () => {
                    startCommentEdit(comment, item, content, actions);
                });
                actions.append(editButton);
            }

            if (comment.updatedAt && comment.updatedAt !== comment.createdAt) {
                const historyButton = document.createElement("button");
                historyButton.type = "button";
                historyButton.className = "button button-quiet comment-action-button";
                historyButton.textContent = "Ver historial";
                historyButton.addEventListener("click", () => openCommentHistory(comment));
                actions.append(historyButton);
            }

            if (actions.childElementCount > 0) {
                item.append(actions);
            }

            elements.commentsList.append(item);
        });
    }

    updateDetailPaginationControls();
}

function startCommentEdit(comment, item, contentElement, actionsElement) {
    const findingId = selectedFindingId;
    if (!findingId || !comment?.id || item.querySelector(".comment-edit-form")) {
        return;
    }

    const form = document.createElement("form");
    form.className = "comment-edit-form";
    const label = document.createElement("label");
    const textarea = document.createElement("textarea");
    textarea.id = `comment-edit-${comment.id}`;
    textarea.name = "content";
    textarea.rows = 5;
    textarea.maxLength = 5000;
    textarea.required = true;
    textarea.value = comment.content || "";
    textarea.setAttribute("aria-label", "Editar comentario");
    label.htmlFor = textarea.id;
    label.textContent = "Editar comentario";

    const message = document.createElement("p");
    message.className = "message comment-edit-message";
    message.setAttribute("role", "status");
    message.setAttribute("aria-live", "polite");

    const formActions = document.createElement("div");
    formActions.className = "comment-edit-actions";
    const cancelButton = document.createElement("button");
    cancelButton.type = "button";
    cancelButton.className = "button button-secondary";
    cancelButton.textContent = "Cancelar";
    const saveButton = document.createElement("button");
    saveButton.type = "submit";
    saveButton.className = "button button-primary";
    saveButton.textContent = "Guardar edición";
    formActions.append(cancelButton, saveButton);
    form.append(label, textarea, message, formActions);
    item.append(form);
    contentElement.hidden = true;
    actionsElement.hidden = true;

    cancelButton.addEventListener("click", () => {
        form.remove();
        contentElement.hidden = false;
        actionsElement.hidden = false;
    });
    form.addEventListener("submit", (event) => {
        submitCommentEdit(
            event,
            findingId,
            comment,
            textarea,
            form,
            saveButton,
            cancelButton,
            message
        );
    });
    textarea.focus();
}

async function submitCommentEdit(
    event,
    findingId,
    comment,
    textarea,
    form,
    saveButton,
    cancelButton,
    message
) {
    event.preventDefault();
    const content = textarea.value.trim();

    if (!content) {
        setMessage(message, "El comentario no puede estar vacío.", true);
        return;
    }
    if (content === String(comment.content || "").trim()) {
        setMessage(message, "No hay cambios para guardar.");
        return;
    }
    if (selectedFindingId !== findingId) {
        setMessage(message, "El hallazgo ya no está abierto.", true);
        return;
    }

    saveButton.disabled = true;
    cancelButton.disabled = true;
    setMessage(message, "Guardando edición…");

    try {
        await apiPut(
            `/api/v1/findings/${encodeURIComponent(findingId)}/comments/${encodeURIComponent(comment.id)}`,
            { content }
        );
        if (selectedFindingId !== findingId) {
            return;
        }

        await openFindingDetail(findingId);
        setMessage(elements.commentMessage, "Comentario editado correctamente.");
    } catch (error) {
        if (selectedFindingId === findingId) {
            setMessage(
                message,
                error.message || "No se pudo editar el comentario.",
                true
            );
        }
    } finally {
        if (form.isConnected) {
            saveButton.disabled = false;
            cancelButton.disabled = false;
        }
    }
}

function renderCommentHistoryPlaceholder(message) {
    const empty = document.createElement("p");
    empty.className = "comment-history-empty muted";
    empty.textContent = message;
    elements.commentHistoryList.replaceChildren(empty);
}

function renderCommentHistoryPage(pageResponse) {
    const revisions = Array.isArray(pageResponse.content) ? pageResponse.content : [];
    commentHistoryCurrentPage = Number(pageResponse.page) || 0;
    commentHistoryTotalPages = Number(pageResponse.totalPages) || 0;
    elements.commentHistoryList.replaceChildren();

    if (revisions.length === 0) {
        renderCommentHistoryPlaceholder("Este comentario todavía no tiene revisiones.");
    } else {
        revisions.forEach((revision) => {
            const item = document.createElement("article");
            item.className = "comment-history-revision";

            const heading = document.createElement("div");
            heading.className = "comment-history-revision-heading";
            const editor = document.createElement("strong");
            editor.textContent = revision.editor || "Usuario";
            const editedAt = document.createElement("time");
            editedAt.className = "muted";
            editedAt.textContent = formatDate(revision.editedAt);
            if (revision.editedAt) {
                editedAt.dateTime = revision.editedAt;
            }
            heading.append(editor, editedAt);
            item.append(heading);

            if (revision.requestId) {
                const requestId = document.createElement("p");
                requestId.className = "comment-history-request-id muted";
                requestId.textContent = `ID de petición: ${revision.requestId}`;
                item.append(requestId);
            }

            const details = document.createElement("details");
            details.className = "comment-history-change-details";
            const summary = document.createElement("summary");
            summary.textContent = "Ver contenido anterior y nuevo";
            const contents = document.createElement("div");
            contents.className = "comment-history-content-grid";

            const previous = document.createElement("div");
            previous.className = "comment-history-content-block";
            const previousLabel = document.createElement("strong");
            previousLabel.textContent = "Antes";
            const previousContent = document.createElement("p");
            previousContent.textContent = revision.previousContent || "";
            previous.append(previousLabel, previousContent);

            const next = document.createElement("div");
            next.className = "comment-history-content-block";
            const nextLabel = document.createElement("strong");
            nextLabel.textContent = "Después";
            const nextContent = document.createElement("p");
            nextContent.textContent = revision.newContent || "";
            next.append(nextLabel, nextContent);

            contents.append(previous, next);
            details.append(summary, contents);
            item.append(details);
            elements.commentHistoryList.append(item);
        });
    }

    elements.commentHistoryPageLabel.textContent =
        `Página ${commentHistoryCurrentPage + 1} de ${Math.max(1, commentHistoryTotalPages)} · `
        + `${formatNumber(pageResponse.totalElements)} ediciones`;
    elements.commentHistoryPreviousPage.disabled = commentHistoryCurrentPage <= 0;
    elements.commentHistoryNextPage.disabled = commentHistoryTotalPages === 0
        || commentHistoryCurrentPage + 1 >= commentHistoryTotalPages;
    elements.commentHistoryExportButton.disabled = Number(pageResponse.totalElements) === 0;
    setMessage(elements.commentHistoryMessage, "");
}

async function loadCommentHistory() {
    const findingId = commentHistoryFindingId;
    const commentId = commentHistoryCommentId;
    if (!findingId || !commentId) {
        return;
    }

    const requestSequence = ++commentHistoryRequestSequence;
    renderCommentHistoryPlaceholder("Cargando revisiones…");
    elements.commentHistoryExportButton.disabled = true;
    elements.commentHistoryPreviousPage.disabled = true;
    elements.commentHistoryNextPage.disabled = true;
    setMessage(elements.commentHistoryMessage, "");

    const path = `/api/v1/findings/${encodeURIComponent(findingId)}/comments/${encodeURIComponent(commentId)}/history?page=${commentHistoryCurrentPage}&size=${COMMENT_HISTORY_PAGE_SIZE}`;
    try {
        const pageResponse = await apiGet(path);
        if (requestSequence !== commentHistoryRequestSequence
            || commentHistoryFindingId !== findingId
            || commentHistoryCommentId !== commentId) {
            return;
        }
        renderCommentHistoryPage(pageResponse);
    } catch (error) {
        if (requestSequence === commentHistoryRequestSequence) {
            renderCommentHistoryPlaceholder("No se pudo cargar el historial del comentario.");
            commentHistoryCurrentPage = 0;
            commentHistoryTotalPages = 0;
            elements.commentHistoryPageLabel.textContent = "Página 1 de 1";
            setMessage(
                elements.commentHistoryMessage,
                error.message || "No se pudo cargar el historial del comentario.",
                true
            );
        }
    } finally {
        if (requestSequence === commentHistoryRequestSequence) {
            elements.commentHistoryExportButton.disabled = commentHistoryTotalPages === 0;
            elements.commentHistoryPreviousPage.disabled = commentHistoryCurrentPage <= 0;
            elements.commentHistoryNextPage.disabled = commentHistoryTotalPages === 0
                || commentHistoryCurrentPage + 1 >= commentHistoryTotalPages;
        }
    }
}

function openCommentHistory(comment) {
    const findingId = selectedFindingId;
    if (!findingId || !comment?.id) {
        return;
    }

    commentHistoryFindingId = findingId;
    commentHistoryCommentId = String(comment.id);
    commentHistoryCurrentPage = 0;
    commentHistoryTotalPages = 0;
    elements.commentHistoryCaption.textContent =
        `Comentario de ${comment.author || "Usuario"}. Última edición ${formatDate(comment.updatedAt)}.`;
    elements.commentHistoryPageLabel.textContent = "Página 1 de 1";
    renderCommentHistoryPlaceholder("Cargando revisiones…");
    elements.commentHistoryExportButton.disabled = true;
    elements.commentHistoryPreviousPage.disabled = true;
    elements.commentHistoryNextPage.disabled = true;
    setMessage(elements.commentHistoryMessage, "");
    if (!elements.commentHistoryDialog.open) {
        elements.commentHistoryDialog.showModal();
    }
    loadCommentHistory();
}

function closeCommentHistoryDialog() {
    commentHistoryRequestSequence += 1;
    commentHistoryFindingId = null;
    commentHistoryCommentId = null;
    commentHistoryCurrentPage = 0;
    commentHistoryTotalPages = 0;
    if (elements.commentHistoryDialog.open) {
        elements.commentHistoryDialog.close();
    }
    elements.commentHistoryCaption.textContent = "";
    elements.commentHistoryPageLabel.textContent = "Página 1 de 1";
    elements.commentHistoryExportButton.disabled = true;
    elements.commentHistoryPreviousPage.disabled = true;
    elements.commentHistoryNextPage.disabled = true;
    renderCommentHistoryPlaceholder("Abre el historial de un comentario editado.");
    setMessage(elements.commentHistoryMessage, "");
}

async function exportCommentHistory() {
    const findingId = commentHistoryFindingId;
    const commentId = commentHistoryCommentId;
    if (!findingId || !commentId) {
        return;
    }

    const requestSequence = commentHistoryRequestSequence;
    const path = `/api/v1/findings/${encodeURIComponent(findingId)}/comments/${encodeURIComponent(commentId)}/history/export`;
    elements.commentHistoryExportButton.disabled = true;
    setMessage(elements.commentHistoryMessage, "Preparando la exportación CSV…");

    try {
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
                Accept: "text/csv",
                Authorization: "Bearer " + accessToken
            }
        });

        if (response.status === 401) {
            clearLocalSession();
            throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
        }
        if (response.status === 403) {
            throw new Error("Tu usuario no tiene permisos para exportar este historial.");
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
            let responseBody = null;
            try {
                responseBody = await response.json();
            } catch {
                responseBody = null;
            }
            throw new Error(
                responseBody?.message || `La API respondió con HTTP ${response.status}.`
            );
        }

        if (requestSequence !== commentHistoryRequestSequence) {
            return;
        }
        const blob = await response.blob();
        if (requestSequence !== commentHistoryRequestSequence) {
            return;
        }
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = objectUrl;
        link.download = `comment-history-${commentId}.csv`;
        link.hidden = true;
        document.body.append(link);
        link.click();
        link.remove();
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        setMessage(elements.commentHistoryMessage, "CSV del historial descargado.");
    } catch (error) {
        if (requestSequence === commentHistoryRequestSequence) {
            setMessage(
                elements.commentHistoryMessage,
                error.message || "No se pudo exportar el historial del comentario.",
                true
            );
        }
    } finally {
        if (requestSequence === commentHistoryRequestSequence) {
            elements.commentHistoryExportButton.disabled = false;
        }
    }
}

function renderFindingDetail(finding, auditPage, commentsPage) {
    currentFinding = finding;
    elements.editFindingButton.disabled = false;
    elements.detailTitle.textContent = finding.title || "Sin título";
    elements.detailDescription.textContent = finding.description || "Sin descripción.";
    elements.detailCreatedAt.textContent = formatDate(finding.createdAt);
    elements.detailUpdatedAt.textContent = formatDate(finding.updatedAt);
    elements.detailDueAt.textContent = formatDate(finding.dueAt);
    const linkedAsset = finding.assetId ? assetsById.get(finding.assetId) : null;
    elements.detailAssetId.textContent = linkedAsset
        ? `${linkedAsset.name} · ${linkedAsset.identifier}`
        : finding.assetId || "Sin activo asociado";
    elements.detailAssetId.title = finding.assetId || "";

    elements.detailBadges.replaceChildren(
        createBadge(finding.severity, severityLabels, ""),
        createBadge(finding.status, statusLabels, "")
    );
    configureStatusOptions(finding.status);
    configureAssetLinkOptions(finding);

    renderAuditPage(auditPage);
    renderCommentsPage(commentsPage);
}

async function openFindingDetail(findingId) {
    if (!findingId) {
        return;
    }

    closeCommentHistoryDialog();
    selectedFindingId = findingId;
    currentFinding = null;
    auditCurrentPage = 0;
    auditTotalPages = 0;
    commentsCurrentPage = 0;
    commentsTotalPages = 0;

    setFindingDetailView(true);
    elements.detailTitle.textContent = "Cargando hallazgo…";
    elements.editFindingButton.disabled = true;
    elements.detailDescription.textContent = "";
    elements.detailCreatedAt.textContent = "—";
    elements.detailUpdatedAt.textContent = "—";
    elements.detailDueAt.textContent = "—";
    elements.detailAssetId.textContent = "—";
    elements.assetLinkSelect.replaceChildren(new Option("Cargando activos…", ""));
    elements.assetLinkSelect.disabled = true;
    elements.assetLinkSubmitButton.disabled = true;
    elements.assetLinkMessage.textContent = "";
    elements.detailBadges.replaceChildren();
    elements.detailMessage.textContent = "";
    elements.detailMessage.classList.remove("error");
    elements.commentMessage.textContent = "";
    elements.auditList.replaceChildren();
    elements.commentsList.replaceChildren();
    elements.commentsCount.textContent = "Cargando comentarios…";
    elements.statusSelect.replaceChildren();
    elements.statusSelect.disabled = true;
    elements.statusReason.value = "";
    elements.statusReason.disabled = true;
    elements.statusMessage.textContent = "";
    elements.statusSubmitButton.disabled = true;
    elements.detailBackButton.disabled = false;
    updateDetailPaginationControls();

    const basePath = `/api/v1/findings/${encodeURIComponent(findingId)}`;

    try {
        const [finding, firstAuditPage, firstCommentsPage] = await Promise.all([
            apiGet(basePath),
            apiGet(`${basePath}/audit?page=0&size=${DETAIL_PAGE_SIZE}`),
            apiGet(`${basePath}/comments?page=0&size=${DETAIL_PAGE_SIZE}`)
        ]);

        const auditLastPage = Math.max(0, (Number(firstAuditPage.totalPages) || 1) - 1);
        const commentsLastPage = Math.max(0, (Number(firstCommentsPage.totalPages) || 1) - 1);

        const [auditPage, commentsPage] = await Promise.all([
            auditLastPage === 0
                ? Promise.resolve(firstAuditPage)
                : apiGet(`${basePath}/audit?page=${auditLastPage}&size=${DETAIL_PAGE_SIZE}`),
            commentsLastPage === 0
                ? Promise.resolve(firstCommentsPage)
                : apiGet(`${basePath}/comments?page=${commentsLastPage}&size=${DETAIL_PAGE_SIZE}`)
        ]);

        if (selectedFindingId !== findingId) {
            return;
        }

        renderFindingDetail(finding, auditPage, commentsPage);
    } catch (error) {
        if (selectedFindingId === findingId) {
            setMessage(
                elements.detailMessage,
                error.message || "No se pudo cargar el detalle del hallazgo.",
                true
            );
        }
    }
}

async function changeDetailPage(listName, direction) {
    if (!selectedFindingId) {
        return;
    }

    const isAudit = listName === "audit";
    const currentPage = isAudit ? auditCurrentPage : commentsCurrentPage;
    const totalPages = isAudit ? auditTotalPages : commentsTotalPages;
    const nextPage = currentPage + direction;

    if (nextPage < 0 || nextPage >= totalPages) {
        return;
    }

    const findingId = selectedFindingId;
    const pageUrl = `/api/v1/findings/${encodeURIComponent(findingId)}/${isAudit ? "audit" : "comments"}?page=${nextPage}&size=${DETAIL_PAGE_SIZE}`;
    const previousButton = isAudit ? elements.auditPreviousPage : elements.commentsPreviousPage;
    const nextButton = isAudit ? elements.auditNextPage : elements.commentsNextPage;

    previousButton.disabled = true;
    nextButton.disabled = true;
    elements.detailMessage.textContent = "";
    elements.detailMessage.classList.remove("error");

    try {
        const pageResponse = await apiGet(pageUrl);

        if (selectedFindingId !== findingId) {
            return;
        }

        if (isAudit) {
            renderAuditPage(pageResponse);
        } else {
            renderCommentsPage(pageResponse);
        }
    } catch (error) {
        if (selectedFindingId === findingId) {
            setMessage(
                elements.detailMessage,
                error.message || "No se pudo cambiar de página.",
                true
            );
        }
    } finally {
        if (selectedFindingId === findingId) {
            updateDetailPaginationControls();
        }
    }
}

function closeFindingDetail() {
    const shouldRefreshOverview = findingListNeedsRefresh;
    findingListNeedsRefresh = false;
    closeCommentHistoryDialog();
    selectedFindingId = null;
    currentFinding = null;
    elements.detailMessage.textContent = "";
    elements.commentMessage.textContent = "";
    elements.statusMessage.textContent = "";
    elements.assetLinkMessage.textContent = "";
    setFindingDetailView(false);

    if (shouldRefreshOverview) {
        loadDashboard();
    }
}

async function submitFindingComment(event) {
    event.preventDefault();

    const findingId = selectedFindingId;
    const content = elements.commentInput.value.trim();

    if (!findingId || !content) {
        setMessage(elements.commentMessage, "Escribe un comentario antes de publicarlo.", true);
        return;
    }

    elements.commentSubmitButton.disabled = true;
    setMessage(elements.commentMessage, "Publicando comentario…");

    try {
        await apiPost(
            `/api/v1/findings/${encodeURIComponent(findingId)}/comments`,
            { content }
        );

        elements.commentInput.value = "";
        await openFindingDetail(findingId);
        setMessage(elements.commentMessage, "Comentario publicado correctamente.");
    } catch (error) {
        setMessage(
            elements.commentMessage,
            error.message || "No se pudo publicar el comentario.",
            true
        );
    } finally {
        elements.commentSubmitButton.disabled = false;
    }
}

function currentFindingFilters(includeListParameters = true) {
    const query = new URLSearchParams();
    if (includeListParameters) {
        query.set("page", String(currentPage));
        query.set("size", String(PAGE_SIZE));
    }
    query.set("sortBy", elements.findingsSortBy.value || "createdAt");
    query.set("direction", elements.findingsSortDirection.value || "DESC");

    const searchTerm = elements.searchInput.value.trim();
    const severity = elements.severityFilter.value;
    const status = elements.statusFilter.value;
    const createdFromValue = elements.createdFromFilter.value;
    const createdToValue = elements.createdToFilter.value;
    const dueAtFromValue = elements.dueAtFromFilter.value;
    const dueAtToValue = elements.dueAtToFilter.value;
    const createdFrom = createdFromValue ? new Date(createdFromValue) : null;
    const createdTo = createdToValue ? new Date(createdToValue) : null;
    const dueAtFrom = dueAtFromValue ? new Date(dueAtFromValue) : null;
    const dueAtTo = dueAtToValue ? new Date(dueAtToValue) : null;

    if (createdFrom && Number.isNaN(createdFrom.getTime())) {
        throw new Error("La fecha inicial de creación no es válida.");
    }
    if (createdTo && Number.isNaN(createdTo.getTime())) {
        throw new Error("La fecha final de creación no es válida.");
    }
    if (createdFrom && createdTo && createdFrom > createdTo) {
        throw new Error("La fecha inicial debe ser anterior o igual a la fecha final.");
    }
    if (dueAtFrom && Number.isNaN(dueAtFrom.getTime())) {
        throw new Error("La fecha límite inicial no es válida.");
    }
    if (dueAtTo && Number.isNaN(dueAtTo.getTime())) {
        throw new Error("La fecha límite final no es válida.");
    }
    if (dueAtFrom && dueAtTo && dueAtFrom > dueAtTo) {
        throw new Error("La fecha límite inicial debe ser anterior o igual a la final.");
    }

    if (searchTerm) {
        query.set("q", searchTerm);
    }

    if (severity) {
        query.set("severity", severity);
    }

    if (status) {
        query.set("status", status);
    }

    if (createdFrom) {
        query.set("createdFrom", createdFrom.toISOString());
    }

    if (createdTo) {
        query.set("createdTo", createdTo.toISOString());
    }

    if (dueAtFrom) {
        query.set("dueAtFrom", dueAtFrom.toISOString());
    }

    if (dueAtTo) {
        query.set("dueAtTo", dueAtTo.toISOString());
    }

    if (findingAssetFilterId) {
        query.set("assetId", findingAssetFilterId);
    }

    return query;
}

async function loadFindings() {
    elements.findingsTableBody.replaceChildren();

    const row = document.createElement("tr");
    const cell = document.createElement("td");
    cell.colSpan = 6;
    cell.className = "table-empty";
    cell.textContent = "Cargando hallazgos…";
    row.append(cell);
    elements.findingsTableBody.append(row);

    const query = currentFindingFilters();
    const response = await apiGet(`/api/v1/findings?${query}`);
    renderFindings(response);
}

async function exportFindings() {
    elements.findingsExportButton.disabled = true;
    setPageMessage("Preparando la exportación CSV…");

    try {
        if (!accessToken) {
            throw new Error("La sesión ha terminado. Inicia sesión de nuevo.");
        }
        if (tokenExpiresAt > 0 && Date.now() >= tokenExpiresAt - 5000) {
            clearLocalSession();
            throw new Error("El token ha caducado. Inicia sesión de nuevo.");
        }

        const query = currentFindingFilters(false);
        const queryString = query.toString();
        const endpoint = queryString
            ? `/api/v1/findings/export?${queryString}`
            : "/api/v1/findings/export";
        const response = await fetch(endpoint, {
            method: "GET",
            cache: "no-store",
            headers: {
                Accept: "text/csv",
                Authorization: "Bearer " + accessToken
            }
        });

        if (response.status === 401) {
            clearLocalSession();
            throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
        }
        if (response.status === 403) {
            throw new Error("Tu usuario no tiene permisos para exportar hallazgos.");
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
            let responseBody = null;
            try {
                responseBody = await response.json();
            } catch {
                responseBody = null;
            }
            throw new Error(
                responseBody?.message || `La API respondió con HTTP ${response.status}.`
            );
        }

        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = objectUrl;
        link.download = "securefindings.csv";
        link.hidden = true;
        document.body.append(link);
        link.click();
        link.remove();
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        setPageMessage("CSV de hallazgos descargado.");
    } catch (error) {
        setPageMessage(error.message || "No se pudieron exportar los hallazgos.", true);
    } finally {
        elements.findingsExportButton.disabled = false;
    }
}

async function loadDueSoon(options = {}) {
    const requestSequence = ++dueSoonRequestSequence;
    const days = Number(elements.dueSoonDays.value);
    if (!Number.isInteger(days) || days < 1 || days > 90) {
        setMessage(elements.dueSoonMessage, "El periodo seleccionado no es válido.", true);
        return;
    }

    elements.dueSoonDays.disabled = true;
    elements.dueSoonRefresh.disabled = true;
    elements.dueSoonPreviousPage.disabled = true;
    elements.dueSoonNextPage.disabled = true;
    elements.dueSoonTotal.textContent = "—";
    elements.dueSoonOpen.textContent = "Abiertos: —";
    elements.dueSoonInProgress.textContent = "En curso: —";
    elements.dueSoonPageLabel.textContent = "Actualizando…";
    elements.dueSoonCaption.textContent =
        `Hallazgos abiertos o en curso con fecha límite durante los próximos ${days} días.`;
    elements.dueSoonMessage.textContent = "Cargando vencimientos…";
    elements.dueSoonMessage.classList.remove("error");
    elements.dueSoonList.replaceChildren();
    const loading = document.createElement("li");
    loading.className = "due-soon-empty";
    loading.textContent = "Consultando hallazgos próximos a vencer…";
    elements.dueSoonList.append(loading);

    const summaryQuery = new URLSearchParams({ days: String(days) });
    const listQuery = currentDueSoonFilterQuery();
    listQuery.set("days", String(days));
    listQuery.set("page", String(dueSoonPage));
    listQuery.set("size", "5");
    const summaryRequest = options?.summary
        ?? apiGet(`/api/v1/findings/due-soon/summary?${summaryQuery}`);

    try {
        const [summary, pageResponse] = await Promise.all([
            summaryRequest,
            apiGet(`/api/v1/findings/due-soon?${listQuery}`)
        ]);

        if (requestSequence !== dueSoonRequestSequence) {
            return;
        }

        renderDueSoon(summary, pageResponse, days);
    } catch (error) {
        if (requestSequence === dueSoonRequestSequence) {
            dueSoonPage = 0;
            dueSoonTotalPages = 0;
            elements.dueSoonPageLabel.textContent = "Página 1 de 1";
            const empty = document.createElement("li");
            empty.className = "due-soon-empty";
            empty.textContent = "No se pudieron cargar los vencimientos.";
            elements.dueSoonList.replaceChildren(empty);
            setMessage(
                elements.dueSoonMessage,
                error.message || "No se pudieron cargar los vencimientos.",
                true
            );
        }
    } finally {
        if (requestSequence === dueSoonRequestSequence) {
            elements.dueSoonDays.disabled = false;
            elements.dueSoonRefresh.disabled = false;
            elements.dueSoonPreviousPage.disabled = dueSoonPage <= 0;
            elements.dueSoonNextPage.disabled =
                dueSoonTotalPages === 0 || dueSoonPage + 1 >= dueSoonTotalPages;
        }
    }
}

async function loadOverdue(options = {}) {
    const requestSequence = ++overdueRequestSequence;
    elements.overdueRefreshButton.disabled = true;
    elements.overdueExportButton.disabled = true;
    elements.overduePreviousPage.disabled = true;
    elements.overdueNextPage.disabled = true;
    elements.overdueTotal.textContent = "—";
    elements.overdueStatusSummary.replaceChildren();
    elements.overdueSeveritySummary.replaceChildren();
    elements.overdueCaption.textContent = [
        "Hallazgos abiertos o en curso con fecha límite alcanzada o superada.",
        "Los filtros se aplican a la tabla y al CSV. La exportación admite hasta 1000 filas."
    ].join(" ");
    elements.overduePageLabel.textContent = "Actualizando…";
    setMessage(elements.overdueMessage, "Consultando hallazgos vencidos…");
    renderOverduePlaceholder("Cargando hallazgos vencidos…");

    try {
        const query = currentOverdueFilterQuery();
        query.set("page", String(overduePage));
        query.set("size", String(OVERDUE_PAGE_SIZE));

        const [summary, pageResponse] = await Promise.all([
            options?.summary ?? apiGet("/api/v1/findings/overdue/summary"),
            apiGet(`/api/v1/findings/overdue?${query}`)
        ]);

        if (requestSequence !== overdueRequestSequence) {
            return;
        }

        renderOverdue(summary, pageResponse);
    } catch (error) {
        if (requestSequence === overdueRequestSequence) {
            overduePage = 0;
            overdueTotalPages = 0;
            elements.overdueTotal.textContent = "—";
            elements.overdueStatusSummary.replaceChildren();
            elements.overdueSeveritySummary.replaceChildren();
            elements.overduePageLabel.textContent = "Página 1 de 1";
            renderOverduePlaceholder("No se pudieron cargar los hallazgos vencidos.");
            setMessage(
                elements.overdueMessage,
                error.message || "No se pudieron cargar los hallazgos vencidos.",
                true
            );
        }
    } finally {
        if (requestSequence === overdueRequestSequence) {
            elements.overdueRefreshButton.disabled = false;
            elements.overdueExportButton.disabled = false;
            elements.overduePreviousPage.disabled = overduePage <= 0;
            elements.overdueNextPage.disabled = overdueTotalPages === 0
                || overduePage + 1 >= overdueTotalPages;
        }
    }
}

async function exportDueSoonFindings() {
    const days = Number(elements.dueSoonDays.value);
    if (!Number.isInteger(days) || days < 1 || days > 90) {
        setMessage(elements.dueSoonMessage, "El periodo seleccionado no es válido.", true);
        return;
    }

    elements.dueSoonExportButton.disabled = true;
    setMessage(elements.dueSoonMessage, "Preparando la exportación CSV…");

    try {
        if (!accessToken) {
            throw new Error("La sesión ha terminado. Inicia sesión de nuevo.");
        }
        if (tokenExpiresAt > 0 && Date.now() >= tokenExpiresAt - 5000) {
            clearLocalSession();
            throw new Error("El token ha caducado. Inicia sesión de nuevo.");
        }

        const query = currentDueSoonFilterQuery();
        query.set("days", String(days));
        const response = await fetch(`/api/v1/findings/due-soon/export?${query}`, {
            method: "GET",
            cache: "no-store",
            headers: {
                Accept: "text/csv",
                Authorization: "Bearer " + accessToken
            }
        });

        if (response.status === 401) {
            clearLocalSession();
            throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
        }
        if (response.status === 403) {
            throw new Error("Tu usuario no tiene permisos para exportar los próximos vencimientos.");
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
            let responseBody = null;
            try {
                responseBody = await response.json();
            } catch {
                responseBody = null;
            }
            throw new Error(
                responseBody?.message || `La API respondió con HTTP ${response.status}.`
            );
        }

        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = objectUrl;
        link.download = "securefindings-due-soon-findings.csv";
        link.hidden = true;
        document.body.append(link);
        link.click();
        link.remove();
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        setMessage(elements.dueSoonMessage, "CSV de próximos vencimientos descargado.");
    } catch (error) {
        setMessage(
            elements.dueSoonMessage,
            error.message || "No se pudieron exportar los próximos vencimientos.",
            true
        );
    } finally {
        elements.dueSoonExportButton.disabled = false;
    }
}

async function exportOverdueFindings() {
    elements.overdueExportButton.disabled = true;
    setMessage(elements.overdueMessage, "Preparando la exportación CSV…");

    try {
        if (!accessToken) {
            throw new Error("La sesión ha terminado. Inicia sesión de nuevo.");
        }
        if (tokenExpiresAt > 0 && Date.now() >= tokenExpiresAt - 5000) {
            clearLocalSession();
            throw new Error("El token ha caducado. Inicia sesión de nuevo.");
        }

        const query = currentOverdueFilterQuery();
        const queryString = query.toString();
        const endpoint = queryString
            ? `/api/v1/findings/overdue/export?${queryString}`
            : "/api/v1/findings/overdue/export";
        const response = await fetch(endpoint, {
            method: "GET",
            cache: "no-store",
            headers: {
                Accept: "text/csv",
                Authorization: "Bearer " + accessToken
            }
        });

        if (response.status === 401) {
            clearLocalSession();
            throw new Error("La sesión ha caducado. Inicia sesión de nuevo.");
        }
        if (response.status === 403) {
            throw new Error("Tu usuario no tiene permisos para exportar los hallazgos vencidos.");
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
            let responseBody = null;
            try {
                responseBody = await response.json();
            } catch {
                responseBody = null;
            }
            throw new Error(
                responseBody?.message || `La API respondió con HTTP ${response.status}.`
            );
        }

        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = objectUrl;
        link.download = "securefindings-overdue-findings.csv";
        link.hidden = true;
        document.body.append(link);
        link.click();
        link.remove();
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        setMessage(elements.overdueMessage, "CSV de hallazgos vencidos descargado.");
    } catch (error) {
        setMessage(
            elements.overdueMessage,
            error.message || "No se pudieron exportar los hallazgos vencidos.",
            true
        );
    } finally {
        elements.overdueExportButton.disabled = false;
    }
}

async function loadFindingTrends() {
    const requestSequence = ++findingTrendsRequestSequence;
    let query;

    try {
        query = currentFindingTrendFilters();
    } catch (error) {
        setMessage(elements.findingTrendMessage, error.message, true);
        return;
    }

    setFindingTrendControlsDisabled(true);
    renderFindingTrendPlaceholder("Calculando la tendencia de hallazgos…");
    setMessage(elements.findingTrendMessage, "Consultando hallazgos por periodo…");

    try {
        const trend = await apiGet(`/api/v1/findings/trends?${query}`);
        if (requestSequence !== findingTrendsRequestSequence) {
            return;
        }
        if (!Array.isArray(trend.points)) {
            throw new Error("La API devolvió un formato de tendencia no válido.");
        }
        renderFindingTrend(trend);
    } catch (error) {
        if (requestSequence === findingTrendsRequestSequence) {
            renderFindingTrendPlaceholder("No se pudo cargar la tendencia de hallazgos.");
            setMessage(
                elements.findingTrendMessage,
                error.message || "No se pudo cargar la tendencia de hallazgos.",
                true
            );
        }
    } finally {
        if (requestSequence === findingTrendsRequestSequence) {
            setFindingTrendControlsDisabled(false);
        }
    }
}

async function loadDashboard() {
    setPageMessage("Cargando datos…");
    elements.refreshButton.disabled = true;
    overduePage = 0;
    dueSoonPage = 0;

    try {
        const dashboard = await apiGet("/api/v1/organizations/current/dashboard");

        try {
            await ensureAssetCatalogLoaded();
        } catch {
            // El panel sigue siendo útil aunque no se pueda resolver el nombre de los activos.
        }

        populateFindingTrendAssets();
        populateOverdueAssetFilter();
        populateDueSoonAssetFilter();
        if (!elements.findingTrendFrom.value || !elements.findingTrendTo.value) {
            setDefaultFindingTrendRange();
        }
        renderOrganization(dashboard.organization);
        renderSummary(dashboard.findings);
        await Promise.all([
            loadOverdue({ summary: dashboard.overdueFindings }),
            loadDueSoon({
                summary: Number(elements.dueSoonDays.value) === 7
                    ? dashboard.dueSoonFindings
                    : null
            }),
            loadFindingTrends()
        ]);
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
    const isAdmin = hasRealmRole("ADMIN");
    elements.organizationNavigationLink.hidden = !isAdmin;
    elements.organizationAdminPanel.hidden = !isAdmin;
    elements.organizationCreateButton.hidden = !isAdmin;
    elements.importFindingsButton.hidden =
        !hasRealmRole("ANALYST") && !hasRealmRole("ADMIN");
    elements.importAssetsButton.hidden = !hasRealmRole("ADMIN");
    updateBulkFindingSelection();
    updateBulkAssetSelection();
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

elements.createFindingButton.addEventListener("click", openCreateFindingDialog);

elements.importFindingsButton.addEventListener("click", () => openCsvImportDialog("findings"));

elements.importAssetsButton.addEventListener("click", () => openCsvImportDialog("assets"));

elements.csvImportFile.addEventListener("change", resetCsvImportValidation);

elements.csvImportForm.addEventListener("submit", validateCsvImport);

elements.csvImportTemplateButton.addEventListener("click", downloadCsvImportTemplate);

elements.csvImportCommitButton.addEventListener("click", commitCsvImport);

elements.csvImportCancelButton.addEventListener("click", () => {
    if (!csvImportBusy) {
        elements.csvImportDialog.close();
    }
});

elements.csvImportDialog.addEventListener("cancel", (event) => {
    if (csvImportBusy) {
        event.preventDefault();
    }
});

elements.csvImportDialog.addEventListener("close", () => {
    csvImportRequestSequence += 1;
    csvImportType = null;
    csvImportValidatedFile = null;
    setCsvImportBusy(false);
    elements.csvImportForm.reset();
    elements.csvImportSummary.hidden = true;
    elements.csvImportErrors.hidden = true;
    elements.csvImportErrorsList.replaceChildren();
    setMessage(elements.csvImportMessage, "");
    elements.csvImportCommitButton.hidden = true;
});

elements.createFindingCancel.addEventListener("click", () => {
    elements.createFindingDialog.close();
});

elements.createFindingForm.addEventListener("submit", submitFindingCreation);

elements.editFindingButton.addEventListener("click", openEditFindingDialog);

elements.editFindingCancel.addEventListener("click", () => {
    elements.editFindingDialog.close();
});

elements.editFindingForm.addEventListener("submit", submitFindingEdit);

elements.refreshButton.addEventListener("click", loadDashboard);

elements.navigation.addEventListener("click", (event) => {
    const link = event.target instanceof Element
        ? event.target.closest(".navigation-link")
        : null;
    if (!link) {
        return;
    }

    if (selectedFindingId) {
        closeFindingDetail();
    }

    elements.navigation.querySelectorAll(".navigation-link").forEach((item) => {
        item.classList.toggle("active", item === link);
    });

    if (link.hash === "#activos") {
        loadAssets();
        loadAssetRiskRanking();
    }
    if (link.hash === "#organizaciones") {
        if (hasRealmRole("ADMIN")) {
            loadOrganizationDirectory();
        } else {
            elements.organizationAdminPanel.hidden = true;
        }
    }
});

elements.createAssetButton.addEventListener("click", openCreateAssetDialog);
elements.assetsExportButton.addEventListener("click", exportAssets);

elements.assetFormCancel.addEventListener("click", () => {
    currentEditingAssetId = null;
    elements.assetDialog.close();
});

elements.assetForm.addEventListener("submit", submitAssetForm);

elements.assetsFiltersForm.addEventListener("submit", (event) => {
    event.preventDefault();
    assetsCurrentPage = 0;
    loadAssets();
});

elements.assetsSummaryFiltersForm.addEventListener("submit", (event) => {
    event.preventDefault();
    loadAssetSummary();
});

elements.assetsSummaryClearButton.addEventListener("click", () => {
    elements.assetsSummaryFiltersForm.reset();
    loadAssetSummary();
});

elements.assetAuditFiltersForm.addEventListener("submit", (event) => {
    event.preventDefault();
    assetAuditCurrentPage = 0;
    loadAssetAudit();
});

elements.assetAuditRefreshButton.addEventListener("click", loadAssetAudit);
elements.assetAuditExportButton.addEventListener("click", exportAssetAudit);
elements.assetAuditGlobalButton.addEventListener("click", showGlobalAssetAudit);
elements.assetAuditTableBody.addEventListener("click", (event) => {
    const button = event.target instanceof Element
        ? event.target.closest("[data-audit-asset-id]")
        : null;
    if (button?.dataset.auditAssetId) {
        showAssetAuditForAsset(button.dataset.auditAssetId);
    }
});

elements.assetAuditPreviousPage.addEventListener("click", () => {
    if (assetAuditCurrentPage > 0) {
        assetAuditCurrentPage -= 1;
        loadAssetAudit();
    }
});

elements.assetAuditNextPage.addEventListener("click", () => {
    if (assetAuditCurrentPage + 1 < assetAuditTotalPages) {
        assetAuditCurrentPage += 1;
        loadAssetAudit();
    }
});

elements.organizationAuditFiltersForm.addEventListener("submit", (event) => {
    event.preventDefault();
    organizationAuditCurrentPage = 0;
    loadOrganizationAudit();
});

elements.organizationAuditRefreshButton.addEventListener("click", loadOrganizationAudit);
elements.organizationAuditExportButton.addEventListener("click", exportOrganizationAudit);

elements.organizationAuditPreviousPage.addEventListener("click", () => {
    if (organizationAuditCurrentPage > 0) {
        organizationAuditCurrentPage -= 1;
        loadOrganizationAudit();
    }
});

elements.organizationAuditNextPage.addEventListener("click", () => {
    if (organizationAuditCurrentPage + 1 < organizationAuditTotalPages) {
        organizationAuditCurrentPage += 1;
        loadOrganizationAudit();
    }
});

elements.organizationDirectoryFiltersForm.addEventListener("submit", (event) => {
    event.preventDefault();
    organizationDirectoryPage = 0;
    loadOrganizationDirectory();
});

elements.organizationDirectoryRefreshButton.addEventListener("click", loadOrganizationDirectory);

elements.organizationDirectoryPreviousPage.addEventListener("click", () => {
    if (organizationDirectoryPage > 0) {
        organizationDirectoryPage -= 1;
        loadOrganizationDirectory();
    }
});

elements.organizationDirectoryNextPage.addEventListener("click", () => {
    if (organizationDirectoryPage + 1 < organizationDirectoryTotalPages) {
        organizationDirectoryPage += 1;
        loadOrganizationDirectory();
    }
});

elements.organizationCreateButton.addEventListener("click", openOrganizationCreateDialog);
elements.organizationCreateForm.addEventListener("submit", submitOrganizationCreation);
elements.organizationCreateName.addEventListener("input", () => {
    if (!organizationCreateSlugManuallyEdited) {
        elements.organizationCreateSlug.value = suggestedOrganizationSlug(
            elements.organizationCreateName.value
        );
    }
});
elements.organizationCreateSlug.addEventListener("input", () => {
    organizationCreateSlugManuallyEdited = true;
});
elements.organizationCreateCancelButton.addEventListener("click", () => {
    elements.organizationCreateDialog.close();
    elements.organizationCreateForm.reset();
    organizationCreateSlugManuallyEdited = false;
    setMessage(elements.organizationCreateMessage, "");
});
elements.organizationCreateDialog.addEventListener("close", () => {
    organizationCreateSlugManuallyEdited = false;
    if (!organizationCreateBusy) {
        elements.organizationCreateForm.reset();
        setMessage(elements.organizationCreateMessage, "");
    }
});
elements.organizationCreateDialog.addEventListener("cancel", (event) => {
    if (organizationCreateBusy) {
        event.preventDefault();
    }
});

elements.organizationDeleteForm.addEventListener("submit", submitOrganizationDelete);
elements.organizationDeleteCancelButton.addEventListener("click", () => {
    elements.organizationDeleteDialog.close();
});
elements.organizationDeleteDialog.addEventListener("close", () => {
    if (!organizationDeleteBusy) {
        deletingOrganization = null;
        elements.organizationDeleteForm.reset();
        setMessage(elements.organizationDeleteMessage, "");
    }
});
elements.organizationDeleteDialog.addEventListener("cancel", (event) => {
    if (organizationDeleteBusy) {
        event.preventDefault();
    }
});

elements.organizationNameForm.addEventListener("submit", submitOrganizationName);
elements.organizationNameCancelButton.addEventListener("click", () => {
    editingOrganization = null;
    elements.organizationNameDialog.close();
});
elements.organizationNameDialog.addEventListener("close", () => {
    editingOrganization = null;
});

elements.organizationStatusForm.addEventListener("submit", submitOrganizationStatusChange);
elements.organizationStatusCancelButton.addEventListener("click", () => {
    changingOrganizationStatus = null;
    elements.organizationStatusDialog.close();
});
elements.organizationStatusDialog.addEventListener("close", () => {
    changingOrganizationStatus = null;
});

elements.organizationStatusAuditFiltersForm.addEventListener("submit", (event) => {
    event.preventDefault();
    organizationStatusAuditCurrentPage = 0;
    loadOrganizationStatusAudit();
});
elements.organizationStatusAuditRefreshButton.addEventListener("click", loadOrganizationStatusAudit);
elements.organizationStatusAuditExportButton.addEventListener("click", exportOrganizationStatusAudit);
elements.organizationStatusAuditCloseButton.addEventListener("click", () => {
    elements.organizationStatusAuditDialog.close();
});
elements.organizationStatusAuditDialog.addEventListener("close", () => {
    organizationStatusAuditRequestSequence += 1;
    organizationStatusAuditOrganizationId = null;
    organizationStatusAuditOrganizationName = null;
});
elements.organizationStatusAuditPreviousPage.addEventListener("click", () => {
    if (organizationStatusAuditCurrentPage > 0) {
        organizationStatusAuditCurrentPage -= 1;
        loadOrganizationStatusAudit();
    }
});
elements.organizationStatusAuditNextPage.addEventListener("click", () => {
    if (organizationStatusAuditCurrentPage + 1 < organizationStatusAuditTotalPages) {
        organizationStatusAuditCurrentPage += 1;
        loadOrganizationStatusAudit();
    }
});

elements.riskRankingFiltersForm.addEventListener("submit", (event) => {
    event.preventDefault();
    riskRankingPage = 0;
    loadAssetRiskRanking();
});

elements.riskRankingExportButton.addEventListener("click", exportAssetRiskRanking);

elements.riskRankingPreviousPage.addEventListener("click", () => {
    if (riskRankingPage > 0) {
        riskRankingPage -= 1;
        loadAssetRiskRanking();
    }
});

elements.riskRankingNextPage.addEventListener("click", () => {
    if (riskRankingPage + 1 < riskRankingTotalPages) {
        riskRankingPage += 1;
        loadAssetRiskRanking();
    }
});

elements.riskRankingTableBody.addEventListener("click", (event) => {
    const button = event.target instanceof Element
        ? event.target.closest("[data-risk-action]")
        : null;
    if (button?.dataset.assetId) {
        showFindingsForAsset(button.dataset.assetId);
    }
});

elements.assetsPreviousPage.addEventListener("click", () => {
    if (assetsCurrentPage > 0) {
        assetsCurrentPage -= 1;
        loadAssets();
    }
});

elements.assetsNextPage.addEventListener("click", () => {
    if (assetsCurrentPage + 1 < assetsTotalPages) {
        assetsCurrentPage += 1;
        loadAssets();
    }
});

elements.assetsTableBody.addEventListener("click", (event) => {
    const button = event.target instanceof Element
        ? event.target.closest("[data-asset-action]")
        : null;
    if (!button?.dataset.assetId) {
        return;
    }

    if (button.dataset.assetAction === "edit") {
        openEditAssetDialog(button.dataset.assetId);
    } else if (button.dataset.assetAction === "findings") {
        showFindingsForAsset(button.dataset.assetId);
    } else if (button.dataset.assetAction === "audit") {
        showAssetAuditForAsset(button.dataset.assetId);
    }
});

elements.assetsTableBody.addEventListener("change", (event) => {
    const checkbox = event.target instanceof HTMLInputElement
        ? event.target.closest("[data-select-asset-id]")
        : null;

    if (!checkbox) {
        return;
    }

    const assetId = checkbox.dataset.selectAssetId;
    if (checkbox.checked && selectedAssetIds.size >= BULK_ASSETS_MAX_ITEMS) {
        checkbox.checked = false;
        updateBulkAssetSelection();
        return;
    }

    if (checkbox.checked) {
        selectedAssetIds.set(assetId, {
            status: checkbox.dataset.assetStatus || ""
        });
    } else {
        selectedAssetIds.delete(assetId);
    }

    updateBulkAssetSelection();
});

elements.selectAllAssets.addEventListener("change", () => {
    const checkboxes = Array.from(
        elements.assetsTableBody.querySelectorAll("[data-select-asset-id]")
    );

    if (elements.selectAllAssets.checked) {
        checkboxes.forEach((checkbox) => {
            const assetId = checkbox.dataset.selectAssetId;
            if (!assetId || selectedAssetIds.has(assetId)) {
                return;
            }
            if (selectedAssetIds.size < BULK_ASSETS_MAX_ITEMS) {
                selectedAssetIds.set(assetId, {
                    status: checkbox.dataset.assetStatus || ""
                });
            }
        });
    } else {
        checkboxes.forEach((checkbox) => {
            selectedAssetIds.delete(checkbox.dataset.selectAssetId);
        });
    }

    updateBulkAssetSelection();
});

elements.bulkArchiveAssetsButton.addEventListener("click", () => {
    openBulkAssetStatusDialog("ARCHIVED");
});
elements.bulkActivateAssetsButton.addEventListener("click", () => {
    openBulkAssetStatusDialog("ACTIVE");
});
elements.clearBulkAssetSelectionButton.addEventListener("click", clearBulkAssetSelection);
elements.bulkAssetCancel.addEventListener("click", () => {
    if (!bulkAssetBusy) {
        elements.bulkAssetDialog.close();
    }
});
elements.bulkAssetDialog.addEventListener("cancel", (event) => {
    if (bulkAssetBusy) {
        event.preventDefault();
    }
});
elements.bulkAssetDialog.addEventListener("close", () => {
    if (bulkAssetAction && !bulkAssetBusy) {
        bulkAssetAction = null;
        elements.bulkAssetForm.reset();
        setMessage(elements.bulkAssetMessage, "");
        updateBulkAssetSubmitButton();
    }
});
elements.bulkAssetForm.addEventListener("submit", submitBulkAssetStatus);

elements.clearFindingAssetFilter.addEventListener("click", clearAssetFindingFilter);

elements.overdueRefreshButton.addEventListener("click", loadOverdue);
elements.overdueExportButton.addEventListener("click", exportOverdueFindings);
elements.overdueSeverityFilter.addEventListener("change", () => {
    overduePage = 0;
    loadOverdue();
});
elements.overdueAssetFilter.addEventListener("change", () => {
    overduePage = 0;
    loadOverdue();
});

elements.overduePreviousPage.addEventListener("click", () => {
    if (overduePage > 0) {
        overduePage -= 1;
        loadOverdue();
    }
});

elements.overdueNextPage.addEventListener("click", () => {
    if (overduePage + 1 < overdueTotalPages) {
        overduePage += 1;
        loadOverdue();
    }
});

elements.overdueTableBody.addEventListener("click", (event) => {
    const target = event.target instanceof Element
        ? event.target.closest("[data-overdue-finding-id]")
        : null;

    if (target?.dataset.overdueFindingId) {
        openFindingDetail(target.dataset.overdueFindingId);
    }
});

elements.dueSoonRefresh.addEventListener("click", loadDueSoon);
elements.dueSoonExportButton.addEventListener("click", exportDueSoonFindings);

elements.findingTrendForm.addEventListener("submit", (event) => {
    event.preventDefault();
    loadFindingTrends();
});

elements.dueSoonDays.addEventListener("change", () => {
    dueSoonPage = 0;
    loadDueSoon();
});

elements.dueSoonSeverityFilter.addEventListener("change", () => {
    dueSoonPage = 0;
    loadDueSoon();
});

elements.dueSoonAssetFilter.addEventListener("change", () => {
    dueSoonPage = 0;
    loadDueSoon();
});

elements.dueSoonPreviousPage.addEventListener("click", () => {
    if (dueSoonPage > 0) {
        dueSoonPage -= 1;
        loadDueSoon();
    }
});

elements.dueSoonNextPage.addEventListener("click", () => {
    if (dueSoonPage + 1 < dueSoonTotalPages) {
        dueSoonPage += 1;
        loadDueSoon();
    }
});

elements.dueSoonList.addEventListener("click", (event) => {
    const target = event.target instanceof Element
        ? event.target.closest("[data-due-finding-id]")
        : null;

    if (target?.dataset.dueFindingId) {
        openFindingDetail(target.dataset.dueFindingId);
    }
});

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

elements.findingsExportButton.addEventListener("click", exportFindings);

elements.findingsTableBody.addEventListener("change", (event) => {
    const checkbox = event.target instanceof HTMLInputElement
        ? event.target.closest("[data-select-finding-id]")
        : null;

    if (!checkbox) {
        return;
    }

    const findingId = checkbox.dataset.selectFindingId;
    if (checkbox.checked && selectedFindingIds.size >= BULK_FINDINGS_MAX_ITEMS) {
        checkbox.checked = false;
        updateBulkFindingSelection();
        return;
    }

    if (checkbox.checked) {
        selectedFindingIds.set(findingId, {
            status: checkbox.dataset.findingStatus || "",
            title: checkbox.dataset.findingTitle || "Sin título"
        });
    } else {
        selectedFindingIds.delete(findingId);
    }

    updateBulkFindingSelection();
});

elements.selectAllFindings.addEventListener("change", () => {
    const checkboxes = Array.from(
        elements.findingsTableBody.querySelectorAll("[data-select-finding-id]")
    );

    if (elements.selectAllFindings.checked) {
        checkboxes.forEach((checkbox) => {
            const findingId = checkbox.dataset.selectFindingId;
            if (!findingId || selectedFindingIds.has(findingId)) {
                return;
            }
            if (selectedFindingIds.size < BULK_FINDINGS_MAX_ITEMS) {
                selectedFindingIds.set(findingId, {
                    status: checkbox.dataset.findingStatus || "",
                    title: checkbox.dataset.findingTitle || "Sin título"
                });
            }
        });
    } else {
        checkboxes.forEach((checkbox) => {
            selectedFindingIds.delete(checkbox.dataset.selectFindingId);
        });
    }

    updateBulkFindingSelection();
});

elements.bulkStatusButton.addEventListener("click", () => openBulkFindingDialog("status"));
elements.bulkSeverityButton.addEventListener("click", () => openBulkFindingDialog("severity"));
elements.bulkDueDateButton.addEventListener("click", () => openBulkFindingDialog("dueAt"));
elements.bulkAssetButton.addEventListener("click", () => openBulkFindingDialog("asset"));
elements.bulkDeleteFindingsButton.addEventListener("click", openBulkFindingDeleteDialog);
elements.clearBulkSelectionButton.addEventListener("click", clearBulkFindingSelection);
elements.bulkFindingCancel.addEventListener("click", () => {
    if (!bulkFindingBusy) {
        elements.bulkFindingDialog.close();
    }
});
elements.bulkFindingDialog.addEventListener("cancel", (event) => {
    if (bulkFindingBusy) {
        event.preventDefault();
    }
});
elements.bulkFindingDialog.addEventListener("close", () => {
    if (bulkFindingAction && !bulkFindingBusy) {
        bulkFindingAction = null;
        elements.bulkFindingForm.reset();
        setMessage(elements.bulkFindingMessage, "");
        updateBulkFindingSubmitButton();
    }
});
elements.bulkFindingForm.addEventListener("submit", submitBulkFindingAction);
elements.bulkDeleteFindingCancel.addEventListener("click", () => {
    if (!bulkFindingBusy) {
        elements.bulkDeleteFindingDialog.close();
    }
});
elements.bulkDeleteFindingDialog.addEventListener("cancel", (event) => {
    if (bulkFindingBusy) {
        event.preventDefault();
    }
});
elements.bulkDeleteFindingDialog.addEventListener("close", () => {
    if (!bulkFindingBusy) {
        elements.bulkDeleteFindingForm.reset();
        setMessage(elements.bulkDeleteFindingMessage, "");
        updateBulkFindingDeleteSubmitButton();
    }
});
elements.bulkDeleteFindingForm.addEventListener("submit", submitBulkFindingDeletion);
elements.bulkDeleteFindingConfirmation.addEventListener("input", () => {
    setMessage(elements.bulkDeleteFindingMessage, "");
    updateBulkFindingDeleteSubmitButton();
});
elements.bulkFindingStatus.addEventListener("change", () => {
    setMessage(elements.bulkFindingMessage, "");
    updateBulkFindingSubmitButton();
});
elements.bulkFindingSeverity.addEventListener("change", () => {
    setMessage(elements.bulkFindingMessage, "");
    updateBulkFindingSubmitButton();
});
elements.bulkFindingReason.addEventListener("input", () => {
    setMessage(elements.bulkFindingMessage, "");
    updateBulkFindingSubmitButton();
});
elements.bulkFindingDueAt.addEventListener("input", () => {
    setMessage(elements.bulkFindingMessage, "");
    updateBulkFindingSubmitButton();
});
elements.bulkFindingClearDueAt.addEventListener("change", () => {
    const clearDueAt = elements.bulkFindingClearDueAt.checked;
    elements.bulkFindingDueAt.disabled = clearDueAt;
    elements.bulkFindingDueAt.required = !clearDueAt && bulkFindingAction === "dueAt";
    setMessage(elements.bulkFindingMessage, "");
    updateBulkFindingSubmitButton();
    if (!clearDueAt) {
        elements.bulkFindingDueAt.focus();
    }
});
elements.bulkFindingAsset.addEventListener("change", () => {
    setMessage(elements.bulkFindingMessage, "");
    updateBulkFindingSubmitButton();
});
elements.bulkFindingClearAsset.addEventListener("change", () => {
    const clearAsset = elements.bulkFindingClearAsset.checked;
    const hasActiveAssets = [...assetsById.values()].some((asset) => asset?.status === "ACTIVE");
    elements.bulkFindingAsset.disabled = clearAsset || !hasActiveAssets;
    elements.bulkFindingAsset.required = !clearAsset && hasActiveAssets;
    setMessage(elements.bulkFindingMessage, "");
    updateBulkFindingSubmitButton();
    if (!clearAsset && hasActiveAssets) {
        elements.bulkFindingAsset.focus();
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

elements.findingsTableBody.addEventListener("click", (event) => {
    const target = event.target instanceof Element
        ? event.target.closest("[data-finding-id]")
        : null;

    if (target?.dataset.findingId) {
        openFindingDetail(target.dataset.findingId);
    }
});

elements.detailBackButton.addEventListener("click", closeFindingDetail);

elements.auditPreviousPage.addEventListener("click", () => changeDetailPage("audit", -1));
elements.auditNextPage.addEventListener("click", () => changeDetailPage("audit", 1));
elements.commentsPreviousPage.addEventListener("click", () => changeDetailPage("comments", -1));
elements.commentsNextPage.addEventListener("click", () => changeDetailPage("comments", 1));

elements.commentForm.addEventListener("submit", submitFindingComment);

elements.commentHistoryCloseButton.addEventListener("click", closeCommentHistoryDialog);
elements.commentHistoryDialog.addEventListener("cancel", (event) => {
    event.preventDefault();
    closeCommentHistoryDialog();
});
elements.commentHistoryPreviousPage.addEventListener("click", () => {
    if (commentHistoryCurrentPage > 0) {
        commentHistoryCurrentPage -= 1;
        loadCommentHistory();
    }
});
elements.commentHistoryNextPage.addEventListener("click", () => {
    if (commentHistoryCurrentPage + 1 < commentHistoryTotalPages) {
        commentHistoryCurrentPage += 1;
        loadCommentHistory();
    }
});
elements.commentHistoryExportButton.addEventListener("click", exportCommentHistory);

elements.statusSelect.addEventListener("change", () => {
    elements.statusSubmitButton.disabled = !elements.statusSelect.value;
});

elements.statusForm.addEventListener("submit", submitFindingStatus);

elements.assetLinkSelect.addEventListener("change", updateAssetLinkButton);

elements.assetLinkForm.addEventListener("submit", submitFindingAssetChange);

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
