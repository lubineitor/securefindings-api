package com.securefindings.finding.application;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.asset.application.AssetArchivedException;
import com.securefindings.asset.application.AssetService;
import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@Service
public class FindingBulkAssetService {

    public static final int MAX_ITEMS = 100;

    private final FindingRepository findingRepository;
    private final FindingService findingService;
    private final AssetService assetService;
    private final OrganizationContext organizationContext;

    public FindingBulkAssetService(
            FindingRepository findingRepository,
            FindingService findingService,
            AssetService assetService,
            OrganizationContext organizationContext) {
        this.findingRepository = Objects.requireNonNull(findingRepository);
        this.findingService = Objects.requireNonNull(findingService);
        this.assetService = Objects.requireNonNull(assetService);
        this.organizationContext = Objects.requireNonNull(organizationContext);
    }

    @Transactional
    public List<Finding> updateAsset(
            List<UUID> findingIds,
            UUID assetId) {

        validateFindingIds(findingIds);

        LinkedHashSet<UUID> uniqueIds = new LinkedHashSet<>(findingIds);
        if (uniqueIds.size() != findingIds.size()) {
            throw new IllegalArgumentException(
                    "La lista contiene identificadores duplicados");
        }

        List<UUID> orderedIds = List.copyOf(uniqueIds);
        UUID organizationId = organizationContext.currentOrganizationId();
        List<FindingEntity> entities = Objects.requireNonNull(
                findingRepository.findAllByIdsAndOrganizationId(
                        orderedIds,
                        organizationId),
                "El repositorio devolvió una lista nula");

        Map<UUID, Finding> currentFindings = new LinkedHashMap<>();
        for (FindingEntity entity : entities) {
            Finding finding = Objects.requireNonNull(
                    entity,
                    "El repositorio devolvió una entidad nula").toDomain();
            currentFindings.put(finding.id(), finding);
        }

        for (UUID id : orderedIds) {
            if (!currentFindings.containsKey(id)) {
                throw new FindingNotFoundException(id);
            }
        }

        validateAsset(assetId);

        List<Finding> updatedFindings = new ArrayList<>(orderedIds.size());
        for (UUID id : orderedIds) {
            updatedFindings.add(Objects.requireNonNull(
                    findingService.updateAsset(id, assetId),
                    "El servicio devolvió un hallazgo nulo"));
        }

        return List.copyOf(updatedFindings);
    }

    private void validateFindingIds(List<UUID> findingIds) {
        if (findingIds == null || findingIds.isEmpty()) {
            throw new IllegalArgumentException(
                    "Debe indicarse al menos un hallazgo");
        }

        if (findingIds.size() > MAX_ITEMS) {
            throw new IllegalArgumentException(
                    "No se pueden actualizar más de "
                            + MAX_ITEMS
                            + " hallazgos en una operación");
        }

        for (UUID id : findingIds) {
            if (id == null) {
                throw new IllegalArgumentException(
                        "Los identificadores de hallazgos no pueden ser nulos");
            }
        }
    }

    private void validateAsset(UUID assetId) {
        if (assetId == null) {
            return;
        }

        Asset asset = Objects.requireNonNull(
                assetService.getById(assetId),
                "El servicio de activos devolvió un activo nulo");
        if (asset.status() == AssetStatus.ARCHIVED) {
            throw new AssetArchivedException(assetId);
        }
    }
}
