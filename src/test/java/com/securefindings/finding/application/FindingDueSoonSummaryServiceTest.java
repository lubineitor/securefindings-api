package com.securefindings.finding.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.securefindings.finding.domain.FindingDueSoonSummary;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class FindingDueSoonSummaryServiceTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");

    private static final Instant AS_OF = Instant.parse(
            "2026-12-09T10:00:00Z");

    private static final Instant DUE_AT_UNTIL = AS_OF.plusSeconds(7L * 24 * 60 * 60);

    private static final List<FindingStatus> OPEN_STATUSES = List.of(
            FindingStatus.OPEN,
            FindingStatus.IN_PROGRESS);

    @Mock
    private FindingRepository findingRepository;

    @Mock
    private OrganizationContext organizationContext;

    private FindingDueSoonService dueSoonService;

    @BeforeEach
    void setUp() {
        dueSoonService = new FindingDueSoonService(
                findingRepository,
                organizationContext,
                Clock.fixed(AS_OF, ZoneOffset.UTC));
    }

    @Test
    void deberiaAgruparLosHallazgosPorEstadoYSeveridad() {
        FindingRepository.DueSoonCountProjection openHigh = mock(
                FindingRepository.DueSoonCountProjection.class);

        when(openHigh.getStatus()).thenReturn(FindingStatus.OPEN);
        when(openHigh.getSeverity()).thenReturn(FindingSeverity.HIGH);
        when(openHigh.getTotal()).thenReturn(1L);

        FindingRepository.DueSoonCountProjection inProgressMedium = mock(
                FindingRepository.DueSoonCountProjection.class);

        when(inProgressMedium.getStatus())
                .thenReturn(FindingStatus.IN_PROGRESS);
        when(inProgressMedium.getSeverity())
                .thenReturn(FindingSeverity.MEDIUM);
        when(inProgressMedium.getTotal()).thenReturn(2L);

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);

        when(findingRepository.countDueSoonByOrganizationAndStatuses(
                ORGANIZATION_ID,
                AS_OF,
                DUE_AT_UNTIL,
                OPEN_STATUSES))
                .thenReturn(List.of(openHigh, inProgressMedium));

        FindingDueSoonSummary summary = dueSoonService.getDueSoonSummary(7);

        assertEquals(AS_OF, summary.asOf());
        assertEquals(DUE_AT_UNTIL, summary.dueAtUntil());
        assertEquals(3L, summary.total());

        assertEquals(1L, summary.byStatus().get(FindingStatus.OPEN));
        assertEquals(2L, summary.byStatus().get(FindingStatus.IN_PROGRESS));
        assertEquals(0L, summary.byStatus().get(FindingStatus.RESOLVED));
        assertEquals(
                0L,
                summary.byStatus().get(FindingStatus.FALSE_POSITIVE));

        assertEquals(1L, summary.bySeverity().get(FindingSeverity.HIGH));
        assertEquals(2L, summary.bySeverity().get(FindingSeverity.MEDIUM));
        assertEquals(0L, summary.bySeverity().get(FindingSeverity.LOW));
        assertEquals(
                0L,
                summary.bySeverity().get(FindingSeverity.CRITICAL));

        verify(findingRepository).countDueSoonByOrganizationAndStatuses(
                ORGANIZATION_ID,
                AS_OF,
                DUE_AT_UNTIL,
                OPEN_STATUSES);
    }

    @Test
    void deberiaDevolverRecuentosCeroCuandoNoHayHallazgos() {
        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);

        when(findingRepository.countDueSoonByOrganizationAndStatuses(
                ORGANIZATION_ID,
                AS_OF,
                DUE_AT_UNTIL,
                OPEN_STATUSES))
                .thenReturn(List.of());

        FindingDueSoonSummary summary = dueSoonService.getDueSoonSummary(7);

        assertEquals(0L, summary.total());

        for (FindingStatus status : FindingStatus.values()) {
            assertEquals(0L, summary.byStatus().get(status));
        }

        for (FindingSeverity severity : FindingSeverity.values()) {
            assertEquals(0L, summary.bySeverity().get(severity));
        }
    }

    @Test
    void deberiaRechazarUnaVentanaSuperiorA90Dias() {
        assertThrows(
                IllegalArgumentException.class,
                () -> dueSoonService.getDueSoonSummary(91));

        verifyNoInteractions(organizationContext, findingRepository);
    }
}