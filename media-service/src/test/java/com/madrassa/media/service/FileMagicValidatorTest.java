package com.madrassa.media.service;

import com.madrassa.media.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileMagicValidatorTest {

    private final FileMagicValidator validator = new FileMagicValidator();

    @Test
    void acceptsAuthenticPngJpegWebpAndPdf() {
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
        var validPng = validator.validateImage(new MockMultipartFile("file", "ecole.png", "image/png", png));
        assertThat(validPng.detectedContentType()).isEqualTo("image/png");
        assertThat(validPng.safeFilename()).isEqualTo("ecole.png");

        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
        var validJpeg = validator.validateImage(new MockMultipartFile("file", "../facade ecole.jpg", "image/jpeg", jpeg));
        assertThat(validJpeg.detectedContentType()).isEqualTo("image/jpeg");
        assertThat(validJpeg.safeFilename()).isEqualTo("facade ecole.jpg");

        byte[] webp = "RIFF1234WEBPdata".getBytes(StandardCharsets.US_ASCII);
        var validWebp = validator.validateImage(new MockMultipartFile("file", "cour.webp", "image/webp", webp));
        assertThat(validWebp.detectedContentType()).isEqualTo("image/webp");

        byte[] pdf = "%PDF-1.7\n1 0 obj\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        var validPdf = validator.validatePdf(new MockMultipartFile("file", "recepisse_association.pdf", "application/pdf", pdf));
        assertThat(validPdf.detectedContentType()).isEqualTo("application/pdf");
        assertThat(validPdf.safeFilename()).isEqualTo("recepisse_association.pdf");
    }

    @Test
    void rejectsSvgAndSpoofedFiles() {
        byte[] svg = "<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>"
                .getBytes(StandardCharsets.UTF_8);
        MockMultipartFile svgAsPng = new MockMultipartFile("file", "xss.png", "image/png", svg);

        assertThatThrownBy(() -> validator.validateImage(svgAsPng))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        byte[] fakePdf = "MZ-executable-disguised-as-pdf".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile spoofedPdf = new MockMultipartFile("file", "statuts.pdf", "application/pdf", fakePdf);

        assertThatThrownBy(() -> validator.validatePdf(spoofedPdf))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
