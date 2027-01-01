package com.madrassa.donation.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.madrassa.common.enums.PayPalDonationStatus;
import com.madrassa.donation.client.AuthUserClient;
import com.madrassa.donation.client.NeedInfo;
import com.madrassa.donation.client.NeedVerificationService;
import com.madrassa.donation.client.UserSummary;
import com.madrassa.donation.config.DonationProperties;
import com.madrassa.donation.dto.CreateOrderRequest;
import com.madrassa.donation.dto.PayPalDonationResponse;
import com.madrassa.donation.dto.PayPalOrderResponse;
import com.madrassa.donation.entity.PayPalDonation;
import com.madrassa.donation.entity.Receipt;
import com.madrassa.donation.exception.ApiException;
import com.madrassa.donation.paypal.PayPalCapture;
import com.madrassa.donation.paypal.PayPalClient;
import com.madrassa.donation.paypal.PayPalOrder;
import com.madrassa.donation.repository.PayPalDonationRepository;
import com.madrassa.donation.repository.ReceiptRepository;
import com.madrassa.donation.security.AuthenticatedUser;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Orchestration du paiement PayPal : creation de commande, capture serveur, webhook.
 * Les appels reseau PayPal sont faits HORS transaction ; les ecritures critiques sont deleguees
 * a {@link PaymentCompletionService} (transactionnel + verrou).
 */
@Service
public class PayPalDonationService {

    private static final Logger log = LoggerFactory.getLogger(PayPalDonationService.class);

    private final PayPalDonationRepository donationRepository;
    private final ReceiptRepository receiptRepository;
    private final PayPalClient payPalClient;
    private final NeedVerificationService needVerification;
    private final PaymentCompletionService completionService;
    private final DonationProperties properties;
    private final ObjectMapper objectMapper;
    private final AuthUserClient authUserClient;

    public PayPalDonationService(PayPalDonationRepository donationRepository, ReceiptRepository receiptRepository,
                                 PayPalClient payPalClient, NeedVerificationService needVerification,
                                 PaymentCompletionService completionService, DonationProperties properties,
                                 ObjectMapper objectMapper) {
        this(donationRepository, receiptRepository, payPalClient, needVerification, completionService,
                properties, objectMapper, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public PayPalDonationService(PayPalDonationRepository donationRepository, ReceiptRepository receiptRepository,
                                 PayPalClient payPalClient, NeedVerificationService needVerification,
                                 PaymentCompletionService completionService, DonationProperties properties,
                                 ObjectMapper objectMapper, AuthUserClient authUserClient) {
        this.donationRepository = donationRepository;
        this.receiptRepository = receiptRepository;
        this.payPalClient = payPalClient;
        this.needVerification = needVerification;
        this.completionService = completionService;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.authUserClient = authUserClient;
    }

    /** RF-16/17/18 : valide cote serveur (montant, devise, besoin) puis cree la commande PayPal. */
    public PayPalOrderResponse createOrder(AuthenticatedUser donor, CreateOrderRequest req) {
        String currency = req.currency().toUpperCase();
        BigDecimal rate = properties.rateToMad(currency);
        if (rate == null) {
            throw ApiException.badRequest("Devise non supportee (EUR ou USD)");
        }
        BigDecimal amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(properties.minAmount()) < 0) {
            throw ApiException.badRequest("Montant minimum : " + properties.minAmount() + " " + currency);
        }
        BigDecimal amountMad = amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);

        NeedInfo need = null;
        if (req.needId() != null) {
            need = needVerification.requireDonatable(req.needId());
            if (!need.acceptsFinancial()) {
                throw ApiException.badRequest("Ce besoin n'accepte pas les dons financiers");
            }
            // RG-06 : le don ne peut pas depasser le montant restant a couvrir
            if (need.remainingAmount() != null && amountMad.compareTo(need.remainingAmount()) > 0) {
                throw ApiException.badRequest("Le montant depasse le reste a couvrir du besoin ("
                        + need.remainingAmount() + " MAD)");
            }
        }

        PayPalOrder order = payPalClient.createOrder(amount, currency, UUID.randomUUID().toString());

        PayPalDonation donation = new PayPalDonation();
        donation.setDonorId(donor.userId());
        String resolvedName = donor.name();
        String resolvedEmail = donor.email();
        if ((resolvedName == null || resolvedName.isBlank()) && authUserClient != null) {
            UserSummary summary = authUserClient.getSummary(donor.userId());
            if (summary != null) {
                resolvedName = summary.fullName();
                if (resolvedEmail == null || resolvedEmail.isBlank()) {
                    resolvedEmail = summary.email();
                }
            }
        }
        donation.setDonorName(resolvedName);
        donation.setDonorEmail(resolvedEmail);
        donation.setNeedId(req.needId());
        if (need != null) {
            donation.setNeedTitle(need.title());
            donation.setBeneficiaryName(need.beneficiaryStructureName());
        }
        donation.setNotes(req.notes());
        donation.setAmount(amount);
        donation.setCurrency(currency);
        donation.setEquivalentMad(amountMad);
        donation.setPaypalOrderId(order.id());
        donation.setStatus(PayPalDonationStatus.INITIATED);
        PayPalDonation saved = donationRepository.save(donation);

        return new PayPalOrderResponse(saved.getId(), saved.getPaypalOrderId(), saved.getStatus(),
                saved.getAmount(), saved.getCurrency(), saved.getEquivalentMad());
    }

    /** RG-04 : seule la capture serveur (et non la redirection navigateur) peut valider le paiement. */
    public PayPalDonationResponse capture(AuthenticatedUser donor, String orderId) {
        PayPalDonation donation = donationRepository.findByPaypalOrderId(orderId)
                .orElseThrow(() -> ApiException.notFound("Commande PayPal inconnue"));
        if (!donation.getDonorId().equals(donor.userId())) {
            throw ApiException.forbidden("Cette commande appartient a un autre donateur");
        }
        if (donation.getStatus() == PayPalDonationStatus.COMPLETED) {
            return toResponse(donation); // idempotent : rejeu du client
        }
        if (donation.getStatus() != PayPalDonationStatus.INITIATED
                && donation.getStatus() != PayPalDonationStatus.PENDING) {
            throw ApiException.conflict("Commande non capturable (statut " + donation.getStatus() + ")");
        }

        PayPalCapture capture = payPalClient.captureOrder(orderId);
        if (capture.completed()) {
            if (!matches(donation, capture)) {
                completionService.markStatus(orderId, PayPalDonationStatus.FAILED);
                throw ApiException.badGateway("Montant ou devise captures incoherents avec la commande");
            }
            return toResponse(completionService.complete(orderId, capture.captureId()));
        }
        if ("PENDING".equals(capture.captureStatus())) {
            return toResponse(completionService.markStatus(orderId, PayPalDonationStatus.PENDING));
        }
        completionService.markStatus(orderId, PayPalDonationStatus.FAILED);
        throw ApiException.conflict("Paiement non complete (statut PayPal : " + capture.captureStatus() + ")");
    }

    /**
     * Webhook signe : signature verifiee aupres de PayPal, puis traitement idempotent.
     * PAYMENT.CAPTURE.COMPLETED -> don COMPLETED ; PAYMENT.CAPTURE.REFUNDED -> don REFUNDED.
     */
    public void handleWebhook(Map<String, String> headers, String rawBody) {
        JsonNode event;
        try {
            event = objectMapper.readTree(rawBody);
        } catch (JsonProcessingException e) {
            throw ApiException.badRequest("Webhook illisible");
        }
        if (!payPalClient.verifyWebhookSignature(headers, event)) {
            throw ApiException.unauthorized("Signature de webhook invalide");
        }
        String type = event.path("event_type").asText();
        JsonNode resource = event.path("resource");
        switch (type) {
            case "PAYMENT.CAPTURE.COMPLETED" -> {
                String orderId = resource.path("supplementary_data").path("related_ids").path("order_id").asText("");
                String captureId = resource.path("id").asText("");
                if (orderId.isBlank() || captureId.isBlank()) {
                    log.warn("Webhook COMPLETED sans order_id/capture id : ignore");
                    return;
                }
                try {
                    completionService.complete(orderId, captureId);
                } catch (ApiException e) {
                    log.warn("Webhook COMPLETED ignore : {}", e.getMessage());
                }
            }
            case "PAYMENT.CAPTURE.REFUNDED" -> {
                String captureId = captureIdFromLinks(resource);
                if (captureId != null) {
                    completionService.markRefunded(captureId);
                }
            }
            default -> log.debug("Evenement webhook ignore : {}", type);
        }
    }

    private static String captureIdFromLinks(JsonNode resource) {
        for (JsonNode link : resource.path("links")) {
            if ("up".equals(link.path("rel").asText())) {
                String href = link.path("href").asText("");
                int idx = href.lastIndexOf("/captures/");
                if (idx >= 0) {
                    return href.substring(idx + "/captures/".length());
                }
            }
        }
        return null;
    }

    private static boolean matches(PayPalDonation donation, PayPalCapture capture) {
        return capture.amount() != null
                && capture.amount().compareTo(donation.getAmount()) == 0
                && donation.getCurrency().equals(capture.currency());
    }

    @Transactional(readOnly = true)
    public Page<PayPalDonationResponse> listMine(UUID donorId, Pageable pageable) {
        return donationRepository.findByDonorId(donorId, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<PayPalDonationResponse> listAll(String q, PayPalDonationStatus status, Pageable pageable) {
        Specification<PayPalDonation> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase() + "%";
                Subquery<UUID> receiptSub = query.subquery(UUID.class);
                Root<Receipt> receiptRoot = receiptSub.from(Receipt.class);
                receiptSub.select(receiptRoot.get("donation").get("id"))
                        .where(cb.like(cb.lower(receiptRoot.get("receiptNumber")), pattern));

                predicates.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("donorName"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("donorEmail"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("needTitle"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("beneficiaryName"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("paypalOrderId"), "")), pattern),
                        root.get("id").in(receiptSub)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return donationRepository.findAll(spec, pageable).map(this::toResponse);
    }

    private PayPalDonationResponse toResponse(PayPalDonation d) {
        Optional<Receipt> receipt = receiptRepository.findByDonationId(d.getId());
        String donorName = d.getDonorName();
        String donorEmail = d.getDonorEmail();
        if ((donorName == null || donorName.isBlank()) && authUserClient != null && d.getDonorId() != null) {
            UserSummary summary = authUserClient.getSummary(d.getDonorId());
            if (summary != null) {
                donorName = summary.fullName();
                if (donorEmail == null || donorEmail.isBlank()) {
                    donorEmail = summary.email();
                }
            }
        }
        return new PayPalDonationResponse(
                d.getId(), d.getPaypalOrderId(), d.getPaypalCaptureId(), d.getStatus(),
                d.getAmount(), d.getCurrency(), d.getEquivalentMad(), d.getPaidAt(), d.getCreatedAt(),
                d.getDonorId(), donorName, donorEmail,
                d.getNeedId(), d.getNeedTitle(), d.getBeneficiaryName(), d.getNotes(),
                receipt.map(Receipt::getId).orElse(null),
                receipt.map(Receipt::getReceiptNumber).orElse(null),
                receipt.map(Receipt::getPdfUrl).orElse(null));
    }
}