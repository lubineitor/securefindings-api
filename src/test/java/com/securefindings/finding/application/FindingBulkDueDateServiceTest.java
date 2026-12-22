package com.securefindings.finding.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class FindingBulkDueDateServiceTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");

    private static final UUID FIRST_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final UUID SECOND_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    private static final Instant CREATED_AT = Instant.parse(
            "2026-11-01T10:00:00Z");

    private static final Instant TARGET_DUE_AT = Instant.parse(
            "2026-12-20T10:00:00Z");

    @Mock
    private FindingRepository findingRepository;

    @Mock
    private FindingService findingService;

    @Mock
    private OrganizationContext organizationContext;

    private FindingBulkDueDateService bulkDueDateService;

    @BeforeEach
    void setUp() {
        bulkDueDateService = new FindingBulkDueDateService(
                findingRepository,
                findingService,
                organizationContext);
    }

    @Test
    void deberiaActualizarEnElOrdenSolicitadoYConservarElAislamiento() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);

        Finding first = finding(
                FIRST_ID,
                "Primer hallazgo",
                FindingSeverity.HIGH,
                FindingStatus.OPEN);

        Finding second = finding(
                SECOND_ID,
                "Segundo hallazgo",
                FindingSeverity.MEDIUM,
                FindingStatus.IN_PROGRESS);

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
                first.severity(),
                TARGET_DUE_AT))
                .thenReturn(first.withDueAt(TARGET_DUE_AT));

        when(findingService.update(
                SECOND_ID,
                second.title(),
                second.description(),
                second.severity(),
                TARGET_DUE_AT))
                .thenReturn(second.withDueAt(TARGET_DUE_AT));

        List<Finding> result = bulkDueDateService.updateDueDates(
                requestedIds,
                TARGET_DUE_AT);

        assertEquals(2, result.size());
        assertEquals(FIRST_ID, result.get(0).id());
        assertEquals(SECOND_ID, result.get(1).id());
        assertEquals(TARGET_DUE_AT, result.get(0).dueAt());
        assertEquals(TARGET_DUE_AT, result.get(1).dueAt());

        verify(findingRepository).findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID);
        verify(findingService).update(
                FIRST_ID,
                first.title(),
                first.description(),
                first.severity(),
                TARGET_DUE_AT);
        verify(findingService).update(
                SECOND_ID,
                second.title(),
                second.description(),
                second.severity(),
                TARGET_DUE_AT);
    }

    @Test
    void noDeberiaConsultarElRepositorioSiHayIdsDuplicados() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bulkDueDateService.updateDueDates(
                        List.of(FIRST_ID, FIRST_ID),
                        TARGET_DUE_AT));

        verifyNoInteractions(
                organizationContext,
                findingRepository,
                findingService);
    }

    @Test
    void noDeberiaActualizarSiFaltaUnHallazgoDeLaOrganizacion() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);

        when(findingRepository.findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(
                        new FindingEntity(
                                finding(
                                        FIRST_ID,
                                        "Primer hallazgo",
                                        FindingSeverity.HIGH,
                                        FindingStatus.OPEN),
                                ORGANIZATION_ID)));

        assertThrows(
                FindingNotFoundException.class,
                () -> bulkDueDateService.updateDueDates(
                        requestedIds,
                        TARGET_DUE_AT));

        verifyNoInteractions(findingService);
    }

    @Test
    void deberiaEliminarLasFechasLimiteEnElOrdenSolicitado() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);
        Finding first = finding(
                FIRST_ID,
                "Primer hallazgo",
                FindingSeverity.HIGH,
                FindingStatus.OPEN).withDueAt(TARGET_DUE_AT);
        Finding second = finding(
                SECOND_ID,
                "Segundo hallazgo",
                FindingSeverity.MEDIUM,
                FindingStatus.IN_PROGRESS).withDueAt(TARGET_DUE_AT);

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
                first.severity(),
                null))
                .thenReturn(first.withDueAt(null));
        when(findingService.update(
                SECOND_ID,
                second.title(),
                second.description(),
                second.severity(),
                null))
                .thenReturn(second.withDueAt(null));

        List<Finding> result = bulkDueDateService.updateDueDates(
                requestedIds,
                null);

        assertEquals(2, result.size());
        assertEquals(FIRST_ID, result.get(0).id());
        assertEquals(SECOND_ID, result.get(1).id());
        assertNull(result.get(0).dueAt());
        assertNull(result.get(1).dueAt());
        verify(findingService).update(
                FIRST_ID,
                first.title(),
                first.description(),
                first.severity(),
                null);
        verify(findingService).update(
                SECOND_ID,
                second.title(),
                second.description(),
                second.severity(),
                null);
    }

    private Finding finding(
            UUID id,
            String title,
            FindingSeverity severity,
            FindingStatus status) {
        return new Finding(
                id,
                title,
                "Descripción del hallazgo",
                severity,
                status,
                CREATED_AT,
                CREATED_AT,
                null,
                null);
    }
}
