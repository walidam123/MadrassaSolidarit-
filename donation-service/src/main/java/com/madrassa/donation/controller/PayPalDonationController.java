package com.madrassa.donation.controller;

import com.madrassa.common.enums.PayPalDonationStatus;
import com.madrassa.donation.dto.CreateOrderRequest;
import com.madrassa.donation.dto.PayPalDonationResponse;
import com.madrassa.donation.dto.PayPalOrderResponse;
import com.madrassa.donation.security.AuthenticatedUser;
import com.madrassa.donation.service.PayPalDonationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/donations/paypal")
@Tag(name = "Dons PayPal")
public class PayPalDonationController {

    private static final List<String> WEBHOOK_HEADERS = List.of("PAYPAL-AUTH-ALGO", "PAYPAL-CERT-URL",
            "PAYPAL-TRANSMISSION-ID", "PAYPAL-TRANSMISSION-SIG", "PAYPAL-TRANSMISSION-TIME");

    private final PayPalDonationService payPalDonationService;

    public PayPalDonationController(PayPalDonationService payPalDonationService) {
        this.payPalDonationService = payPalDonationService;
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('DONOR')")
    @Operation(summary = "Cree une commande PayPal (Orders v2) ; retourne l'orderId pour le bouton PayPal")
    public PayPalOrderResponse createOrder(@AuthenticationPrincipal AuthenticatedUser donor,
                                           @Valid @RequestBody CreateOrderRequest request) {
        return payPalDonationService.createOrder(donor, request);
    }

    @PostMapping("/orders/{orderId}/capture")
    @PreAuthorize("hasRole('DONOR')")
    @Operation(summary = "Capture serveur du paiement, genere le recu et publie l'evenement Kafka")
    public PayPalDonationResponse capture(@AuthenticationPrincipal AuthenticatedUser donor,
                                          @PathVariable String orderId) {
        return payPalDonationService.capture(donor, orderId);
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('DONOR')")
    @Operation(summary = "Historique pagine des dons PayPal et recus du donateur connecte (CU-11)")
    public Page<PayPalDonationResponse> myDonations(
            @AuthenticationPrincipal AuthenticatedUser donor,
            @PageableDefault(size = 5, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return payPalDonationService.listMine(donor.userId(), pageable);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','LOGISTICS')")
    @Operation(summary = "Supervision paginee et filtree des transactions PayPal (CU-28)")
    public Page<PayPalDonationResponse> listAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) PayPalDonationStatus status,
            @PageableDefault(size = 5, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return payPalDonationService.listAll(q, status, pageable);
    }

    @PostMapping("/webhook")
    @SecurityRequirements
    @Operation(summary = "Webhook PayPal (signature verifiee, traitement idempotent)")
    public ResponseEntity<Void> webhook(@RequestBody String body, @RequestHeader HttpHeaders headers) {
        Map<String, String> paypalHeaders = new HashMap<>();
        WEBHOOK_HEADERS.forEach(name -> paypalHeaders.put(name, headers.getFirst(name)));
        payPalDonationService.handleWebhook(paypalHeaders, body);
        return ResponseEntity.ok().build();
    }
}