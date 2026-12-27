package com.madrassa.donation.service;

import com.madrassa.common.enums.PayPalDonationStatus;
import com.madrassa.common.event.PayPalDonationCompletedEvent;
import com.madrassa.donation.entity.PayPalDonation;
import com.madrassa.donation.entity.Receipt;
import com.madrassa.donation.exception.ApiException;
import com.madrassa.donation.messaging.PaymentEventPublisher;
import com.madrassa.donation.repository.PayPalDonationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Transitions d'etat des dons PayPal. Chaque methode est transactionnelle et verrouille la ligne
 * (SELECT ... FOR UPDATE) : capture serveur et webhook concurrents sont serialises, donc idempotents.
 */
@Service
public class PaymentCompletionService {

    private static final Logger log = LoggerFactory.getLogger(PaymentCompletionService.class);

    private final PayPalDonationRepository donationRepository;
    private final ReceiptService receiptService;
    private final PaymentEventPublisher eventPublisher;

    public PaymentCompletionService(PayPalDonationRepository donationRepository, ReceiptService receiptService,
                                    PaymentEventPublisher eventPublisher) {
        this.donationRepository = donationRepository;
        this.receiptService = receiptService;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Marque le don COMPLETED, emet le recu et publie donation.paypal.completed (apres commit).
     * Idempotent : un don deja COMPLETED/REFUNDED est retourne tel quel, sans second recu ni second evenement (RG-05).
     */
    @Transactional
    public PayPalDonation complete(String orderId, String captureId) {
        PayPalDonation donation = donationRepository.findByPaypalOrderIdForUpdate(orderId)
                .orElseThrow(() -> ApiException.notFound("Commande PayPal inconnue : " + orderId));
        if (donation.getStatus() == PayPalDonationStatus.COMPLETED
                || donation.getStatus() == PayPalDonationStatus.REFUNDED) {
            log.info("Commande {} deja traitee ({}), ignoree", orderId, donation.getStatus());
            return donation;
        }
        donation.markCompleted(captureId);
        donationRepository.save(donation);
        Receipt receipt = receiptService.issue(donation);

        eventPublisher.publishAfterCommit(new PayPalDonationCompletedEvent(
                UUID.randomUUID(), donation.getId(), donation.getDonorId(), donation.getNeedId(),
                donation.getAmount(), donation.getCurrency(), donation.getEquivalentMad(),
                donation.getPaypalOrderId(), captureId, receipt.getId(), donation.getPaidAt()));
        return donation;
    }

    /** PENDING / FAILED / CANCELLED : n'ecrase jamais un don deja COMPLETED. */
    @Transactional
    public PayPalDonation markStatus(String orderId, PayPalDonationStatus status) {
        PayPalDonation donation = donationRepository.findByPaypalOrderIdForUpdate(orderId)
                .orElseThrow(() -> ApiException.notFound("Commande PayPal inconnue : " + orderId));
        if (donation.getStatus() != PayPalDonationStatus.COMPLETED
                && donation.getStatus() != PayPalDonationStatus.REFUNDED) {
            donation.setStatus(status);
            donationRepository.save(donation);
        }
        return donation;
    }

    /** PAYMENT.CAPTURE.REFUNDED. Capture inconnue : ignoree. */
    @Transactional
    public void markRefunded(String captureId) {
        donationRepository.findByPaypalCaptureId(captureId).ifPresentOrElse(d -> {
            d.markRefunded();
            donationRepository.save(d);
        }, () -> log.warn("Remboursement ignore : capture {} inconnue", captureId));
    }
}