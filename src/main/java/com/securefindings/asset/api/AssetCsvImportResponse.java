package com.securefindings.asset.api;

import java.util.List;
import java.util.UUID;

public record AssetCsvImportResponse(
        int importedCount,
        int validatedCount,
        boolean dryRun,
        List<UUID> assetIds,
        List<RowError> errors) {

    public AssetCsvImportResponse {
        assetIds = List.copyOf(assetIds);
        errors = List.copyOf(errors);
    }

    public record RowError(
            int rowNumber,
            String field,
            String message) {
    }
}