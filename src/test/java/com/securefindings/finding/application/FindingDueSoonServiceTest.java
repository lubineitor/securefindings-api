package com.securefindings.finding.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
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
class FindingDueSoonServiceTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        private static final Instant AS_OF = Instant.parse(
                        "2026-12-09T10:00:00Z");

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
        void deberiaBuscarHallazgosDentroDelRangoYDeLaOrganizacionActual() {
                Instant dueAt = AS_OF.plusSeconds(3L * 24 * 60 * 60);

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH,
                                null,
                                dueAt);

                when(organizationContext.currentOrganizationId())
                                .thenReturn(ORGANIZATION_ID);

                when(findingRepository
                                .findByOrganizationIdAndDueAtGreaterThanAndDueAtLessThanEqualAndStatusIn(
                                                eq(ORGANIZATION_ID),
                                                eq(AS_OF),
                                                eq(AS_OF.plusSeconds(7L * 24 * 60 * 60)),
                                                eq(OPEN_STATUSES),
                                                any(Pageable.class)))
                                .thenAnswer(invocation -> {
                                        Pageable pageable = invocation.getArgument(4);

                                        return new PageImpl<>(
                                                        List.of(new FindingEntity(finding, ORGANIZATION_ID)),
                                                        pageable,
                                                        15L);
                                });

                Page<Finding> result = dueSoonService.findDueSoon(2, 7, 7);

                assertEquals(15, result.getTotalElements());
                assertEquals(1, result.getContent().size());
                assertEquals(finding.id(), result.getContent().get(0).id());
                assertEquals(dueAt, result.getContent().get(0).dueAt());

                ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

                verify(findingRepository)
                                .findByOrganizationIdAndDueAtGreaterThanAndDueAtLessThanEqualAndStatusIn(
                                                eq(ORGANIZATION_ID),
                                                eq(AS_OF),
                                                eq(AS_OF.plusSeconds(7L * 24 * 60 * 60)),
                                                eq(OPEN_STATUSES),
                                                pageableCaptor.capture());

                Pageable pageable = pageableCaptor.getValue();

                assertEquals(2, pageable.getPageNumber());
                assertEquals(7, pageable.getPageSize());
                assertEquals(
                                Sort.Direction.ASC,
                                pageable.getSort().getOrderFor("dueAt").getDirection());
                assertEquals(
                                Sort.Direction.ASC,
                                pageable.getSort().getOrderFor("id").getDirection());
        }

        @Test
        void deberiaRechazarUnRangoSuperiorA90Dias() {
                assertThrows(
                                IllegalArgumentException.class,
                                () -> dueSoonService.findDueSoon(0, 20, 91));

                verifyNoInteractions(organizationContext, findingRepository);
        }
}