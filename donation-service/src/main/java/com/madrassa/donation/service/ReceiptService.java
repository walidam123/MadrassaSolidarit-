package com.madrassa.donation.service;

import com.madrassa.donation.client.AuthUserClient;
import com.madrassa.donation.client.UserSummary;
import com.madrassa.donation.dto.ReceiptVerificationResponse;
import com.madrassa.donation.entity.PayPalDonation;
import com.madrassa.donation.entity.Receipt;
import com.madrassa.donation.exception.ApiException;
import com.madrassa.donation.repository.ReceiptRepository;
import com.madrassa.donation.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ReceiptService {

    public record ReceiptFile(String filename, byte[] content) {
    }

    private final ReceiptRepository receiptRepository;
    private final ReceiptPdfGenerator pdfGenerator;
    private final AuthUserClient authUserClient;

    public ReceiptService(ReceiptRepository receiptRepository, ReceiptPdfGenerator pdfGenerator) {
        this(receiptRepository, pdfGenerator, null);
    }

    @Autowired
    public ReceiptService(ReceiptRepository receiptRepository,
                          ReceiptPdfGenerator pdfGenerator,
                          AuthUserClient authUserClient) {
        this.receiptRepository = receiptRepository;
        this.pdfGenerator = pdfGenerator;
        this.authUserClient = authUserClient;
    }

    /** RF-20 : emet le recu d'un don complete (appele dans la transaction de completion). */
    public Receipt issue(PayPalDonation donation) {
        Receipt receipt = receiptRepository.save(Receipt.issueFor(donation));
        receipt.setPdfUrl("/api/donations/receipts/" + receipt.getId() + "/pdf");
        return receipt;
    }

    /** CU-12 : telechargement reserve au donateur proprietaire ou a un ADMIN. */
    @Transactional(readOnly = true)
    public ReceiptFile download(UUID receiptId, AuthenticatedUser user) {
        Receipt receipt = receiptRepository.findById(receiptId)
                .orElseThrow(() -> ApiException.notFound("Reçu introuvable."));
        PayPalDonation donation = receipt.getDonation();
        boolean owner = donation.getDonorId().equals(user.userId());
        if (!owner && !"ADMIN".equals(user.role())) {
            throw ApiException.forbidden("Vous n'avez pas accès à ce reçu.");
        }
        String resolvedName = donation.getDonorName();
        String resolvedEmail = donation.getDonorEmail();
        if ((resolvedName == null || resolvedName.isBlank()) && authUserClient != null && donation.getDonorId() != null) {
            UserSummary summary = authUserClient.getSummary(donation.getDonorId());
            if (summary != null) {
                resolvedName = summary.fullName();
                if (resolvedEmail == null || resolvedEmail.isBlank()) {
                    resolvedEmail = summary.email();
                }
            }
        }
        byte[] pdf = pdfGenerator.generate(receipt, donation, resolvedName, resolvedEmail);
        return new ReceiptFile(receipt.getReceiptNumber() + ".pdf", pdf);
    }

    /** Verification publique d'un recu par son numero officiel (cible du QR code). */
    @Transactional(readOnly = true)
    public ReceiptVerificationResponse verify(String receiptNumber) {
        Receipt receipt = receiptRepository.findByReceiptNumber(receiptNumber.trim())
                .orElseThrow(() -> ApiException.notFound("Aucun reçu officiel ne correspond à ce numéro."));
        PayPalDonation d = receipt.getDonation();
        String destination = d.getNeedId() != null
                ? (d.getNeedTitle() != null && !d.getNeedTitle().isBlank()
                        ? d.getNeedTitle() + (d.getBeneficiaryName() != null ? " — " + d.getBeneficiaryName() : "")
                        : "Besoin scolaire soutenu")
                : "Fonds solidaire général MadrassaSolidarité";

        return new ReceiptVerificationResponse(
                true,
                receipt.getReceiptNumber(),
                receipt.getIssuedAt(),
                receipt.getAmount(),
                receipt.getCurrency(),
                d.getEquivalentMad(),
                FrenchAmountInWords.format(receipt.getAmount(), receipt.getCurrency()),
                maskDonorName(d.getDonorName()),
                destination,
                maskCaptureId(d.getPaypalCaptureId()),
                d.getStatus().name());
    }

    private static String maskDonorName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "Donateur vérifié";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].charAt(0) + "***";
        }
        return parts[0].charAt(0) + ". " + parts[parts.length - 1];
    }

    private static String maskCaptureId(String captureId) {
        if (captureId == null || captureId.isBlank()) {
            return "-";
        }
        if (captureId.length() <= 4) {
            return "****" + captureId;
        }
        return "****" + captureId.substring(captureId.length() - 4);
    }
}
