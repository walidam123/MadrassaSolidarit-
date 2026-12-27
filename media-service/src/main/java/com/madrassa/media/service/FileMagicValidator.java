package com.madrassa.media.service;

import com.madrassa.media.exception.ApiException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Verification stricte des fichiers par signature binaire (magic bytes) :
 * - Images : JPEG (FF D8 FF), PNG (89 50 4E 47 0D 0A 1A 0A), WebP (RIFF....WEBP) ; SVG explicitement interdit.
 * - Documents : PDF (%PDF-).
 */
@Component
public class FileMagicValidator {

    public static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    public static final long MAX_DOCUMENT_BYTES = 10L * 1024 * 1024;

    public record ValidatedMedia(byte[] bytes, String detectedContentType, String safeFilename) {
    }

    public ValidatedMedia validateImage(MultipartFile file) {
        byte[] bytes = readAndCheckSize(file, MAX_IMAGE_BYTES, "5 Mo");
        String contentType = detectImageContentType(bytes);
        if (contentType == null) {
            throw ApiException.badRequest(
                    "Format d'image non autorise : seuls JPEG, PNG et WebP sont acceptes (SVG interdit)");
        }
        String fallbackExt = switch (contentType) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        return new ValidatedMedia(bytes, contentType, sanitizeFilename(file.getOriginalFilename(), "photo" + fallbackExt));
    }

    public ValidatedMedia validatePdf(MultipartFile file) {
        byte[] bytes = readAndCheckSize(file, MAX_DOCUMENT_BYTES, "10 Mo");
        if (!isPdf(bytes)) {
            throw ApiException.badRequest("Format de justificatif invalide : seul un fichier PDF authentique est accepte");
        }
        String safe = sanitizeFilename(file.getOriginalFilename(), "justificatif.pdf");
        if (!safe.toLowerCase().endsWith(".pdf")) {
            safe = safe + ".pdf";
        }
        return new ValidatedMedia(bytes, "application/pdf", safe);
    }

    private static byte[] readAndCheckSize(MultipartFile file, long maxBytes, String maxLabel) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Le fichier envoye est vide");
        }
        if (file.getSize() > maxBytes) {
            throw ApiException.payloadTooLarge("Fichier trop volumineux (limite : " + maxLabel + ")");
        }
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length == 0) {
                throw ApiException.badRequest("Le fichier envoye est vide");
            }
            if (bytes.length > maxBytes) {
                throw ApiException.payloadTooLarge("Fichier trop volumineux (limite : " + maxLabel + ")");
            }
            return bytes;
        } catch (IOException e) {
            throw ApiException.badRequest("Impossible de lire le fichier envoye");
        }
    }

    private static String detectImageContentType(byte[] b) {
        // JPEG : FF D8 FF
        if (b.length >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        // PNG : 89 50 4E 47 0D 0A 1A 0A
        if (b.length >= 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 0x50
                && b[2] == 0x4E
                && b[3] == 0x47
                && b[4] == 0x0D
                && b[5] == 0x0A
                && b[6] == 0x1A
                && b[7] == 0x0A) {
            return "image/png";
        }
        // WebP : "RIFF" [4 bytes size] "WEBP"
        if (b.length >= 12
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private static boolean isPdf(byte[] b) {
        return b.length >= 5
                && b[0] == '%'
                && b[1] == 'P'
                && b[2] == 'D'
                && b[3] == 'F'
                && b[4] == '-';
    }

    static String sanitizeFilename(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String stripped = raw.replace('\\', '/');
        int slash = stripped.lastIndexOf('/');
        if (slash >= 0) {
            stripped = stripped.substring(slash + 1);
        }
        String cleaned = stripped.replaceAll("[^a-zA-Z0-9._\\- ]", "_").trim();
        if (cleaned.isBlank() || cleaned.equals(".") || cleaned.equals("..")) {
            return fallback;
        }
        return cleaned.length() > 120 ? cleaned.substring(cleaned.length() - 120) : cleaned;
    }
}
