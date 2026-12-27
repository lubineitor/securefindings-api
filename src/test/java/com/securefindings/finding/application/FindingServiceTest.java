package com.securefindings.finding.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.persistence.AssetEntity;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.audit.application.AuditService;
import com.securefindings.audit.domain.AuditAction;
import com.securefindings.finding.api.FindingSortDirection;
import com.securefindings.finding.api.FindingSortField;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.domain.FindingSummary;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class FindingServiceTest {

        private static final UUID TEST_ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        @Mock
        private FindingRepository findingRepository;

        @Mock
        private AuditService auditService;

        @Mock
        private OrganizationContext organizationContext;

        @InjectMocks
        private FindingService findingService;

        @Mock
        private AssetRepository assetRepository;

        @BeforeEach
        void configurarOrganizacion() {
                lenient().when(organizationContext.currentOrganizationId())
                                .thenReturn(TEST_ORGANIZATION_ID);
        }

        @Test
        void deberiaCrearYGuardarUnHallazgo() {
                when(findingRepository.save(any(FindingEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Finding finding = findingService.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH);

                assertEquals("SQL Injection", finding.title());
                assertEquals(FindingSeverity.HIGH, finding.severity());
                assertEquals(FindingStatus.OPEN, finding.status());

                verify(findingRepository).save(any(FindingEntity.class));
        }

        @Test
        void deberiaListarLosHallazgosGuardadosDeFormaPaginada() {
                Finding firstFinding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH);

                Finding secondFinding = Finding.create(
                                "XSS",
                                "Contenido sin escapar",
                                FindingSeverity.MEDIUM);

                when(findingRepository.findPageByFilters(
                                eq(TEST_ORGANIZATION_ID),
                                isNull(String.class),
                                isNull(FindingSeverity.class),
                                isNull(FindingStatus.class),
                                isNull(Instant.class),
                                isNull(Instant.class),
                                any(Pageable.class)))
                                .thenReturn(new PageImpl<>(List.of(
                                                new FindingEntity(firstFinding),
                                                new FindingEntity(secondFinding))));

                var findingPage = findingService.findPage(0, 20, null, null);

                assertEquals(
                                List.of(firstFinding, secondFinding),
                                findingPage.getContent());
                assertEquals(2, findingPage.getTotalElements());

                verify(findingRepository).findPageByFilters(
                                eq(TEST_ORGANIZATION_ID),
                                isNull(String.class),
                                isNull(FindingSeverity.class),
                                isNull(FindingStatus.class),
                                isNull(Instant.class),
                                isNull(Instant.class),
                                any(Pageable.class));
        }

        @Test
        void deberiaEncontrarUnHallazgoPorSuIdentificador() {
                Finding finding = Finding.create(
                                "Cross-Site Scripting",
                                "Contenido no escapado correctamente",
                                FindingSeverity.MEDIUM);

                when(findingRepository.findByIdAndOrganizationId(
                                finding.id(),
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(
                                                new FindingEntity(finding)));

                Finding foundFinding = findingService
                                .findById(finding.id())
                                .orElseThrow();

                assertEquals(finding, foundFinding);
        }

        @Test
        void deberiaDevolverResultadoVacioSiElHallazgoNoExiste() {
                UUID id = UUID.randomUUID();

                when(findingRepository.findByIdAndOrganizationId(
                                id,
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.empty());

                assertTrue(findingService.findById(id).isEmpty());
        }

        @Test
        void deberiaLanzarExcepcionSiElHallazgoNoExiste() {
                UUID id = UUID.randomUUID();

                when(findingRepository.findByIdAndOrganizationId(
                                id,
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.empty());

                assertThrows(
                                FindingNotFoundException.class,
                                () -> findingService.getById(id));
        }

        @Test
        void deberiaActualizarElEstadoDeUnHallazgo() {
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH);

                when(findingRepository.findByIdAndOrganizationId(
                                finding.id(),
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(
                                                new FindingEntity(finding)));

                when(findingRepository.save(any(FindingEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Finding updatedFinding = findingService.updateStatus(
                                finding.id(),
                                FindingStatus.RESOLVED);

                assertEquals(finding.id(), updatedFinding.id());
                assertEquals(
                                FindingStatus.RESOLVED,
                                updatedFinding.status());

                verify(findingRepository).save(any(FindingEntity.class));

                verify(auditService).registerStatusChange(
                                eq(finding.id()),
                                eq(FindingStatus.OPEN),
                                eq(FindingStatus.RESOLVED),
                                eq("system"));
        }

        @Test
        void deberiaActualizarLosDatosDeUnHallazgo() {
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Descripción inicial",
                                FindingSeverity.MEDIUM);

                when(findingRepository.findByIdAndOrganizationId(
                                finding.id(),
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(
                                                new FindingEntity(finding)));

                when(findingRepository.save(any(FindingEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Finding updatedFinding = findingService.update(
                                finding.id(),
                                "SQL Injection corregido",
                                "Descripción actualizada",
                                FindingSeverity.HIGH);

                assertEquals(
                                "SQL Injection corregido",
                                updatedFinding.title());

                assertEquals(
                                "Descripción actualizada",
                                updatedFinding.description());

                assertEquals(
                                FindingSeverity.HIGH,
                                updatedFinding.severity());

                verify(findingRepository).save(any(FindingEntity.class));
                verify(auditService).registerSeverityChange(
                                eq(finding.id()),
                                eq(FindingSeverity.MEDIUM),
                                eq(FindingSeverity.HIGH),
                                eq("system"));
        }

        @Test
        void deberiaRegistrarActualizacionGenericaSiLaSeveridadNoCambia() {
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Descripción inicial",
                                FindingSeverity.MEDIUM);

                when(findingRepository.findByIdAndOrganizationId(
                                finding.id(),
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(new FindingEntity(finding)));
                when(findingRepository.save(any(FindingEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                findingService.update(
                                finding.id(),
                                "SQL Injection revisado",
                                "Descripción actualizada",
                                FindingSeverity.MEDIUM);

                verify(auditService).register(
                                eq(finding.id()),
                                eq(AuditAction.UPDATED),
                                eq("system"));
                verify(auditService, never()).registerSeverityChange(
                                any(), any(), any(), any());
                verify(auditService, never()).registerDueDateChange(
                                any(), any(), any(), any());
        }

        @Test
        void deberiaEliminarUnHallazgoExistente() {
                UUID id = UUID.randomUUID();

                when(findingRepository.existsByIdAndOrganizationId(
                                id,
                                TEST_ORGANIZATION_ID))
                                .thenReturn(true);

                findingService.deleteById(id);

                verify(findingRepository)
                                .deleteByIdAndOrganizationId(
                                                id,
                                                TEST_ORGANIZATION_ID);
        }

        @Test
        void deberiaLanzarExcepcionAlEliminarUnHallazgoInexistente() {
                UUID id = UUID.randomUUID();

                when(findingRepository.existsByIdAndOrganizationId(
                                id,
                                TEST_ORGANIZATION_ID))
                                .thenReturn(false);

                assertThrows(
                                FindingNotFoundException.class,
                                () -> findingService.deleteById(id));

                verify(
                                findingRepository,
                                never())
                                .deleteByIdAndOrganizationId(
                                                id,
                                                TEST_ORGANIZATION_ID);
        }

        @Test
        void noDebeEncontrarUnHallazgoDeOtraOrganizacion() {
                UUID organizationB = UUID.fromString(
                                "00000000-0000-0000-0000-000000000002");

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Hallazgo perteneciente a otra organización",
                                FindingSeverity.HIGH);

                when(organizationContext.currentOrganizationId())
                                .thenReturn(organizationB);

                when(findingRepository.findByIdAndOrganizationId(
                                finding.id(),
                                organizationB))
                                .thenReturn(Optional.empty());

                assertTrue(
                                findingService.findById(finding.id()).isEmpty());

                verify(findingRepository)
                                .findByIdAndOrganizationId(
                                                finding.id(),
                                                organizationB);

                verify(findingRepository, never())
                                .findById(finding.id());
        }

        @Test
        void noDebeEliminarUnHallazgoDeOtraOrganizacion() {
                UUID organizationB = UUID.fromString(
                                "00000000-0000-0000-0000-000000000002");

                UUID findingId = UUID.randomUUID();

                when(organizationContext.currentOrganizationId())
                                .thenReturn(organizationB);

                when(findingRepository.existsByIdAndOrganizationId(
                                findingId,
                                organizationB))
                                .thenReturn(false);

                assertThrows(
                                FindingNotFoundException.class,
                                () -> findingService.deleteById(findingId));

                verify(findingRepository)
                                .existsByIdAndOrganizationId(
                                                findingId,
                                                organizationB);

                verify(findingRepository, never())
                                .deleteByIdAndOrganizationId(
                                                findingId,
                                                organizationB);
        }

        @Test
        void deberiaUsarLaOrdenacionPorDefecto() {
                UUID organizationId = UUID.randomUUID();

                when(organizationContext.currentOrganizationId())
                                .thenReturn(organizationId);

                when(findingRepository.findPageByFilters(
                                eq(organizationId),
                                isNull(String.class),
                                isNull(FindingSeverity.class),
                                isNull(FindingStatus.class),
                                isNull(Instant.class),
                                isNull(Instant.class),
                                any(Pageable.class)))
                                .thenReturn(new PageImpl<>(List.of()));

                findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null);

                ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

                verify(findingRepository).findPageByFilters(
                                eq(organizationId),
                                isNull(String.class),
                                isNull(FindingSeverity.class),
                                isNull(FindingStatus.class),
                                isNull(Instant.class),
                                isNull(Instant.class),
                                pageableCaptor.capture());

                Pageable pageable = pageableCaptor.getValue();

                assertEquals(
                                Sort.Direction.DESC,
                                pageable.getSort()
                                                .getOrderFor("createdAt")
                                                .getDirection());

                assertEquals(
                                Sort.Direction.ASC,
                                pageable.getSort()
                                                .getOrderFor("id")
                                                .getDirection());
        }

        @Test
        void deberiaAplicarUnaOrdenacionPersonalizada() {
                UUID organizationId = UUID.randomUUID();

                when(organizationContext.currentOrganizationId())
                                .thenReturn(organizationId);

                when(findingRepository.findPageByFilters(
                                eq(organizationId),
                                isNull(String.class),
                                isNull(FindingSeverity.class),
                                isNull(FindingStatus.class),
                                isNull(Instant.class),
                                isNull(Instant.class),
                                any(Pageable.class)))
                                .thenReturn(new PageImpl<>(List.of()));

                findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.TITLE,
                                FindingSortDirection.ASC);

                ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

                verify(findingRepository).findPageByFilters(
                                eq(organizationId),
                                isNull(String.class),
                                isNull(FindingSeverity.class),
                                isNull(FindingStatus.class),
                                isNull(Instant.class),
                                isNull(Instant.class),
                                pageableCaptor.capture());

                Pageable pageable = pageableCaptor.getValue();

                assertEquals(
                                Sort.Direction.ASC,
                                pageable.getSort()
                                                .getOrderFor("title")
                                                .getDirection());

                assertEquals(
                                Sort.Direction.ASC,
                                pageable.getSort()
                                                .getOrderFor("id")
                                                .getDirection());
        }

        @Test
        void deberiaRechazarUnaTransicionDeEstadoInvalida() {

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH)
                                .withStatus(FindingStatus.RESOLVED);

                when(findingRepository.findByIdAndOrganizationId(
                                finding.id(),
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(
                                                new FindingEntity(finding)));

                assertThrows(
                                FindingStatusTransitionException.class,
                                () -> findingService.updateStatus(
                                                finding.id(),
                                                FindingStatus.FALSE_POSITIVE));

                verify(findingRepository, never())
                                .save(any(FindingEntity.class));

                verifyNoInteractions(auditService);
        }

        @Test
        void deberiaAplicarElRangoDeFechaDeCreacionEnLaConsulta() {
                Instant createdFrom = Instant.parse("2026-10-01T00:00:00Z");
                Instant createdTo = Instant.parse("2026-10-17T23:59:59Z");

                when(findingRepository.findPageByFilters(
                                eq(TEST_ORGANIZATION_ID),
                                isNull(String.class),
                                isNull(FindingSeverity.class),
                                isNull(FindingStatus.class),
                                eq(createdFrom),
                                eq(createdTo),
                                any(Pageable.class)))
                                .thenReturn(new PageImpl<>(List.of()));

                findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC,
                                createdFrom,
                                createdTo);

                verify(findingRepository).findPageByFilters(
                                eq(TEST_ORGANIZATION_ID),
                                isNull(String.class),
                                isNull(FindingSeverity.class),
                                isNull(FindingStatus.class),
                                eq(createdFrom),
                                eq(createdTo),
                                any(Pageable.class));
        }

        @Test
        void deberiaResumirLosHallazgosDeLaOrganizacionActual() {
                FindingRepository.StatusCountProjection openCount = mock(FindingRepository.StatusCountProjection.class);
                when(openCount.getStatus()).thenReturn(FindingStatus.OPEN);
                when(openCount.getTotal()).thenReturn(2L);

                FindingRepository.SeverityCountProjection highCount = mock(
                                FindingRepository.SeverityCountProjection.class);
                when(highCount.getSeverity()).thenReturn(FindingSeverity.HIGH);
                when(highCount.getTotal()).thenReturn(2L);

                Instant createdFrom = Instant.parse("2026-10-01T00:00:00Z");
                Instant createdTo = Instant.parse("2026-10-19T23:59:59Z");

                when(findingRepository.countStatusesByOrganization(
                                eq(TEST_ORGANIZATION_ID),
                                eq(createdFrom),
                                eq(createdTo)))
                                .thenReturn(List.of(openCount));

                when(findingRepository.countSeveritiesByOrganization(
                                eq(TEST_ORGANIZATION_ID),
                                eq(createdFrom),
                                eq(createdTo)))
                                .thenReturn(List.of(highCount));

                FindingSummary summary = findingService.getSummary(createdFrom, createdTo);

                assertEquals(2L, summary.total());
                assertEquals(2L, summary.byStatus().get(FindingStatus.OPEN));
                assertEquals(0L, summary.byStatus().get(FindingStatus.IN_PROGRESS));
                assertEquals(2L, summary.bySeverity().get(FindingSeverity.HIGH));
                assertEquals(0L, summary.bySeverity().get(FindingSeverity.LOW));

                verify(findingRepository).countStatusesByOrganization(
                                eq(TEST_ORGANIZATION_ID),
                                eq(createdFrom),
                                eq(createdTo));

                verify(findingRepository).countSeveritiesByOrganization(
                                eq(TEST_ORGANIZATION_ID),
                                eq(createdFrom),
                                eq(createdTo));
        }

        @Test
        void deberiaRechazarUnIntervaloDeResumenInvertido() {
                Instant createdFrom = Instant.parse("2026-10-10T00:00:00Z");
                Instant createdTo = Instant.parse("2026-10-01T00:00:00Z");

                assertThrows(
                                IllegalArgumentException.class,
                                () -> findingService.getSummary(createdFrom, createdTo));

                verifyNoInteractions(organizationContext, findingRepository);
        }

        @Test
        void deberiaExportarHallazgosFiltradosDeLaOrganizacionActual() {
                Instant createdFrom = Instant.parse("2026-10-01T00:00:00Z");
                Instant createdTo = Instant.parse("2026-10-19T23:59:59Z");
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH);

                when(findingRepository.findPageByFilters(
                                eq(TEST_ORGANIZATION_ID),
                                eq("SQL"),
                                eq(FindingSeverity.HIGH),
                                eq(FindingStatus.OPEN),
                                eq(createdFrom),
                                eq(createdTo),
                                any(Pageable.class)))
                                .thenReturn(new PageImpl<>(
                                                List.of(new FindingEntity(finding)),
                                                PageRequest.of(0, FindingService.MAX_EXPORT_ROWS + 1),
                                                1));

                List<Finding> exportedFindings = findingService.findForExport(
                                " SQL ",
                                FindingSeverity.HIGH,
                                FindingStatus.OPEN,
                                createdFrom,
                                createdTo);

                assertEquals(List.of(finding), exportedFindings);

                ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
                verify(findingRepository).findPageByFilters(
                                eq(TEST_ORGANIZATION_ID),
                                eq("SQL"),
                                eq(FindingSeverity.HIGH),
                                eq(FindingStatus.OPEN),
                                eq(createdFrom),
                                eq(createdTo),
                                pageableCaptor.capture());

                assertEquals(
                                FindingService.MAX_EXPORT_ROWS + 1,
                                pageableCaptor.getValue().getPageSize());
                assertEquals(
                                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")),
                                pageableCaptor.getValue().getSort());
        }

        @Test
        void deberiaRechazarUnaExportacionQueSupereElLimite() {
                when(findingRepository.findPageByFilters(
                                eq(TEST_ORGANIZATION_ID),
                                isNull(String.class),
                                isNull(FindingSeverity.class),
                                isNull(FindingStatus.class),
                                isNull(Instant.class),
                                isNull(Instant.class),
                                any(Pageable.class)))
                                .thenReturn(new PageImpl<>(
                                                List.of(),
                                                PageRequest.of(0, FindingService.MAX_EXPORT_ROWS + 1),
                                                FindingService.MAX_EXPORT_ROWS + 1));

                assertThrows(
                                FindingExportLimitExceededException.class,
                                () -> findingService.findForExport(
                                                null,
                                                null,
                                                null,
                                                null,
                                                null));
        }

        @Test
        void noDeberiaGuardarNiAuditarSiElActivoYaEstaAsociado() {
                UUID assetId = UUID.randomUUID();
                Finding current = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH,
                                assetId);

                when(findingRepository.findByIdAndOrganizationId(
                                current.id(),
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(new FindingEntity(
                                                current,
                                                TEST_ORGANIZATION_ID)));

                Finding unchanged = findingService.updateAsset(
                                current.id(),
                                assetId);

                assertEquals(current, unchanged);
                verify(findingRepository, never()).save(any(FindingEntity.class));
                verifyNoInteractions(assetRepository, auditService);
        }

        @Test
        void deberiaAuditarLaAsociacionDeUnActivo() {
                UUID assetId = UUID.randomUUID();
                Finding current = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH,
                                null);
                AssetEntity asset = mock(AssetEntity.class);

                when(findingRepository.findByIdAndOrganizationId(
                                current.id(),
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(new FindingEntity(
                                                current,
                                                TEST_ORGANIZATION_ID)));
                when(assetRepository.findByIdAndOrganizationId(
                                assetId,
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(asset));
                when(asset.getStatus()).thenReturn(AssetStatus.ACTIVE);
                when(findingRepository.save(any(FindingEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Finding updated = findingService.updateAsset(current.id(), assetId);

                assertEquals(assetId, updated.assetId());
                verify(auditService).registerAssetLinkChange(
                                eq(current.id()),
                                isNull(UUID.class),
                                eq(assetId),
                                eq("system"));
        }

        @Test
        void deberiaAuditarLaDesvinculacionDeUnActivo() {
                UUID assetId = UUID.randomUUID();
                Finding current = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH,
                                assetId);

                when(findingRepository.findByIdAndOrganizationId(
                                current.id(),
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(new FindingEntity(
                                                current,
                                                TEST_ORGANIZATION_ID)));
                when(findingRepository.save(any(FindingEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Finding updated = findingService.updateAsset(current.id(), null);

                assertNull(updated.assetId());
                verify(auditService).registerAssetLinkChange(
                                eq(current.id()),
                                eq(assetId),
                                isNull(UUID.class),
                                eq("system"));
                verifyNoInteractions(assetRepository);
        }

        @Test
        void deberiaFiltrarLaExportacionPorActivo() {
                Instant createdFrom = Instant.parse("2026-10-01T00:00:00Z");
                Instant createdTo = Instant.parse("2026-10-19T23:59:59Z");
                UUID assetId = UUID.randomUUID();

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH,
                                assetId);

                when(findingRepository.findPageByFiltersAndAssetId(
                                eq(TEST_ORGANIZATION_ID),
                                eq("SQL"),
                                eq(FindingSeverity.HIGH),
                                eq(FindingStatus.OPEN),
                                eq(createdFrom),
                                eq(createdTo),
                                eq(assetId),
                                any(Pageable.class)))
                                .thenReturn(new PageImpl<>(
                                                List.of(new FindingEntity(finding, TEST_ORGANIZATION_ID)),
                                                PageRequest.of(0, FindingService.MAX_EXPORT_ROWS + 1),
                                                1));

                List<Finding> exportedFindings = findingService.findForExport(
                                " SQL ",
                                FindingSeverity.HIGH,
                                FindingStatus.OPEN,
                                createdFrom,
                                createdTo,
                                assetId);

                assertEquals(List.of(finding), exportedFindings);

                verify(findingRepository).findPageByFiltersAndAssetId(
                                eq(TEST_ORGANIZATION_ID),
                                eq("SQL"),
                                eq(FindingSeverity.HIGH),
                                eq(FindingStatus.OPEN),
                                eq(createdFrom),
                                eq(createdTo),
                                eq(assetId),
                                any(Pageable.class));
        }

        @Test
        void deberiaResumirLosHallazgosDeUnActivo() {
                UUID assetId = UUID.randomUUID();
                Instant createdFrom = Instant.parse("2026-10-01T00:00:00Z");
                Instant createdTo = Instant.parse("2026-10-19T23:59:59Z");

                FindingRepository.StatusCountProjection openCount = mock(FindingRepository.StatusCountProjection.class);
                when(openCount.getStatus()).thenReturn(FindingStatus.OPEN);
                when(openCount.getTotal()).thenReturn(1L);

                FindingRepository.SeverityCountProjection highCount = mock(
                                FindingRepository.SeverityCountProjection.class);
                when(highCount.getSeverity()).thenReturn(FindingSeverity.HIGH);
                when(highCount.getTotal()).thenReturn(1L);

                when(findingRepository.countStatusesByOrganizationAndAssetId(
                                eq(TEST_ORGANIZATION_ID),
                                eq(assetId),
                                eq(createdFrom),
                                eq(createdTo)))
                                .thenReturn(List.of(openCount));

                when(findingRepository.countSeveritiesByOrganizationAndAssetId(
                                eq(TEST_ORGANIZATION_ID),
                                eq(assetId),
                                eq(createdFrom),
                                eq(createdTo)))
                                .thenReturn(List.of(highCount));

                FindingSummary summary = findingService.getSummary(
                                createdFrom,
                                createdTo,
                                assetId);

                assertEquals(1L, summary.total());
                assertEquals(1L, summary.byStatus().get(FindingStatus.OPEN));
                assertEquals(0L, summary.byStatus().get(FindingStatus.IN_PROGRESS));
                assertEquals(1L, summary.bySeverity().get(FindingSeverity.HIGH));
                assertEquals(0L, summary.bySeverity().get(FindingSeverity.LOW));

                verify(findingRepository).countStatusesByOrganizationAndAssetId(
                                TEST_ORGANIZATION_ID,
                                assetId,
                                createdFrom,
                                createdTo);

                verify(findingRepository).countSeveritiesByOrganizationAndAssetId(
                                TEST_ORGANIZATION_ID,
                                assetId,
                                createdFrom,
                                createdTo);
        }

        @Test
        void deberiaCrearUnHallazgoConFechaLimite() {
                Instant dueAt = Instant.parse("2026-12-01T09:00:00Z");

                when(findingRepository.save(any(FindingEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Finding finding = findingService.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH,
                                null,
                                dueAt);

                assertEquals(dueAt, finding.dueAt());
                verify(findingRepository).save(any(FindingEntity.class));
        }

        @Test
        void deberiaActualizarLaFechaLimiteDeUnHallazgo() {
                Instant previousDueAt = Instant.parse("2026-11-20T09:00:00Z");
                Instant newDueAt = Instant.parse("2026-12-01T09:00:00Z");

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH,
                                null,
                                previousDueAt);

                when(findingRepository.findByIdAndOrganizationId(
                                finding.id(),
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(new FindingEntity(
                                                finding,
                                                TEST_ORGANIZATION_ID)));

                when(findingRepository.save(any(FindingEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Finding updatedFinding = findingService.update(
                                finding.id(),
                                finding.title(),
                                finding.description(),
                                finding.severity(),
                                newDueAt);

                assertEquals(newDueAt, updatedFinding.dueAt());
                verify(findingRepository).save(any(FindingEntity.class));
                verify(auditService).registerDueDateChange(
                                eq(finding.id()),
                                eq(previousDueAt),
                                eq(newDueAt),
                                eq("system"));
        }

        @Test
        void deberiaAuditarPorSeparadoLosCambiosDeSeveridadYFechaLimite() {
                Instant dueAt = Instant.parse("2026-12-01T09:00:00Z");
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.MEDIUM,
                                null,
                                null);

                when(findingRepository.findByIdAndOrganizationId(
                                finding.id(),
                                TEST_ORGANIZATION_ID))
                                .thenReturn(Optional.of(new FindingEntity(
                                                finding,
                                                TEST_ORGANIZATION_ID)));
                when(findingRepository.save(any(FindingEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                findingService.update(
                                finding.id(),
                                finding.title(),
                                finding.description(),
                                FindingSeverity.HIGH,
                                dueAt);

                verify(auditService).registerSeverityChange(
                                eq(finding.id()),
                                eq(FindingSeverity.MEDIUM),
                                eq(FindingSeverity.HIGH),
                                eq("system"));
                verify(auditService).registerDueDateChange(
                                eq(finding.id()),
                                isNull(Instant.class),
                                eq(dueAt),
                                eq("system"));
                verify(auditService, never()).register(
                                eq(finding.id()),
                                eq(AuditAction.UPDATED),
                                eq("system"));
        }
}
