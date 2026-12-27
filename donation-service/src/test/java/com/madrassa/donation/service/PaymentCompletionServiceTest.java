package com.madrassa.donation.service;

import com.madrassa.common.enums.PayPalDonationStatus;
import com.madrassa.common.event.PayPalDonationCompletedEvent;
import com.madrassa.donation.entity.PayPalDonation;
import com.madrassa.donation.entity.Receipt;
import com.madrassa.donation.exception.ApiException;
import com.madrassa.donation.messaging.PaymentEventPublisher;
import com.madrassa.donation.repository.PayPalDonationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentCompletionServiceTest {

    @Mock
    private PayPalDonationRepository donationRepository;
    @Mock
    private ReceiptService receiptService;
    @Mock
    private PaymentEventPublisher eventPublisher;
    @InjectMocks
    private PaymentCompletionService service;

    private PayPalDonation donation;

    @BeforeEach
    void setUp() {
        donation = new PayPalDonation();
        donation.setId(UUID.randomUUID());
        donation.setDonorId(UUID.randomUUID());
        donation.setNeedId(UUID.randomUUID());
        donation.setPaypalOrderId("ORDER1");
        donation.setAmount(new BigDecimal("20.00"));
        donation.setCurrency("EUR");
        donation.setEquivalentMad(new BigDecimal("216.00"));
        donation.setStatus(PayPalDonationStatus.INITIATED);
    }

    @Test
    void complete_marksCompleted_issuesReceipt_andPublishesEvent() {
        Receipt receipt = Receipt.issueFor(donation);
        receipt.setId(UUID.randomUUID());
        when(donationRepository.findByPaypalOrderIdForUpdate("ORDER1")).thenReturn(Optional.of(donation));
        when(receiptService.issue(donation)).thenReturn(receipt);

        PayPalDonation result = service.complete("ORDER1", "CAP1");

        assertEquals(PayPalDonationStatus.COMPLETED, result.getStatus());
        assertEquals("CAP1", result.getPaypalCaptureId());
        assertNotNull(result.getPaidAt());
        verify(donationRepository).save(donation);

        ArgumentCaptor<PayPalDonationCompletedEvent> captor = ArgumentCaptor.forClass(PayPalDonationCompletedEvent.class);
        verify(eventPublisher).publishAfterCommit(captor.capture());
        PayPalDonationCompletedEvent event = captor.getValue();
        assertNotNull(event.eventId());
        assertEquals(donation.getId(), event.donationId());
        assertEquals(donation.getNeedId(), event.needId());
        assertEquals(new BigDecimal("216.00"), event.equivalentMad());
        assertEquals("CAP1", event.paypalCaptureId());
        assertEquals(receipt.getId(), event.receiptId());
    }

    @Test
    void complete_isIdempotent_secondCallDoesNothing() {
        donation.markCompleted("CAP1");
        when(donationRepository.findByPaypalOrderIdForUpdate("ORDER1")).thenReturn(Optional.of(donation));

        PayPalDonation result = service.complete("ORDER1", "CAP1");

        assertEquals(PayPalDonationStatus.COMPLETED, result.getStatus());
        verify(receiptService, never()).issue(any());
        verify(eventPublisher, never()).publishAfterCommit(any());
        verify(donationRepository, never()).save(any());
    }

    @Test
    void complete_unknownOrder_isNotFound() {
        when(donationRepository.findByPaypalOrderIdForUpdate("NOPE")).thenReturn(Optional.empty());
        assertThrows(ApiException.class, () -> service.complete("NOPE", "CAP1"));
    }

    @Test
    void markStatus_neverOverwritesCompletedDonation() {
        donation.markCompleted("CAP1");
        when(donationRepository.findByPaypalOrderIdForUpdate("ORDER1")).thenReturn(Optional.of(donation));

        service.markStatus("ORDER1", PayPalDonationStatus.FAILED);

        assertEquals(PayPalDonationStatus.COMPLETED, donation.getStatus());
        verify(donationRepository, never()).save(any());
    }

    @Test
    void markStatus_updatesInitiatedDonation() {
        when(donationRepository.findByPaypalOrderIdForUpdate("ORDER1")).thenReturn(Optional.of(donation));
        service.markStatus("ORDER1", PayPalDonationStatus.PENDING);
        assertEquals(PayPalDonationStatus.PENDING, donation.getStatus());
    }

    @Test
    void markRefunded_setsRefundedStatus() {
        donation.markCompleted("CAP1");
        when(donationRepository.findByPaypalCaptureId("CAP1")).thenReturn(Optional.of(donation));
        service.markRefunded("CAP1");
        assertEquals(PayPalDonationStatus.REFUNDED, donation.getStatus());
        verify(donationRepository).save(donation);
    }

    @Test
    void markRefunded_unknownCapture_isIgnored() {
        when(donationRepository.findByPaypalCaptureId("X")).thenReturn(Optional.empty());
        service.markRefunded("X");
        verify(donationRepository, never()).save(any());
    }
}