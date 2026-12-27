package com.madrassa.donation.service;

import com.madrassa.common.enums.ItemCondition;
import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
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

import java.time.LocalDateTime;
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

    private MaterialDonationRequest request(UUID needId) {
        return new MaterialDonationRequest(needId, UUID.randomUUID(), "Cahiers 96p", ItemCondition.NEW, 40,
                "Agadir", null);
    }

    @Test
    void propose_linkedToNeed_verifiesNeedAndSavesProposedDonation() {
        UUID needId = UUID.randomUUID();
        when(repository.save(any(MaterialDonation.class))).thenAnswer(inv -> {
            MaterialDonation d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        MaterialDonationResponse res = service.propose(donor, request(needId));

        verify(needVerification).requireDonatable(needId);
        verify(eventPublisher).publishAfterCommit(any());
        assertEquals(MaterialDonationStatus.PROPOSED, res.status());
        assertEquals(needId, res.needId());
        assertEquals(40, res.proposedQuantity());
        assertNull(res.acceptedQuantity());
    }

    @Test
    void propose_freeDonation_skipsNeedVerification() {
        when(repository.save(any(MaterialDonation.class))).thenAnswer(inv -> inv.getArgument(0));
        service.propose(donor, request(null));
        verify(needVerification, never()).requireDonatable(any());
    }

    @Test
    void propose_whenNeedRejected_savesNothing() {
        UUID needId = UUID.randomUUID();
        when(needVerification.requireDonatable(needId)).thenThrow(ApiException.conflict("clos"));
        assertThrows(ApiException.class, () -> service.propose(donor, request(needId)));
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
    void onDeliveryConfirmed_transitionsDonationToDistributed() {
        UUID donationId = UUID.randomUUID();
        MaterialDonation d = new MaterialDonation();
        d.setId(donationId);
        d.setDonorId(donor.userId());
        d.setCategoryId(UUID.randomUUID());
        d.setProposedQuantity(10);
        d.setAcceptedQuantity(10);
        d.setStatus(MaterialDonationStatus.IN_COLLECTION);
        when(repository.findById(donationId)).thenReturn(Optional.of(d));
        when(repository.save(any(MaterialDonation.class))).thenAnswer(inv -> inv.getArgument(0));

        service.onDeliveryConfirmed(new DeliveryConfirmedEvent(
                UUID.randomUUID(), UUID.randomUUID(), donationId, null,
                UUID.randomUUID(), 10, UUID.randomUUID(), "OK", LocalDateTime.now()));

        assertEquals(MaterialDonationStatus.DISTRIBUTED, d.getStatus());
        verify(eventPublisher).publishAfterCommit(any());
    }
}
