package com.securefindings.finding.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class FindingBulkDeleteServiceTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");
    private static final UUID FIRST_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID SECOND_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    @Mock
    private FindingRepository findingRepository;
    @Mock
    private FindingService findingService;
    @Mock
    private OrganizationContext organizationContext;

    private FindingBulkDeleteService bulkDeleteService;

    @BeforeEach
    void setUp() {
        bulkDeleteService = new FindingBulkDeleteService(
                findingRepository,
                findingService,
                organizationContext);
    }

    @Test
    void deberiaEliminarLosHallazgosEnElOrdenSolicitado() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);
        FindingEntity secondEntity = entity(SECOND_ID);
        FindingEntity firstEntity = entity(FIRST_ID);
        when(organizationContext.currentOrganizationId()).thenReturn(ORGANIZATION_ID);
        when(findingRepository.findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(secondEntity, firstEntity));

        List<UUID> deletedIds = bulkDeleteService.delete(requestedIds);

        assertEquals(requestedIds, deletedIds);
        InOrder deletionOrder = inOrder(findingService);
        deletionOrder.verify(findingService).deleteById(FIRST_ID);
        deletionOrder.verify(findingService).deleteById(SECOND_ID);
    }

    @Test
    void noDeberiaEliminarSiFaltaUnHallazgoDeLaOrganizacion() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);
        FindingEntity firstEntity = entity(FIRST_ID);
        when(organizationContext.currentOrganizationId()).thenReturn(ORGANIZATION_ID);
        when(findingRepository.findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(firstEntity));

        assertThrows(
                FindingNotFoundException.class,
                () -> bulkDeleteService.delete(requestedIds));

        verifyNoInteractions(findingService);
    }

    @Test
    void noDeberiaConsultarRepositorioSiHayIdsDuplicados() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bulkDeleteService.delete(List.of(FIRST_ID, FIRST_ID)));

        verifyNoInteractions(
                organizationContext,
                findingRepository,
                findingService);
    }

    @Test
    void deberiaRechazarUnaListaVacia() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bulkDeleteService.delete(List.of()));

        verifyNoInteractions(
                organizationContext,
                findingRepository,
                findingService);
    }

    @Test
    void deberiaRechazarMasDeCienHallazgos() {
        List<UUID> findingIds = new ArrayList<>();
        for (int index = 0; index <= FindingBulkDeleteService.MAX_ITEMS; index++) {
            findingIds.add(UUID.randomUUID());
        }

        assertThrows(
                IllegalArgumentException.class,
                () -> bulkDeleteService.delete(findingIds));

        verifyNoInteractions(
                organizationContext,
                findingRepository,
                findingService);
    }

    private FindingEntity entity(UUID id) {
        FindingEntity entity = mock(FindingEntity.class);
        when(entity.getId()).thenReturn(id);
        return entity;
    }
}
