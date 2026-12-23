package com.securefindings.finding.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class FindingBulkSeverityServiceTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");
    private static final UUID FIRST_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID SECOND_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");
    private static final Instant CREATED_AT = Instant.parse(
            "2026-11-01T10:00:00Z");
    private static final Instant DUE_AT = Instant.parse(
            "2026-12-20T10:00:00Z");
    private static final FindingSeverity TARGET_SEVERITY = FindingSeverity.CRITICAL;

    @Mock
    private FindingRepository findingRepository;

    @Mock
    private FindingService findingService;

    @Mock
    private OrganizationContext organizationContext;

    @InjectMocks
    private FindingBulkSeverityService bulkSeverityService;

    @Test
    void deberiaActualizarLaSeveridadEnElOrdenSolicitado() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);
        Finding first = finding(FIRST_ID, "Primer hallazgo", FindingSeverity.HIGH)
                .withDueAt(DUE_AT);
        Finding second = finding(SECOND_ID, "Segundo hallazgo", FindingSeverity.MEDIUM);

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);
        when(findingRepository.findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(
                        new FindingEntity(second, ORGANIZATION_ID),
                        new FindingEntity(first, ORGANIZATION_ID)));
        when(findingService.update(
                FIRST_ID,
                first.title(),
                first.description(),
                TARGET_SEVERITY,
                DUE_AT))
                .thenReturn(first.withDetails(
                        first.title(),
                        first.description(),
                        TARGET_SEVERITY));
        when(findingService.update(
                SECOND_ID,
                second.title(),
                second.description(),
                TARGET_SEVERITY,
                null))
                .thenReturn(second.withDetails(
                        second.title(),
                        second.description(),
                        TARGET_SEVERITY));

        List<Finding> result = bulkSeverityService.updateSeverities(
                requestedIds,
                TARGET_SEVERITY);

        assertEquals(2, result.size());
        assertEquals(FIRST_ID, result.get(0).id());
        assertEquals(SECOND_ID, result.get(1).id());
        assertEquals(TARGET_SEVERITY, result.get(0).severity());
        assertEquals(TARGET_SEVERITY, result.get(1).severity());
        assertEquals(DUE_AT, result.get(0).dueAt());

        verify(findingRepository).findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID);
        verify(findingService).update(
                FIRST_ID,
                first.title(),
                first.description(),
                TARGET_SEVERITY,
                DUE_AT);
        verify(findingService).update(
                SECOND_ID,
                second.title(),
                second.description(),
                TARGET_SEVERITY,
                null);
    }

    @Test
    void noDeberiaActualizarSiFaltaUnHallazgoDeLaOrganizacion() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);
        Finding first = finding(FIRST_ID, "Primer hallazgo", FindingSeverity.HIGH);

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);
        when(findingRepository.findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(new FindingEntity(first, ORGANIZATION_ID)));

        assertThrows(
                FindingNotFoundException.class,
                () -> bulkSeverityService.updateSeverities(
                        requestedIds,
                        TARGET_SEVERITY));

        verifyNoInteractions(findingService);
    }

    @Test
    void noDeberiaConsultarElRepositorioSiHayIdsDuplicados() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bulkSeverityService.updateSeverities(
                        List.of(FIRST_ID, FIRST_ID),
                        TARGET_SEVERITY));

        verifyNoInteractions(
                organizationContext,
                findingRepository,
                findingService);
    }

    @Test
    void noDeberiaConsultarElRepositorioSiLaSeveridadEsNula() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bulkSeverityService.updateSeverities(
                        List.of(FIRST_ID),
                        null));

        verifyNoInteractions(
                organizationContext,
                findingRepository,
                findingService);
    }

    @Test
    void noDeberiaConsultarElRepositorioSiSeSuperaElLimiteDelLote() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bulkSeverityService.updateSeverities(
                        Collections.nCopies(
                                FindingBulkSeverityService.MAX_ITEMS + 1,
                                FIRST_ID),
                        TARGET_SEVERITY));

        verifyNoInteractions(
                organizationContext,
                findingRepository,
                findingService);
    }

    private Finding finding(
            UUID id,
            String title,
            FindingSeverity severity) {
        return new Finding(
                id,
                title,
                "Descripción del hallazgo",
                severity,
                FindingStatus.OPEN,
                CREATED_AT,
                CREATED_AT,
                null,
                null);
    }
}
