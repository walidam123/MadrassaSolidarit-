package com.madrassa.logistics.service;

import com.madrassa.common.enums.CollectionStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.logistics.client.DonationClient;
import com.madrassa.logistics.dto.CollectionResponse;
import com.madrassa.logistics.dto.ConfirmReceptionRequest;
import com.madrassa.logistics.dto.CreateCollectionRequest;
import com.madrassa.logistics.dto.CreateDistributionRequest;
import com.madrassa.logistics.dto.DistributionResponse;
import com.madrassa.logistics.entity.CollectionOperation;
import com.madrassa.logistics.entity.Distribution;
import com.madrassa.logistics.entity.ReceptionConfirmation;
import com.madrassa.logistics.exception.ApiException;
import com.madrassa.logistics.messaging.DeliveryEventPublisher;
import com.madrassa.logistics.repository.CollectionOperationRepository;
import com.madrassa.logistics.repository.DistributionRepository;
import com.madrassa.logistics.repository.ReceptionConfirmationRepository;
import com.madrassa.logistics.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LogisticsServiceTest {

    @Mock
    private CollectionOperationRepository collectionRepository;
    @Mock
    private DistributionRepository distributionRepository;
    @Mock
    private ReceptionConfirmationRepository confirmationRepository;
    @Mock
    private DonationClient donationClient;
    @Mock
    private DeliveryEventPublisher eventPublisher;

    @InjectMocks
    private LogisticsService service;

    private final UUID coordinatorId = UUID.randomUUID();
    private final UUID structureId = UUID.randomUUID();

    private AuthenticatedUser logisticsUser() {
        return new AuthenticatedUser(coordinatorId, "LOGISTICS", null, null);
    }

    @Test
    void planCollection_marksDonationsInCollection_andSavesPlannedOperation() {
        UUID d1 = UUID.randomUUID();
        UUID d2 = UUID.randomUUID();
        when(collectionRepository.save(any(CollectionOperation.class))).thenAnswer(inv -> {
            CollectionOperation op = inv.getArgument(0);
            op.setId(UUID.randomUUID());
            return op;
        });

        CollectionResponse res = service.planCollection(logisticsUser(),
                new CreateCollectionRequest("Collecte Agadir", LocalDateTime.now().plusDays(1),
                        "Agadir Centre", Set.of(d1, d2)));

        verify(donationClient).markInCollection(d1);
        verify(donationClient).markInCollection(d2);
        assertEquals(CollectionStatus.PLANNED, res.status());
        assertEquals(coordinatorId, res.coordinatorId());
        assertEquals(2, res.donationIds().size());
    }

    @Test
    void startAndCompleteCollection_transitionsThroughValidStates() {
        UUID id = UUID.randomUUID();
        CollectionOperation op = new CollectionOperation();
        op.setId(id);
        op.setTitle("Tournee");
        op.setPickupZone("Rabat");
        op.setScheduledDate(LocalDateTime.now());
        op.setCoordinatorId(coordinatorId);
        when(collectionRepository.findById(id)).thenReturn(Optional.of(op));
        when(collectionRepository.save(any(CollectionOperation.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(CollectionStatus.IN_PROGRESS, service.startCollection(id).status());
        assertEquals(CollectionStatus.COMPLETED, service.completeCollection(id).status());

        ApiException ex = assertThrows(ApiException.class, () -> service.cancelCollection(id));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void createDistribution_savesAllocation() {
        UUID donationId = UUID.randomUUID();
        UUID needId = UUID.randomUUID();
        when(distributionRepository.save(any(Distribution.class))).thenAnswer(inv -> {
            Distribution d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        DistributionResponse res = service.createDistribution(
                new CreateDistributionRequest(donationId, needId, structureId, 25, "material_donation"));

        assertEquals("MATERIAL_DONATION", res.sourceType());
        assertEquals(25, res.allocatedQuantity());
        assertEquals(structureId, res.beneficiaryStructureId());
    }

    @Test
    void confirmReception_byOwnerBeneficiary_savesConfirmationAndPublishesKafkaEvent() {
        UUID distId = UUID.randomUUID();
        UUID donationId = UUID.randomUUID();
        UUID needId = UUID.randomUUID();
        UUID beneficiaryUserId = UUID.randomUUID();

        Distribution dist = new Distribution();
        dist.setId(distId);
        dist.setDonationId(donationId);
        dist.setNeedId(needId);
        dist.setBeneficiaryStructureId(structureId);
        dist.setAllocatedQuantity(30);
        dist.setSourceType("MATERIAL_DONATION");

        when(distributionRepository.findById(distId)).thenReturn(Optional.of(dist));
        when(confirmationRepository.existsByDistributionId(distId)).thenReturn(false);
        when(confirmationRepository.save(any(ReceptionConfirmation.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthenticatedUser owner = new AuthenticatedUser(beneficiaryUserId, "BENEFICIARY", structureId, "APPROVED");
        DistributionResponse res = service.confirmReception(distId, owner,
                new ConfirmReceptionRequest(28, "2 cahiers endommages"));

        assertTrue(res.confirmed());
        assertEquals(28, res.confirmation().receivedQuantity());

        ArgumentCaptor<DeliveryConfirmedEvent> captor = ArgumentCaptor.forClass(DeliveryConfirmedEvent.class);
        verify(eventPublisher).publishAfterCommit(captor.capture());
        DeliveryConfirmedEvent event = captor.getValue();
        assertNotNull(event.eventId());
        assertEquals(distId, event.distributionId());
        assertEquals(donationId, event.donationId());
        assertEquals(needId, event.needId());
        assertEquals(structureId, event.beneficiaryStructureId());
        assertEquals(28, event.receivedQuantity());
        assertEquals(beneficiaryUserId, event.confirmedByUserId());
    }

    @Test
    void confirmReception_byAnotherBeneficiary_isForbidden_RG08() {
        UUID distId = UUID.randomUUID();
        Distribution dist = new Distribution();
        dist.setId(distId);
        dist.setBeneficiaryStructureId(structureId);
        dist.setAllocatedQuantity(10);
        when(distributionRepository.findById(distId)).thenReturn(Optional.of(dist));

        AuthenticatedUser intruder = new AuthenticatedUser(UUID.randomUUID(), "BENEFICIARY", UUID.randomUUID(), "APPROVED");
        ApiException ex = assertThrows(ApiException.class,
                () -> service.confirmReception(distId, intruder, new ConfirmReceptionRequest(10, null)));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(eventPublisher, never()).publishAfterCommit(any());
    }

    @Test
    void confirmReception_byAdmin_isAllowedAsTracedAssistance_RG08() {
        UUID distId = UUID.randomUUID();
        Distribution dist = new Distribution();
        dist.setId(distId);
        dist.setDonationId(UUID.randomUUID());
        dist.setBeneficiaryStructureId(structureId);
        dist.setAllocatedQuantity(10);
        dist.setSourceType("PAYPAL_FUNDS");
        when(distributionRepository.findById(distId)).thenReturn(Optional.of(dist));

        AuthenticatedUser admin = new AuthenticatedUser(UUID.randomUUID(), "ADMIN", null, null);
        DistributionResponse res = service.confirmReception(distId, admin,
                new ConfirmReceptionRequest(10, "Assistance telephonique"));
        assertTrue(res.confirmed());
        verify(eventPublisher).publishAfterCommit(any());
    }

    @Test
    void confirmReception_quantityExceedingAllocated_isBadRequest() {
        UUID distId = UUID.randomUUID();
        Distribution dist = new Distribution();
        dist.setId(distId);
        dist.setBeneficiaryStructureId(structureId);
        dist.setAllocatedQuantity(10);
        when(distributionRepository.findById(distId)).thenReturn(Optional.of(dist));

        AuthenticatedUser owner = new AuthenticatedUser(UUID.randomUUID(), "BENEFICIARY", structureId, "APPROVED");
        ApiException ex = assertThrows(ApiException.class,
                () -> service.confirmReception(distId, owner, new ConfirmReceptionRequest(12, null)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(eventPublisher, never()).publishAfterCommit(any());
    }

    @Test
    void confirmReception_alreadyConfirmed_isConflict() {
        UUID distId = UUID.randomUUID();
        Distribution dist = new Distribution();
        dist.setId(distId);
        dist.setBeneficiaryStructureId(structureId);
        dist.setAllocatedQuantity(10);
        dist.setReceptionConfirmation(new ReceptionConfirmation());
        when(distributionRepository.findById(distId)).thenReturn(Optional.of(dist));

        AuthenticatedUser owner = new AuthenticatedUser(UUID.randomUUID(), "BENEFICIARY", structureId, "APPROVED");
        ApiException ex = assertThrows(ApiException.class,
                () -> service.confirmReception(distId, owner, new ConfirmReceptionRequest(10, null)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(eventPublisher, never()).publishAfterCommit(any());
    }
}
