package com.securefindings.finding.application;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@Service
public class FindingBulkDeleteService {

    public static final int MAX_ITEMS = 100;

    private final FindingRepository findingRepository;
    private final FindingService findingService;
    private final OrganizationContext organizationContext;

    public FindingBulkDeleteService(
            FindingRepository findingRepository,
            FindingService findingService,
            OrganizationContext organizationContext) {
        this.findingRepository = Objects.requireNonNull(findingRepository);
        this.findingService = Objects.requireNonNull(findingService);
        this.organizationContext = Objects.requireNonNull(organizationContext);
    }

    @Transactional
    public List<UUID> delete(List<UUID> findingIds) {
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

        Set<UUID> foundIds = new HashSet<>();
        for (FindingEntity entity : entities) {
            FindingEntity checkedEntity = Objects.requireNonNull(
                    entity,
                    "El repositorio devolvió una entidad nula");
            foundIds.add(Objects.requireNonNull(
                    checkedEntity.getId(),
                    "El repositorio devolvió un identificador nulo"));
        }

        for (UUID id : orderedIds) {
            if (!foundIds.contains(id)) {
                throw new FindingNotFoundException(id);
            }
        }

        for (UUID id : orderedIds) {
            findingService.deleteById(id);
        }

        return List.copyOf(orderedIds);
    }

    private void validateFindingIds(List<UUID> findingIds) {
        if (findingIds == null || findingIds.isEmpty()) {
            throw new IllegalArgumentException(
                    "Debe indicarse al menos un hallazgo");
        }

        if (findingIds.size() > MAX_ITEMS) {
            throw new IllegalArgumentException(
                    "No se pueden eliminar más de "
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
}
