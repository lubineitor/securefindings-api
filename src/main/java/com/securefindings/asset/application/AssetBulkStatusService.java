package com.securefindings.asset.application;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetAuditAction;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.persistence.AssetEntity;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.security.OrganizationContext;

@Service
@Transactional(readOnly = true)
public class AssetBulkStatusService {

    public static final int MAX_ITEMS = 100;

    private final AssetRepository assetRepository;
    private final OrganizationContext organizationContext;
    private final AssetAuditService assetAuditService;

    public AssetBulkStatusService(
            AssetRepository assetRepository,
            OrganizationContext organizationContext,
            AssetAuditService assetAuditService) {

        this.assetRepository = Objects.requireNonNull(assetRepository);
        this.organizationContext = Objects.requireNonNull(organizationContext);
        this.assetAuditService = Objects.requireNonNull(assetAuditService);
    }

    @Transactional
    public List<Asset> updateStatuses(
            List<UUID> requestedAssetIds,
            AssetStatus targetStatus) {

        List<UUID> assetIds = validateAssetIds(requestedAssetIds);

        if (targetStatus == null) {
            throw new IllegalArgumentException(
                    "El estado es obligatorio");
        }

        UUID organizationId = organizationContext.currentOrganizationId();

        List<AssetEntity> entities = assetRepository.findAllByIdsAndOrganizationId(
                assetIds,
                organizationId);

        Map<UUID, AssetEntity> entitiesById = new HashMap<>();

        for (AssetEntity entity : entities) {
            AssetEntity checkedEntity = Objects.requireNonNull(
                    entity,
                    "El repositorio devolvió una entidad nula");
            entitiesById.put(checkedEntity.getId(), checkedEntity);
        }

        /*
         * Se comprueba el lote completo antes de escribir. Un ID que no
         * pertenezca a la organización actual se trata como inexistente.
         */
        for (UUID assetId : assetIds) {
            if (!entitiesById.containsKey(assetId)) {
                throw new AssetNotFoundException(assetId);
            }
        }

        List<Asset> updatedAssets = new ArrayList<>();

        for (UUID assetId : assetIds) {
            Asset current = entitiesById.get(assetId).toDomain();

            if (current.status() == targetStatus) {
                continue;
            }

            Asset updated = current.withDetails(
                    current.name(),
                    current.identifier(),
                    current.type(),
                    current.environment(),
                    current.criticality(),
                    targetStatus);

            AssetEntity savedEntity = assetRepository.saveAndFlush(
                    new AssetEntity(updated, organizationId));

            Asset saved = Objects.requireNonNull(
                    savedEntity,
                    "El repositorio no devolvió el activo guardado")
                    .toDomain();

            assetAuditService.register(
                    saved.id(),
                    auditAction(targetStatus));

            updatedAssets.add(saved);
        }

        return List.copyOf(updatedAssets);
    }

    private List<UUID> validateAssetIds(List<UUID> requestedAssetIds) {
        if (requestedAssetIds == null
                || requestedAssetIds.isEmpty()
                || requestedAssetIds.size() > MAX_ITEMS) {
            throw new IllegalArgumentException(
                    "Debe indicar entre 1 y "
                            + MAX_ITEMS
                            + " activos");
        }

        Set<UUID> uniqueIds = new LinkedHashSet<>();

        for (UUID assetId : requestedAssetIds) {
            if (assetId == null) {
                throw new IllegalArgumentException(
                        "Los identificadores no pueden ser nulos");
            }

            if (!uniqueIds.add(assetId)) {
                throw new IllegalArgumentException(
                        "La lista contiene identificadores duplicados");
            }
        }

        return List.copyOf(uniqueIds);
    }

    private AssetAuditAction auditAction(AssetStatus targetStatus) {
        return switch (targetStatus) {
            case ARCHIVED -> AssetAuditAction.ARCHIVED;
            case ACTIVE -> AssetAuditAction.RESTORED;
        };
    }
}