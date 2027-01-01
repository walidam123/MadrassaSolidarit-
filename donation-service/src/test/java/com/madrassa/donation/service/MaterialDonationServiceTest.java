package com.madrassa.donation.service;

import com.madrassa.common.enums.ItemCondition;
import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.common.enums.NeedStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.donation.client.NeedInfo;
import com.madrassa.donation.client.NeedVerificationService;
import com.madrassa.donation.dto.MaterialDonationRequest;
import com.madrassa.donation.dto.MaterialDonationResponse;
import com.madrassa.donation.entity.MaterialDonation;
import com.madrassa.donation.exception.ApiException;
import com.madrassa.donation.messaging.MaterialEventPublisher;
import com.madrassa.donation.repository.MaterialDonationRepository;
import com.madrassa.donation.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaterialDonationServiceTest {

    @Mock
    private MaterialDonationRepository repository;
    @Mock
    private NeedVerificationService needVerification;
    @Mock
    private MaterialEventPublisher eventPublisher;
    @InjectMocks
    private MaterialDonationService service;

    private final AuthenticatedUser donor = new AuthenticatedUser(UUID.randomUUID(), "DONOR", null, null);

    private MaterialDonationRequest request(UUID needId, UUID categoryId) {
        return new MaterialDonationRequest(needId, categoryId, "Cahiers 96p", ItemCondition.NEW, 40,
                "Agadir", null);
    }

    @Test
    void propose_linkedToNeed_inheritsCategoryFromNeedEvenWhenNullInRequest() {
        UUID needId = UUID.randomUUID();
        UUID needCategoryId = UUID.randomUUID();
        when(needVerification.requireDonatable(needId)).thenReturn(new NeedInfo(
                needId, NeedStatus.OPEN, false, null, null, 40, "Cahiers CP", "Ecole Atlas", needCategoryId));
        when(repository.save(any(MaterialDonation.class))).thenAnswer(inv -> {
            MaterialDonation d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        MaterialDonationResponse res = service.propose(donor, request(needId, null));

        verify(needVerification).requireDonatable(needId);
        verify(eventPublisher).publishAfterCommit(any());
        assertEquals(MaterialDonationStatus.PROPOSED, res.status());
        assertEquals(needId, res.needId());
        assertEquals(needCategoryId, res.categoryId());
        assertEquals(40, res.proposedQuantity());
        assertNull(res.acceptedQuantity());
    }

    @Test
    void propose_freeDonationWithoutCategory_isBadRequest() {
        ApiException ex = assertThrows(ApiException.class, () -> service.propose(donor, request(null, null)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(repository, never()).save(any());
    }

    @Test
    void propose_freeDonation_skipsNeedVerification() {
        when(repository.save(any(MaterialDonation.class))).thenAnswer(inv -> inv.getArgument(0));
        service.propose(donor, request(null, UUID.randomUUID()));
        verify(needVerification, never()).requireDonatable(any());
    }

    @Test
    void propose_whenNeedRejected_savesNothing() {
        UUID needId = UUID.randomUUID();
        when(needVerification.requireDonatable(needId)).thenThrow(ApiException.conflict("clos"));
        assertThrows(ApiException.class, () -> service.propose(donor, request(needId, UUID.randomUUID())));
        verify(repository, never()).save(any());
    }

    @Test
    void accept_quantityAboveProposed_isRejected_RG02() {
        MaterialDonation d = new MaterialDonation();
        d.setProposedQuantity(10);
        assertThrows(IllegalArgumentException.class, () -> d.accept(11));
        d.accept(10);
        assertEquals(MaterialDonationStatus.ACCEPTED, d.getStatus());
    }

    @Test
    void allocate_decrementsRemainingQuantityAndRejectsOverflow() {
        UUID donationId = UUID.randomUUID();
        MaterialDonation d = new MaterialDonation();
        d.setId(donationId);
        d.setProposedQuantity(20);
        d.accept(20);
        d.setStatus(MaterialDonationStatus.COLLECTED);

        when(repository.findById(donationId)).thenReturn(Optional.of(d));
        when(repository.save(any(MaterialDonation.class))).thenAnswer(inv -> inv.getArgument(0));

        MaterialDonationResponse r1 = service.allocate(donationId, 12);
        assertEquals(12, r1.allocatedQuantity());
        assertEquals(8, r1.remainingQuantity());

        // Deuxieme affectation partielle de 5 : il reste 3 unites sur les 20 initiales
        MaterialDonationResponse r2 = service.allocate(donationId, 5);
        assertEquals(17, r2.allocatedQuantity());
        assertEquals(3, r2.remainingQuantity());

        ApiException overflow = assertThrows(ApiException.class, () -> service.allocate(donationId, 4));
        assertEquals(HttpStatus.BAD_REQUEST, overflow.getStatus());

        // Compensation Saga : deallocate(5) restitue le stock de 3 a 8
        MaterialDonationResponse restored = service.deallocate(donationId, 5);
        assertEquals(12, restored.allocatedQuantity());
        assertEquals(8, restored.remainingQuantity());
    }

    @Test
    void listMine_returnsServerSidePage() {
        MaterialDonation d = new MaterialDonation();
        d.setId(UUID.randomUUID());
        d.setDonorId(donor.userId());
        d.setProposedQuantity(5);
        PageRequest pageable = PageRequest.of(0, 5);
        when(repository.findByDonorId(donor.userId(), pageable))
                .thenReturn(new PageImpl<>(List.of(d), pageable, 12));

        Page<MaterialDonationResponse> page = service.listMine(donor.userId(), pageable);
        assertEquals(1, page.getContent().size());
        assertEquals(12, page.getTotalElements());
        assertEquals(3, page.getTotalPages());
    }

    @Test
    void onDeliveryConfirmed_transitionsToDistributedOnlyWhenAllUnitsDelivered() {
        UUID donationId = UUID.randomUUID();
        MaterialDonation d = new MaterialDonation();
        d.setId(donationId);
        d.setDonorId(donor.userId());
        d.setCategoryId(UUID.randomUUID());
        d.setProposedQuantity(20);
        d.accept(20);
        d.setStatus(MaterialDonationStatus.COLLECTED);
        d.allocate(12);
        when(repository.findById(donationId)).thenReturn(Optional.of(d));
        when(repository.save(any(MaterialDonation.class))).thenAnswer(inv -> inv.getArgument(0));

        // Livraison partielle (12 sur 20) : reste COLLECTED car 8 unites restent a affecter
        service.onDeliveryConfirmed(new DeliveryConfirmedEvent(
                UUID.randomUUID(), UUID.randomUUID(), donationId, null,
                UUID.randomUUID(), 12, UUID.randomUUID(), "Lot 1", LocalDateTime.now()));
        assertEquals(MaterialDonationStatus.COLLECTED, d.getStatus());
        assertEquals(12, d.getDeliveredQuantity());

        // Affectation et livraison des 8 restantes -> DISTRIBUTED
        d.allocate(8);
        service.onDeliveryConfirmed(new DeliveryConfirmedEvent(
                UUID.randomUUID(), UUID.randomUUID(), donationId, null,
                UUID.randomUUID(), 8, UUID.randomUUID(), "Lot 2", LocalDateTime.now()));
        assertEquals(MaterialDonationStatus.DISTRIBUTED, d.getStatus());
        verify(eventPublisher).publishAfterCommit(any());
    }
}
