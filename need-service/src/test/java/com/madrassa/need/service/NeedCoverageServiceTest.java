package com.madrassa.need.service;

import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.common.enums.NeedStatus;
import com.madrassa.common.event.MaterialDonationUpdatedEvent;
import com.madrassa.common.event.PayPalDonationCompletedEvent;
import com.madrassa.need.entity.Category;
import com.madrassa.need.entity.Need;
import com.madrassa.need.entity.ProcessedEvent;
import com.madrassa.need.repository.NeedRepository;
import com.madrassa.need.repository.ProcessedEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NeedCoverageServiceTest {

    @Mock
    private NeedRepository needRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @InjectMocks
    private NeedCoverageService service;

    private final UUID needId = UUID.randomUUID();
    private Need need;

    @BeforeEach
    void setUp() {
        need = new Need();
        need.setId(needId);
        need.setCategory(new Category("Livres", null));
        need.setRequiredQuantity(10);
        need.setAcceptsFinancial(true);
        need.setTargetAmount(new BigDecimal("1000.00"));
    }

    private PayPalDonationCompletedEvent paypalEvent(UUID eventId, UUID targetNeed, String amount, String mad) {
        return new PayPalDonationCompletedEvent(eventId, UUID.randomUUID(), UUID.randomUUID(), targetNeed,
                new BigDecimal(amount), "EUR", mad == null ? null : new BigDecimal(mad),
                "ORDER1", "CAP1", UUID.randomUUID(), LocalDateTime.now());
    }

    private MaterialDonationUpdatedEvent materialEvent(UUID eventId, MaterialDonationStatus oldS,
                                                       MaterialDonationStatus newS, Integer accepted) {
        return new MaterialDonationUpdatedEvent(eventId, UUID.randomUUID(), UUID.randomUUID(), needId,
                UUID.randomUUID(), 10, accepted, oldS, newS, UUID.randomUUID(), LocalDateTime.now());
    }

    // ---------- PayPal ----------

    @Test
    void paypal_partialAmount_makesNeedPartiallyCovered() {
        when(needRepository.findByIdForUpdate(needId)).thenReturn(Optional.of(need));

        service.onPayPalDonationCompleted(paypalEvent(UUID.randomUUID(), needId, "20.00", "216.00"));

        assertEquals(new BigDecimal("216.00"), need.getCollectedAmount());
        assertEquals(NeedStatus.PARTIALLY_COVERED, need.getStatus());
        verify(needRepository).save(need);
    }

    @Test
    void paypal_reachingTarget_makesNeedSatisfied() {
        need.setCollectedAmount(new BigDecimal("900.00"));
        need.setStatus(NeedStatus.PARTIALLY_COVERED);
        when(needRepository.findByIdForUpdate(needId)).thenReturn(Optional.of(need));

        service.onPayPalDonationCompleted(paypalEvent(UUID.randomUUID(), needId, "10.00", "108.00"));

        assertEquals(new BigDecimal("1008.00"), need.getCollectedAmount());
        assertEquals(NeedStatus.SATISFIED, need.getStatus());
    }

    @Test
    void paypal_withoutEquivalentMad_fallsBackToAmount() {
        when(needRepository.findByIdForUpdate(needId)).thenReturn(Optional.of(need));
        service.onPayPalDonationCompleted(paypalEvent(UUID.randomUUID(), needId, "50.00", null));
        assertEquals(new BigDecimal("50.00"), need.getCollectedAmount());
    }

    @Test
    void paypal_alreadyProcessedEvent_isIgnored() {
        UUID eventId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(true);

        service.onPayPalDonationCompleted(paypalEvent(eventId, needId, "20.00", "216.00"));

        verify(needRepository, never()).findByIdForUpdate(any());
        verify(needRepository, never()).save(any());
        assertEquals(BigDecimal.ZERO, need.getCollectedAmount());
    }

    @Test
    void paypal_freeDonationWithoutNeed_isIgnored() {
        service.onPayPalDonationCompleted(paypalEvent(UUID.randomUUID(), null, "20.00", "216.00"));
        verify(needRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void paypal_successfulProcessing_recordsEventId() {
        UUID eventId = UUID.randomUUID();
        when(needRepository.findByIdForUpdate(needId)).thenReturn(Optional.of(need));

        service.onPayPalDonationCompleted(paypalEvent(eventId, needId, "20.00", "216.00"));

        verify(processedEventRepository).save(org.mockito.ArgumentMatchers.argThat(
                (ProcessedEvent e) -> e.getEventId().equals(eventId)));
    }

    @Test
    void paypal_unknownNeed_isIgnoredWithoutError() {
        when(needRepository.findByIdForUpdate(needId)).thenReturn(Optional.empty());
        service.onPayPalDonationCompleted(paypalEvent(UUID.randomUUID(), needId, "20.00", "216.00"));
        verify(needRepository, never()).save(any());
    }

    // ---------- Materiel ----------

    @Test
    void material_accepted_increasesCoveredQuantity() {
        when(needRepository.findByIdForUpdate(needId)).thenReturn(Optional.of(need));

        service.onMaterialDonationUpdated(materialEvent(UUID.randomUUID(),
                MaterialDonationStatus.PROPOSED, MaterialDonationStatus.ACCEPTED, 4));

        assertEquals(4, need.getCoveredQuantity());
        assertEquals(NeedStatus.PARTIALLY_COVERED, need.getStatus());
    }

    @Test
    void material_acceptedFullQuantity_makesNeedSatisfiedAt100Percent() {
        need.setCoveredQuantity(6);
        need.setStatus(NeedStatus.PARTIALLY_COVERED);
        when(needRepository.findByIdForUpdate(needId)).thenReturn(Optional.of(need));

        service.onMaterialDonationUpdated(materialEvent(UUID.randomUUID(),
                MaterialDonationStatus.PROPOSED, MaterialDonationStatus.ACCEPTED, 4));

        assertEquals(10, need.getCoveredQuantity());
        assertEquals(NeedStatus.SATISFIED, need.getStatus());
    }

    @Test
    void material_nonAcceptedTransition_isIgnored() {
        service.onMaterialDonationUpdated(materialEvent(UUID.randomUUID(),
                MaterialDonationStatus.ACCEPTED, MaterialDonationStatus.IN_COLLECTION, 4));
        service.onMaterialDonationUpdated(materialEvent(UUID.randomUUID(),
                MaterialDonationStatus.PROPOSED, MaterialDonationStatus.REJECTED, null));
        verify(needRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void material_duplicateEvent_isIgnored() {
        UUID eventId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(true);
        service.onMaterialDonationUpdated(materialEvent(eventId,
                MaterialDonationStatus.PROPOSED, MaterialDonationStatus.ACCEPTED, 4));
        verify(needRepository, never()).save(any());
    }
}
