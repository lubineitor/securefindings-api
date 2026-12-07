package com.securefindings.asset.application;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.asset.api.AssetCsvImportResponse;
import com.securefindings.asset.api.AssetCsvParser;
import com.securefindings.asset.api.AssetCsvParser.ParsedRow;
import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.security.OrganizationContext;

@Service
@Transactional(readOnly = true)
public class AssetCsvImportService {

    private final AssetCsvParser parser;
    private final AssetRepository assetRepository;
    private final OrganizationContext organizationContext;
    private final AssetService assetService;

    public AssetCsvImportService(
            AssetCsvParser parser,
            AssetRepository assetRepository,
            OrganizationContext organizationContext,
            AssetService assetService) {

        this.parser = Objects.requireNonNull(parser);
        this.assetRepository = Objects.requireNonNull(assetRepository);
        this.organizationContext = Objects.requireNonNull(organizationContext);
        this.assetService = Objects.requireNonNull(assetService);
    }

    @Transactional
    public AssetCsvImportResponse importCsv(
            byte[] csvBytes,
            boolean dryRun) {

        AssetCsvParser.ParseResult parseResult = parser.parse(csvBytes);

        if (!parseResult.errors().isEmpty()) {
            return new AssetCsvImportResponse(
                    0,
                    0,
                    dryRun,
                    List.of(),
                    parseResult.errors());
        }

        UUID organizationId = organizationContext.currentOrganizationId();
        List<AssetCsvImportResponse.RowError> errors = new ArrayList<>();
        Map<String, Integer> firstRowByIdentifier = new HashMap<>();

        for (ParsedRow row : parseResult.rows()) {
            String normalizedIdentifier = row.identifier()
                    .trim()
                    .toLowerCase(Locale.ROOT);

            Integer firstRow = firstRowByIdentifier.putIfAbsent(
                    normalizedIdentifier,
                    row.rowNumber());

            if (firstRow != null) {
                errors.add(new AssetCsvImportResponse.RowError(
                        row.rowNumber(),
                        "identifier",
                        "El identificador está duplicado en la fila " + firstRow));
                continue;
            }

            boolean identifierExists = assetRepository
                    .existsByOrganizationIdAndIdentifierIgnoreCase(
                            organizationId,
                            row.identifier());

            if (identifierExists) {
                errors.add(new AssetCsvImportResponse.RowError(
                        row.rowNumber(),
                        "identifier",
                        "Ya existe un activo con ese identificador en la organización"));
            }
        }

        if (!errors.isEmpty()) {
            return new AssetCsvImportResponse(
                    0,
                    0,
                    dryRun,
                    List.of(),
                    errors);
        }

        int validatedCount = parseResult.rows().size();

        if (dryRun) {
            return new AssetCsvImportResponse(
                    0,
                    validatedCount,
                    true,
                    List.of(),
                    List.of());
        }

        List<UUID> assetIds = new ArrayList<>(validatedCount);

        for (ParsedRow row : parseResult.rows()) {
            Asset asset = assetService.create(
                    row.name(),
                    row.identifier(),
                    row.type(),
                    row.environment(),
                    row.criticality());

            assetIds.add(asset.id());
        }

        return new AssetCsvImportResponse(
                assetIds.size(),
                validatedCount,
                false,
                assetIds,
                List.of());
    }
}