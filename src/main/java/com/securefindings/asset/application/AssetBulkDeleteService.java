package com.securefindings.asset.application;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.asset.persistence.AssetEntity;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@Service
public class AssetBulkDeleteService {

    public static final int MAX_ITEMS = 100;

    private final AssetRepository assetRepository;
    private final FindingRepository findingRepository;
    private final AssetService assetService;
    private final OrganizationContext organizationContext;

    public AssetBulkDeleteService(
            AssetRepository assetRepository,
            FindingRepository findingRepository,
            AssetService assetService,
            OrganizationContext organizationContext) {
        this.assetRepository = Objects.requireNonNull(assetRepository);
        this.findingRepository = Objects.requireNonNull(findingRepository);
        this.assetService = Objects.requireNonNull(assetService);
        this.organizationContext = Objects.requireNonNull(organizationContext);
    }

    @Transactional
    public List<UUID> delete(List<UUID> requestedAssetIds) {
        List<UUID> assetIds = validateAssetIds(requestedAssetIds);
        UUID organizationId = organizationContext.currentOrganizationId();

        List<AssetEntity> entities = Objects.requireNonNull(
                assetRepository.findAllByIdsAndOrganizationId(
                        assetIds,
                        organizationId),
                "El repositorio devolvió una lista nula");

        Set<UUID> foundIds = new HashSet<>();
        for (AssetEntity entity : entities) {
            AssetEntity checkedEntity = Objects.requireNonNull(
                    entity,
                    "El repositorio devolvió una entidad nula");
            foundIds.add(Objects.requireNonNull(
                    checkedEntity.getId(),
                    "El repositorio devolvió un identificador nulo"));
        }

        for (UUID assetId : assetIds) {
            if (!foundIds.contains(assetId)) {
                throw new AssetNotFoundException(assetId);
            }
        }

        for (UUID assetId : assetIds) {
            if (findingRepository.existsByOrganizationIdAndAssetId(
                    organizationId,
                    assetId)) {
                throw new AssetHasFindingsException(assetId);
            }
        }

        for (UUID assetId : assetIds) {
            assetService.delete(assetId);
        }

        return List.copyOf(assetIds);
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
}
