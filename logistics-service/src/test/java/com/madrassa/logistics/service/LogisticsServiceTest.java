package com.madrassa.logistics.service;

import com.madrassa.common.enums.CollectionStatus;
import com.madrassa.common.enums.ItemCondition;
import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.logistics.client.AllocateQuantityRequest;
import com.madrassa.logistics.client.DonationClient;
import com.madrassa.logistics.client.DonationInfo;
import com.madrassa.logistics.dto.CollectionResponse;
import com.madrassa.logistics.dto.ConfirmReceptionRequest;
import com.madrassa.logistics.dto.CreateCollectionRequest;
import com.madrassa.logistics.dto.CreateDistributionRequest;
import com.madrassa.logistics.dto.DistributionResponse;
import com.madrassa.logistics.dto.ReportDeliveryIssueRequest;
import com.madrassa.logistics.dto.ResolveDeliveryIssueRequest;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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
    void planCollection_compensatesDonationsWhenTimeoutOrSaveFails() {
        UUID d1 = UUID.randomUUID();
        doThrow(ApiException.unavailable("timeout")).when(donationClient).markInCollection(d1);

        ApiException ex = assertThrows(ApiException.class, () -> service.planCollection(logisticsUser(),
                new CreateCollectionRequest("Collecte Agadir", LocalDateTime.now().plusDays(1),
                        "Agadir", Set.of(d1))));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        // Compensation Saga : relache le don au cas ou donation-service avait committe avant le timeout
        verify(donationClient).releaseFromCollection(d1);
        verify(collectionRepository, never()).save(any());
    }

    @Test
    void createDistribution_compensatesDeallocateWhenSaveFails() {
        UUID donationId = UUID.randomUUID();
        when(donationClient.getById(donationId)).thenReturn(new DonationInfo(
                donationId, null, 20, 20, 0, 20, 0, MaterialDonationStatus.COLLECTED));
        when(distributionRepository.sumAllocatedByDonationId(donationId)).thenReturn(0);
        when(distributionRepository.save(any(Distribution.class))).thenThrow(new RuntimeException("DB error"));

        assertThrows(RuntimeException.class, () -> service.createDistribution(
                new CreateDistributionRequest(donationId, null, structureId, 7, "MATERIAL_DONATION")));

        verify(donationClient).allocate(eq(donationId), eq(new AllocateQuantityRequest(7)));
        verify(donationClient).deallocate(eq(donationId), eq(new AllocateQuantityRequest(7)));
    }

    @Test
    void planCollection_rejectsDonationAlreadyInActiveCollection() {
        UUID d1 = UUID.randomUUID();
        when(collectionRepository.existsActiveCollectionForDonation(d1)).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class, () -> service.planCollection(logisticsUser(),
                new CreateCollectionRequest("Collecte doublon", LocalDateTime.now().plusDays(1),
                        "Rabat", Set.of(d1))));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(donationClient, never()).markInCollection(any());
        verify(collectionRepository, never()).save(any());
    }

    @Test
    void createDistribution_snapshotsDonationDetailsForBeneficiaryDisplay() {
        UUID donationId = UUID.randomUUID();
        UUID needId = UUID.randomUUID();
        when(donationClient.getById(donationId)).thenReturn(new DonationInfo(
                donationId, needId, 10, 10, 0, 10, 0, MaterialDonationStatus.COLLECTED,
                "Cartables complets CP", ItemCondition.NEW, "Agadir", "Avec trousses incluses"));
        when(distributionRepository.sumAllocatedByDonationId(donationId)).thenReturn(0);
        when(distributionRepository.save(any(Distribution.class))).thenAnswer(inv -> {
            Distribution d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        DistributionResponse res = service.createDistribution(
                new CreateDistributionRequest(donationId, needId, structureId, 6, "MATERIAL_DONATION"));

        assertEquals("Cartables complets CP", res.donationDescription());
        assertEquals("NEW", res.donationCondition());
        assertEquals("Agadir", res.donationPickupCity());
        assertEquals("Avec trousses incluses", res.donationNotes());
    }

    @Test
    void startAndCompleteCollection_syncsDonationsToCollected() {
        UUID id = UUID.randomUUID();
        UUID d1 = UUID.randomUUID();
        CollectionOperation op = new CollectionOperation();
        op.setId(id);
        op.setTitle("Tournee");
        op.setPickupZone("Rabat");
        op.setScheduledDate(LocalDateTime.now());
        op.setCoordinatorId(coordinatorId);
        op.setDonationIds(Set.of(d1));
        when(collectionRepository.findById(id)).thenReturn(Optional.of(op));
        when(collectionRepository.save(any(CollectionOperation.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(CollectionStatus.IN_PROGRESS, service.startCollection(id).status());
        assertEquals(CollectionStatus.COMPLETED, service.completeCollection(id).status());
        verify(donationClient).markCollected(d1);

        ApiException ex = assertThrows(ApiException.class, () -> service.cancelCollection(id));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void cancelCollection_releasesDonationsBackToAccepted() {
        UUID id = UUID.randomUUID();
        UUID d1 = UUID.randomUUID();
        CollectionOperation op = new CollectionOperation();
        op.setId(id);
        op.setTitle("Tournee annulee");
        op.setPickupZone("Fes");
        op.setScheduledDate(LocalDateTime.now());
        op.setCoordinatorId(coordinatorId);
        op.setDonationIds(Set.of(d1));
        when(collectionRepository.findById(id)).thenReturn(Optional.of(op));
        when(collectionRepository.save(any(CollectionOperation.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(CollectionStatus.CANCELLED, service.cancelCollection(id).status());
        verify(donationClient).releaseFromCollection(d1);
    }

    @Test
    void createDistribution_validatesCollectedStatusAndRemainingStock() {
        UUID donationId = UUID.randomUUID();
        UUID needId = UUID.randomUUID();
        DonationInfo collected = new DonationInfo(
                donationId, needId, 40, 30, 5, 25, 0, MaterialDonationStatus.COLLECTED);
        when(donationClient.getById(donationId)).thenReturn(collected);
        when(distributionRepository.sumAllocatedByDonationId(donationId)).thenReturn(5);
        when(distributionRepository.save(any(Distribution.class))).thenAnswer(inv -> {
            Distribution d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        DistributionResponse res = service.createDistribution(
                new CreateDistributionRequest(donationId, needId, structureId, 25, "material_donation"));

        verify(donationClient).allocate(eq(donationId), eq(new AllocateQuantityRequest(25)));
        assertEquals("MATERIAL_DONATION", res.sourceType());
        assertEquals(25, res.allocatedQuantity());
        assertEquals(structureId, res.beneficiaryStructureId());
    }

    @Test
    void createDistribution_rejectsUncollectedDonationAndOverflow() {
        UUID donationId = UUID.randomUUID();
        when(donationClient.getById(donationId)).thenReturn(new DonationInfo(
                donationId, null, 20, 20, 0, 20, 0, MaterialDonationStatus.IN_COLLECTION));

        ApiException notCollected = assertThrows(ApiException.class, () -> service.createDistribution(
                new CreateDistributionRequest(donationId, null, structureId, 10, "MATERIAL_DONATION")));
        assertEquals(HttpStatus.CONFLICT, notCollected.getStatus());

        when(donationClient.getById(donationId)).thenReturn(new DonationInfo(
                donationId, null, 20, 20, 15, 5, 0, MaterialDonationStatus.COLLECTED));
        when(distributionRepository.sumAllocatedByDonationId(donationId)).thenReturn(15);

        ApiException overflow = assertThrows(ApiException.class, () -> service.createDistribution(
                new CreateDistributionRequest(donationId, null, structureId, 8, "MATERIAL_DONATION")));
        assertEquals(HttpStatus.BAD_REQUEST, overflow.getStatus());
        verify(donationClient, never()).allocate(any(), any());
    }

    @Test
    void createDistribution_rejectsPaypalSourceType() {
        ApiException ex = assertThrows(ApiException.class, () -> service.createDistribution(
                new CreateDistributionRequest(UUID.randomUUID(), null, structureId, 10, "PAYPAL_FUNDS")));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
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
        when(distributionRepository.countUnconfirmedByDonationId(donationId)).thenReturn(0L);
        when(donationClient.getById(donationId)).thenReturn(new DonationInfo(
                donationId, needId, 30, 30, 30, 0, 0, MaterialDonationStatus.COLLECTED));

        AuthenticatedUser owner = new AuthenticatedUser(beneficiaryUserId, "BENEFICIARY", structureId, "APPROVED");
        DistributionResponse res = service.confirmReception(distId, owner,
                new ConfirmReceptionRequest(28, "2 cahiers endommages"));

        assertTrue(res.confirmed());
        assertEquals(28, res.confirmation().receivedQuantity());
        verify(donationClient).markDistributed(donationId);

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

    @Test
    void reportAndResolveDeliveryIssue_worksForOwnerBeneficiaryAndLogistics() {
        UUID distId = UUID.randomUUID();
        Distribution dist = new Distribution();
        dist.setId(distId);
        dist.setBeneficiaryStructureId(structureId);
        dist.setAllocatedQuantity(10);
        when(distributionRepository.findById(distId)).thenReturn(Optional.of(dist));
        when(distributionRepository.save(any(Distribution.class))).thenAnswer(inv -> inv.getArgument(0));

        // Un autre etablissement ne peut pas signaler sur cette livraison
        AuthenticatedUser intruder = new AuthenticatedUser(UUID.randomUUID(), "BENEFICIARY", UUID.randomUUID(), "APPROVED");
        ApiException forbidden = assertThrows(ApiException.class, () -> service.reportDeliveryIssue(
                distId, intruder, new ReportDeliveryIssueRequest("NOT_RECEIVED", "Intrus")));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatus());

        // L'etablissement destinataire signale une non-reception
        AuthenticatedUser owner = new AuthenticatedUser(UUID.randomUUID(), "BENEFICIARY", structureId, "APPROVED");
        DistributionResponse reported = service.reportDeliveryIssue(
                distId, owner, new ReportDeliveryIssueRequest("NOT_RECEIVED", "Colis non arrivé à l'école"));
        assertNotNull(reported.issue());
        assertEquals("NOT_RECEIVED", reported.issue().type());
        assertEquals("Colis non arrivé à l'école", reported.issue().comment());
        assertEquals(false, reported.issue().resolved());

        // La logistique repond et resout le signalement
        DistributionResponse resolved = service.resolveDeliveryIssue(
                distId, new ResolveDeliveryIssueRequest("Nouvelle livraison prévue demain matin"));
        assertNotNull(resolved.issue());
        assertTrue(resolved.issue().resolved());
        assertEquals("Nouvelle livraison prévue demain matin", resolved.issue().resolutionNote());
    }
}
