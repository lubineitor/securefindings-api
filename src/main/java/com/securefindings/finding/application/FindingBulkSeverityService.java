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

import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@Service
public class FindingBulkSeverityService {

    public static final int MAX_ITEMS = 100;

    private final FindingRepository findingRepository;
    private final FindingService findingService;
    private final OrganizationContext organizationContext;

    public FindingBulkSeverityService(
            FindingRepository findingRepository,
            FindingService findingService,
            OrganizationContext organizationContext) {
        this.findingRepository = Objects.requireNonNull(findingRepository);
        this.findingService = Objects.requireNonNull(findingService);
        this.organizationContext = Objects.requireNonNull(organizationContext);
    }

    @Transactional
    public List<Finding> updateSeverities(
            List<UUID> findingIds,
            FindingSeverity severity) {

        validateRequest(findingIds, severity);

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
                    "El repositorio devolvió una entidad nula")
                    .toDomain();
            currentFindings.put(finding.id(), finding);
        }

        // Valida el lote completo antes de modificar hallazgos o registrar auditoría.
        for (UUID id : orderedIds) {
            if (!currentFindings.containsKey(id)) {
                throw new FindingNotFoundException(id);
            }
        }

        List<Finding> updatedFindings = new ArrayList<>(orderedIds.size());
        for (UUID id : orderedIds) {
            Finding currentFinding = Objects.requireNonNull(
                    currentFindings.get(id),
                    "El hallazgo no puede ser nulo");

            Finding updatedFinding = findingService.update(
                    id,
                    currentFinding.title(),
                    currentFinding.description(),
                    severity,
                    currentFinding.dueAt());

            updatedFindings.add(Objects.requireNonNull(
                    updatedFinding,
                    "El servicio devolvió un hallazgo nulo"));
        }

        return List.copyOf(updatedFindings);
    }

    private void validateRequest(
            List<UUID> findingIds,
            FindingSeverity severity) {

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

        for (UUID findingId : findingIds) {
            if (findingId == null) {
                throw new IllegalArgumentException(
                        "Los identificadores de hallazgos no pueden ser nulos");
            }
        }

        if (severity == null) {
            throw new IllegalArgumentException(
                    "La severidad de destino es obligatoria");
        }
    }
}
