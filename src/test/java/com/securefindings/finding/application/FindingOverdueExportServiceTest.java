package com.securefindings.finding.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class FindingOverdueExportServiceTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");

    private static final Instant AS_OF = Instant.parse(
            "2026-12-08T10:00:00Z");

    private static final List<FindingStatus> OVERDUE_STATUSES = List.of(
            FindingStatus.OPEN,
            FindingStatus.IN_PROGRESS);

    @Mock
    private FindingRepository findingRepository;

    @Mock
    private OrganizationContext organizationContext;

    private FindingOverdueExportService exportService;

    @BeforeEach
    void setUp() {
        exportService = new FindingOverdueExportService(
                findingRepository,
                organizationContext,
                Clock.fixed(AS_OF, ZoneOffset.UTC));
    }

    @Test
    void deberiaExportarHallazgosVencidosDeLaOrganizacionActual() {
        Finding finding = Finding.create(
                "SQL Injection",
                "Entrada de usuario sin validar",
                FindingSeverity.HIGH,
                null,
                AS_OF.minusSeconds(60));

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);

        when(findingRepository.findByOrganizationIdAndDueAtLessThanEqualAndStatusIn(
                eq(ORGANIZATION_ID),
                eq(AS_OF),
                eq(OVERDUE_STATUSES),
                any(Pageable.class)))
                .thenAnswer(invocation -> {
                    Pageable pageable = invocation.getArgument(3);
                    return new PageImpl<>(
                            List.of(new FindingEntity(finding, ORGANIZATION_ID)),
                            pageable,
                            1L);
                });

        List<Finding> findings = exportService.findForExport();

        assertEquals(1, findings.size());
        assertEquals(finding.id(), findings.get(0).id());
        assertEquals(finding.dueAt(), findings.get(0).dueAt());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(findingRepository).findByOrganizationIdAndDueAtLessThanEqualAndStatusIn(
                eq(ORGANIZATION_ID),
                eq(AS_OF),
                eq(OVERDUE_STATUSES),
                pageableCaptor.capture());

        Pageable pageable = pageableCaptor.getValue();

        assertEquals(0, pageable.getPageNumber());
        assertEquals(
                FindingOverdueExportService.MAX_EXPORT_ROWS + 1,
                pageable.getPageSize());
        assertEquals(
                Sort.Direction.ASC,
                pageable.getSort().getOrderFor("dueAt").getDirection());
        assertEquals(
                Sort.Direction.ASC,
                pageable.getSort().getOrderFor("id").getDirection());
    }

    @Test
    void deberiaAplicarLosFiltrosDeSeveridadYActivoALaExportacion() {
        UUID assetId = UUID.fromString("00000000-0000-0000-0000-000000000101");
        Finding finding = Finding.create(
                "SQL Injection",
                "Entrada de usuario sin validar",
                FindingSeverity.HIGH,
                assetId,
                AS_OF.minusSeconds(60));

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);
        when(findingRepository.findPageOverdueByOrganizationAndFilters(
                eq(ORGANIZATION_ID),
                eq(AS_OF),
                eq(OVERDUE_STATUSES),
                eq(FindingSeverity.HIGH),
                eq(assetId),
                any(Pageable.class)))
                .thenAnswer(invocation -> {
                    Pageable pageable = invocation.getArgument(5);
                    return new PageImpl<>(
                            List.of(new FindingEntity(finding, ORGANIZATION_ID)),
                            pageable,
                            1L);
                });

        List<Finding> findings = exportService.findForExport(FindingSeverity.HIGH, assetId);

        assertEquals(List.of(finding), findings);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(findingRepository).findPageOverdueByOrganizationAndFilters(
                eq(ORGANIZATION_ID),
                eq(AS_OF),
                eq(OVERDUE_STATUSES),
                eq(FindingSeverity.HIGH),
                eq(assetId),
                pageableCaptor.capture());
        assertEquals(
                FindingOverdueExportService.MAX_EXPORT_ROWS + 1,
                pageableCaptor.getValue().getPageSize());
    }

    @Test
    void deberiaRechazarLaExportacionQueSuperaElLimite() {
        Finding finding = Finding.create(
                "Hallazgo vencido",
                "Descripción del hallazgo vencido",
                FindingSeverity.HIGH,
                null,
                AS_OF.minusSeconds(60));

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);

        when(findingRepository.findByOrganizationIdAndDueAtLessThanEqualAndStatusIn(
                eq(ORGANIZATION_ID),
                eq(AS_OF),
                eq(OVERDUE_STATUSES),
                any(Pageable.class)))
                .thenAnswer(invocation -> {
                    Pageable pageable = invocation.getArgument(3);
                    return new PageImpl<>(
                            List.of(new FindingEntity(finding, ORGANIZATION_ID)),
                            pageable,
                            FindingOverdueExportService.MAX_EXPORT_ROWS + 1L);
                });

        FindingExportLimitExceededException exception = assertThrows(
                FindingExportLimitExceededException.class,
                () -> exportService.findForExport());

        assertEquals(
                FindingOverdueExportService.MAX_EXPORT_ROWS,
                exception.maximumRows());
    }
}
