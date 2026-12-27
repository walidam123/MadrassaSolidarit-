package com.madrassa.donation.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.madrassa.common.enums.NeedStatus;
import com.madrassa.common.enums.PayPalDonationStatus;
import com.madrassa.donation.client.NeedInfo;
import com.madrassa.donation.client.NeedVerificationService;
import com.madrassa.donation.config.DonationProperties;
import com.madrassa.donation.dto.CreateOrderRequest;
import com.madrassa.donation.dto.PayPalDonationResponse;
import com.madrassa.donation.dto.PayPalOrderResponse;
import com.madrassa.donation.entity.PayPalDonation;
import com.madrassa.donation.exception.ApiException;
import com.madrassa.donation.paypal.PayPalCapture;
import com.madrassa.donation.paypal.PayPalClient;
import com.madrassa.donation.paypal.PayPalOrder;
import com.madrassa.donation.repository.PayPalDonationRepository;
import com.madrassa.donation.repository.ReceiptRepository;
import com.madrassa.donation.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayPalDonationServiceTest {

    @Mock
    private PayPalDonationRepository donationRepository;
    @Mock
    private ReceiptRepository receiptRepository;
    @Mock
    private PayPalClient payPalClient;
    @Mock
    private NeedVerificationService needVerification;
    @Mock
    private PaymentCompletionService completionService;

    private PayPalDonationService service;

    private final DonationProperties props =
            new DonationProperties(new BigDecimal("1"), new BigDecimal("10.80"), new BigDecimal("10.00"));
    private final AuthenticatedUser donor = new AuthenticatedUser(UUID.randomUUID(), "DONOR", null, null);
    private final UUID needId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new PayPalDonationService(donationRepository, receiptRepository, payPalClient, needVerification,
                completionService, props, new ObjectMapper());
    }

    private NeedInfo need(boolean financial, String remainingMad, NeedStatus status) {
        return new NeedInfo(needId, status, financial, new BigDecimal("1000"),
                remainingMad == null ? null : new BigDecimal(remainingMad), 5);
    }

    private PayPalDonation donation(PayPalDonationStatus status) {
        PayPalDonation d = new PayPalDonation();
        d.setId(UUID.randomUUID());
        d.setDonorId(donor.userId());
        d.setPaypalOrderId("ORDER1");
        d.setAmount(new BigDecimal("20.00"));
        d.setCurrency("EUR");
        d.setStatus(status);
        return d;
    }

    // ---------- createOrder ----------

    @Test
    void createOrder_validRequest_createsPayPalOrderAndInitiatedDonation() {
        when(needVerification.requireDonatable(needId)).thenReturn(need(true, "500.00", NeedStatus.OPEN));
        when(payPalClient.createOrder(any(), eq("EUR"), anyString())).thenReturn(new PayPalOrder("ORDER1", "CREATED"));
        when(donationRepository.save(any(PayPalDonation.class))).thenAnswer(inv -> {
            PayPalDonation d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        PayPalOrderResponse res = service.createOrder(donor,
                new CreateOrderRequest(needId, new BigDecimal("20"), "eur", "merci"));

        assertEquals("ORDER1", res.orderId());
        assertEquals(PayPalDonationStatus.INITIATED, res.status());
        assertEquals(new BigDecimal("20.00"), res.amount());
        assertEquals(new BigDecimal("216.00"), res.equivalentMad());
        ArgumentCaptor<PayPalDonation> captor = ArgumentCaptor.forClass(PayPalDonation.class);
        verify(donationRepository).save(captor.capture());
        assertEquals(donor.userId(), captor.getValue().getDonorId());
        assertEquals(needId, captor.getValue().getNeedId());
    }

    @Test
    void createOrder_freeDonation_doesNotCallNeedService() {
        when(payPalClient.createOrder(any(), eq("USD"), anyString())).thenReturn(new PayPalOrder("ORDER2", "CREATED"));
        when(donationRepository.save(any(PayPalDonation.class))).thenAnswer(inv -> inv.getArgument(0));

        service.createOrder(donor, new CreateOrderRequest(null, new BigDecimal("5"), "USD", null));

        verify(needVerification, never()).requireDonatable(any());
    }

    @Test
    void createOrder_unsupportedCurrency_isBadRequest() {
        ApiException ex = assertThrows(ApiException.class, () ->
                service.createOrder(donor, new CreateOrderRequest(null, new BigDecimal("10"), "GBP", null)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(payPalClient, never()).createOrder(any(), any(), any());
    }

    @Test
    void createOrder_belowMinimumAmount_isBadRequest() {
        assertThrows(ApiException.class, () ->
                service.createOrder(donor, new CreateOrderRequest(null, new BigDecimal("0.50"), "EUR", null)));
        verify(payPalClient, never()).createOrder(any(), any(), any());
    }

    @Test
    void createOrder_exceedingRemainingAmount_isBlocked_RG06() {
        // 100 EUR = 1080 MAD > 500 MAD restants
        when(needVerification.requireDonatable(needId)).thenReturn(need(true, "500.00", NeedStatus.PARTIALLY_COVERED));
        ApiException ex = assertThrows(ApiException.class, () ->
                service.createOrder(donor, new CreateOrderRequest(needId, new BigDecimal("100"), "EUR", null)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(payPalClient, never()).createOrder(any(), any(), any());
    }

    @Test
    void createOrder_needNotAcceptingFinancial_isBadRequest() {
        when(needVerification.requireDonatable(needId)).thenReturn(need(false, null, NeedStatus.OPEN));
        assertThrows(ApiException.class, () ->
                service.createOrder(donor, new CreateOrderRequest(needId, new BigDecimal("10"), "EUR", null)));
    }

    @Test
    void createOrder_needClosed_propagatesConflict() {
        when(needVerification.requireDonatable(needId)).thenThrow(ApiException.conflict("clos"));
        ApiException ex = assertThrows(ApiException.class, () ->
                service.createOrder(donor, new CreateOrderRequest(needId, new BigDecimal("10"), "EUR", null)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    // ---------- capture ----------

    @Test
    void capture_completed_delegatesToCompletionService() {
        PayPalDonation initiated = donation(PayPalDonationStatus.INITIATED);
        PayPalDonation completed = donation(PayPalDonationStatus.COMPLETED);
        completed.setPaypalCaptureId("CAP1");
        when(donationRepository.findByPaypalOrderId("ORDER1")).thenReturn(Optional.of(initiated));
        when(payPalClient.captureOrder("ORDER1")).thenReturn(
                new PayPalCapture("COMPLETED", "CAP1", "COMPLETED", new BigDecimal("20.00"), "EUR"));
        when(completionService.complete("ORDER1", "CAP1")).thenReturn(completed);
        when(receiptRepository.findByDonationId(any())).thenReturn(Optional.empty());

        PayPalDonationResponse res = service.capture(donor, "ORDER1");

        assertEquals(PayPalDonationStatus.COMPLETED, res.status());
        assertEquals("CAP1", res.captureId());
    }

    @Test
    void capture_alreadyCompleted_doesNotCallPayPalAgain() {
        when(donationRepository.findByPaypalOrderId("ORDER1"))
                .thenReturn(Optional.of(donation(PayPalDonationStatus.COMPLETED)));
        when(receiptRepository.findByDonationId(any())).thenReturn(Optional.empty());

        PayPalDonationResponse res = service.capture(donor, "ORDER1");

        assertEquals(PayPalDonationStatus.COMPLETED, res.status());
        verify(payPalClient, never()).captureOrder(any());
        verify(completionService, never()).complete(any(), any());
    }

    @Test
    void capture_ofAnotherDonorsOrder_isForbidden() {
        PayPalDonation other = donation(PayPalDonationStatus.INITIATED);
        other.setDonorId(UUID.randomUUID());
        when(donationRepository.findByPaypalOrderId("ORDER1")).thenReturn(Optional.of(other));
        ApiException ex = assertThrows(ApiException.class, () -> service.capture(donor, "ORDER1"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(payPalClient, never()).captureOrder(any());
    }

    @Test
    void capture_unknownOrder_isNotFound() {
        when(donationRepository.findByPaypalOrderId("X")).thenReturn(Optional.empty());
        ApiException ex = assertThrows(ApiException.class, () -> service.capture(donor, "X"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void capture_amountMismatch_marksFailedAndRejects() {
        when(donationRepository.findByPaypalOrderId("ORDER1"))
                .thenReturn(Optional.of(donation(PayPalDonationStatus.INITIATED)));
        when(payPalClient.captureOrder("ORDER1")).thenReturn(
                new PayPalCapture("COMPLETED", "CAP1", "COMPLETED", new BigDecimal("1.00"), "EUR"));

        assertThrows(ApiException.class, () -> service.capture(donor, "ORDER1"));

        verify(completionService).markStatus("ORDER1", PayPalDonationStatus.FAILED);
        verify(completionService, never()).complete(any(), any());
    }

    @Test
    void capture_pendingPayment_marksPending() {
        PayPalDonation pending = donation(PayPalDonationStatus.PENDING);
        when(donationRepository.findByPaypalOrderId("ORDER1"))
                .thenReturn(Optional.of(donation(PayPalDonationStatus.INITIATED)));
        when(payPalClient.captureOrder("ORDER1")).thenReturn(
                new PayPalCapture("COMPLETED", "CAP1", "PENDING", new BigDecimal("20.00"), "EUR"));
        when(completionService.markStatus("ORDER1", PayPalDonationStatus.PENDING)).thenReturn(pending);
        when(receiptRepository.findByDonationId(any())).thenReturn(Optional.empty());

        assertEquals(PayPalDonationStatus.PENDING, service.capture(donor, "ORDER1").status());
    }

    // ---------- webhook ----------

    private static final String COMPLETED_EVENT = """
            {"event_type":"PAYMENT.CAPTURE.COMPLETED",
             "resource":{"id":"CAP9","status":"COMPLETED",
               "supplementary_data":{"related_ids":{"order_id":"ORDER9"}}}}""";

    private static final String REFUNDED_EVENT = """
            {"event_type":"PAYMENT.CAPTURE.REFUNDED",
             "resource":{"id":"REFUND1","links":[
               {"rel":"self","href":"https://api.paypal.com/v2/payments/refunds/REFUND1"},
               {"rel":"up","href":"https://api.paypal.com/v2/payments/captures/CAP9"}]}}""";

    @Test
    void webhook_invalidSignature_isUnauthorized() {
        when(payPalClient.verifyWebhookSignature(any(), any())).thenReturn(false);
        ApiException ex = assertThrows(ApiException.class, () -> service.handleWebhook(Map.of(), COMPLETED_EVENT));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        verify(completionService, never()).complete(any(), any());
    }

    @Test
    void webhook_captureCompleted_completesDonation() {
        when(payPalClient.verifyWebhookSignature(any(), any())).thenReturn(true);
        service.handleWebhook(Map.of(), COMPLETED_EVENT);
        verify(completionService).complete("ORDER9", "CAP9");
    }

    @Test
    void webhook_captureCompleted_forUnknownOrder_isIgnored() {
        when(payPalClient.verifyWebhookSignature(any(), any())).thenReturn(true);
        when(completionService.complete("ORDER9", "CAP9")).thenThrow(ApiException.notFound("inconnue"));
        service.handleWebhook(Map.of(), COMPLETED_EVENT); // ne leve pas : PayPal ne doit pas rejouer indefiniment
    }

    @Test
    void webhook_captureRefunded_marksRefundedUsingCaptureIdFromLinks() {
        when(payPalClient.verifyWebhookSignature(any(), any())).thenReturn(true);
        service.handleWebhook(Map.of(), REFUNDED_EVENT);
        verify(completionService).markRefunded("CAP9");
    }

    @Test
    void webhook_unknownEventType_isIgnored() {
        when(payPalClient.verifyWebhookSignature(any(), any())).thenReturn(true);
        service.handleWebhook(Map.of(), "{\"event_type\":\"CUSTOMER.DISPUTE.CREATED\",\"resource\":{}}");
        verify(completionService, never()).complete(any(), any());
        verify(completionService, never()).markRefunded(any());
    }

    @Test
    void webhook_malformedBody_isBadRequest() {
        ApiException ex = assertThrows(ApiException.class, () -> service.handleWebhook(Map.of(), "{not json"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
}