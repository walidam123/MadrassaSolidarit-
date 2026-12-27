package com.madrassa.donation.controller;

import com.madrassa.donation.dto.ReceiptVerificationResponse;
import com.madrassa.donation.security.AuthenticatedUser;
import com.madrassa.donation.service.ReceiptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/donations/receipts")
@Tag(name = "Recus")
public class ReceiptController {

    private final ReceiptService receiptService;

    public ReceiptController(ReceiptService receiptService) {
        this.receiptService = receiptService;
    }

    @GetMapping("/{id}/pdf")
    @Operation(summary = "Telecharge le recu PDF (donateur proprietaire ou ADMIN)")
    public ResponseEntity<byte[]> download(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser user) {
        ReceiptService.ReceiptFile file = receiptService.download(id, user);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.content());
    }

    @GetMapping("/verify/{receiptNumber}")
    @Operation(summary = "Verifie publiquement l'authenticite d'un recu scanne via QR code")
    public ReceiptVerificationResponse verify(@PathVariable String receiptNumber) {
        return receiptService.verify(receiptNumber);
    }
}
