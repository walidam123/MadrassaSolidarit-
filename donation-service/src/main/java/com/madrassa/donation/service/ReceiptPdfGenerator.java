package com.madrassa.donation.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.madrassa.donation.entity.PayPalDonation;
import com.madrassa.donation.entity.Receipt;
import com.madrassa.donation.exception.ApiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Genere un recu officiel de don PDF au design sobre, epure et imprimable (OpenPDF + QR code ZXing),
 * sans exposer d'identifiants techniques internes (UUID, URL locale, jargon API) ni l'email complet en clair.
 */
@Component
public class ReceiptPdfGenerator {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // Palette sobre et imprimable
    private static final Color ACCENT = new Color(5, 122, 85);          // #057A55
    private static final Color INK_DARK = new Color(15, 23, 42);        // #0F172A
    private static final Color INK_BODY = new Color(51, 65, 85);        // #334155
    private static final Color INK_MUTED = new Color(100, 116, 139);    // #64748B
    private static final Color SURFACE_SOFT = new Color(248, 250, 252); // #F8FAFC
    private static final Color BORDER_LIGHT = new Color(226, 232, 240); // #E2E8F0

    private final String verifyBaseUrl;

    public ReceiptPdfGenerator() {
        this("http://localhost:8080");
    }

    @Autowired
    public ReceiptPdfGenerator(@Value("${receipt.verify-base-url:http://localhost:8080}") String verifyBaseUrl) {
        this.verifyBaseUrl = verifyBaseUrl.endsWith("/")
                ? verifyBaseUrl.substring(0, verifyBaseUrl.length() - 1)
                : verifyBaseUrl;
    }

    public byte[] generate(Receipt receipt, PayPalDonation donation) {
        return generate(receipt, donation, donation.getDonorName(), donation.getDonorEmail());
    }

    public byte[] generate(Receipt receipt, PayPalDonation donation, String donorNameOverride, String donorEmailOverride) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 46, 46, 42, 42);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            doc.open();

            addTopAccentLine(writer);
            doc.add(buildHeader(receipt));
            doc.add(spacer(18));
            doc.add(buildPartiesSection(donation, donorNameOverride, donorEmailOverride));
            doc.add(spacer(18));
            doc.add(buildFinancialTable(receipt, donation));
            doc.add(spacer(16));
            doc.add(buildAmountInWords(receipt));
            doc.add(spacer(24));
            doc.add(buildVerificationRow(receipt, donation));
            doc.add(spacer(24));
            doc.add(buildLegalFooter(receipt));

        } catch (DocumentException | IOException e) {
            throw ApiException.badGateway("Génération du reçu PDF impossible.");
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
        return out.toByteArray();
    }

    private static void addTopAccentLine(PdfWriter writer) {
        PdfContentByte cb = writer.getDirectContent();
        cb.saveState();
        cb.setColorFill(ACCENT);
        cb.rectangle(0, PageSize.A4.getHeight() - 4, PageSize.A4.getWidth(), 4);
        cb.fill();
        cb.restoreState();
    }

    private PdfPTable buildHeader(Receipt receipt) throws DocumentException {
        PdfPTable header = new PdfPTable(new float[]{60f, 40f});
        header.setWidthPercentage(100);

        Font brandFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, INK_DARK);
        Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 9f, INK_MUTED);

        Paragraph left = new Paragraph();
        left.setLeading(14f);
        left.add(new Chunk("MADRASSA ", brandFont));
        left.add(new Chunk("SOLIDARITÉ\n", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, ACCENT)));
        left.add(new Chunk("Plateforme de solidarité scolaire — Écoles & associations partenaires", subFont));

        PdfPCell leftCell = new PdfPCell(left);
        leftCell.setBorder(Rectangle.BOTTOM);
        leftCell.setBorderColor(BORDER_LIGHT);
        leftCell.setBorderWidth(1f);
        leftCell.setPaddingBottom(14f);
        leftCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        header.addCell(leftCell);

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, ACCENT);
        Font numFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, INK_DARK);
        Font dateFont = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, INK_MUTED);

        Paragraph right = new Paragraph();
        right.setAlignment(Element.ALIGN_RIGHT);
        right.setLeading(14f);
        right.add(new Chunk("REÇU OFFICIEL DE DON\n", titleFont));
        right.add(new Chunk("N° " + receipt.getReceiptNumber() + "\n", numFont));
        right.add(new Chunk("Émis le " + receipt.getIssuedAt().format(DATE_FMT), dateFont));

        PdfPCell rightCell = new PdfPCell(right);
        rightCell.setBorder(Rectangle.BOTTOM);
        rightCell.setBorderColor(BORDER_LIGHT);
        rightCell.setBorderWidth(1f);
        rightCell.setPaddingBottom(14f);
        rightCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        rightCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        header.addCell(rightCell);

        return header;
    }

    private PdfPTable buildPartiesSection(PayPalDonation donation, String donorNameOverride, String donorEmailOverride)
            throws DocumentException {
        PdfPTable grid = new PdfPTable(new float[]{48f, 4f, 48f});
        grid.setWidthPercentage(100);

        String donorName = notBlankOr(donorNameOverride, "Donateur MadrassaSolidarité");
        String maskedEmail = maskEmail(donorEmailOverride);

        Font labelF = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, INK_MUTED);
        Font mainF = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, INK_DARK);
        Font bodyF = FontFactory.getFont(FontFactory.HELVETICA, 9f, INK_BODY);

        Paragraph donorP = new Paragraph();
        donorP.setLeading(14f);
        donorP.add(new Chunk("DONATEUR\n", labelF));
        donorP.add(new Chunk(donorName + "\n", mainF));
        if (maskedEmail != null) {
            donorP.add(new Chunk("Contact : " + maskedEmail, bodyF));
        }

        PdfPCell donorCell = new PdfPCell(donorP);
        donorCell.setBorder(Rectangle.NO_BORDER);
        donorCell.setPadding(4f);
        grid.addCell(donorCell);

        PdfPCell divider = new PdfPCell(new Phrase(""));
        divider.setBorder(Rectangle.LEFT);
        divider.setBorderColor(BORDER_LIGHT);
        divider.setBorderWidth(0.8f);
        grid.addCell(divider);

        String destination = donation.getNeedId() != null
                ? notBlankOr(donation.getNeedTitle(), "Besoin scolaire soutenu")
                : "Fonds solidaire général MadrassaSolidarité";
        String establishment = donation.getNeedId() != null
                ? notBlankOr(donation.getBeneficiaryName(), "Établissement scolaire partenaire")
                : "Mutualisé au profit des écoles publiques partenaires";

        Paragraph benP = new Paragraph();
        benP.setLeading(14f);
        benP.add(new Chunk("BÉNÉFICIAIRE & AFFECTATION\n", labelF));
        benP.add(new Chunk(destination + "\n", mainF));
        benP.add(new Chunk(establishment, bodyF));
        if (donation.getNotes() != null && !donation.getNotes().isBlank()) {
            benP.add(new Chunk("\nMessage : « " + truncate(donation.getNotes().trim(), 80) + " »",
                    FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8.5f, INK_MUTED)));
        }

        PdfPCell benCell = new PdfPCell(benP);
        benCell.setBorder(Rectangle.NO_BORDER);
        benCell.setPadding(4f);
        grid.addCell(benCell);

        return grid;
    }

    private PdfPTable buildFinancialTable(Receipt receipt, PayPalDonation donation) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{48f, 30f, 22f});
        table.setWidthPercentage(100);

        addHeaderCell(table, "OBJET DU VERSEMENT", Element.ALIGN_LEFT);
        addHeaderCell(table, "RÉFÉRENCE PAYPAL", Element.ALIGN_LEFT);
        addHeaderCell(table, "MONTANT RÉGLÉ", Element.ALIGN_RIGHT);

        Font boldF = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, INK_DARK);
        Font subF = FontFactory.getFont(FontFactory.HELVETICA, 8.3f, INK_MUTED);
        Font amtF = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11.5f, ACCENT);

        String title = donation.getNeedId() != null
                ? "Don financier dédié à un besoin scolaire"
                : "Don financier au fonds solidaire général";

        Paragraph descP = new Paragraph();
        descP.setLeading(13.5f);
        descP.add(new Chunk(title + "\n", boldF));
        descP.add(new Chunk("Mode de règlement : Paiement en ligne sécurisé PayPal", subF));
        table.addCell(dataCell(descP, Element.ALIGN_LEFT, Color.WHITE));

        String txRef = notBlankOr(donation.getPaypalCaptureId(), notBlankOr(donation.getPaypalOrderId(), "—"));
        Paragraph refP = new Paragraph();
        refP.setLeading(13.5f);
        refP.add(new Chunk(txRef + "\n", boldF));
        String paidAtStr = (donation.getPaidAt() != null ? donation.getPaidAt() : receipt.getIssuedAt()).format(DATE_FMT);
        refP.add(new Chunk("Réglé le " + paidAtStr, subF));
        table.addCell(dataCell(refP, Element.ALIGN_LEFT, Color.WHITE));

        Paragraph amtP = new Paragraph();
        amtP.setAlignment(Element.ALIGN_RIGHT);
        amtP.setLeading(14f);
        amtP.add(new Chunk(receipt.getAmount().toPlainString() + " " + receipt.getCurrency(), amtF));
        if (donation.getEquivalentMad() != null) {
            amtP.add(new Chunk("\n≈ " + donation.getEquivalentMad().toPlainString() + " MAD", subF));
        }
        table.addCell(dataCell(amtP, Element.ALIGN_RIGHT, Color.WHITE));

        return table;
    }

    private static void addHeaderCell(PdfPTable table, String label, int align) {
        Font f = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, INK_BODY);
        PdfPCell c = new PdfPCell(new Phrase(label, f));
        c.setBackgroundColor(SURFACE_SOFT);
        c.setBorder(Rectangle.TOP | Rectangle.BOTTOM);
        c.setBorderColor(BORDER_LIGHT);
        c.setBorderWidth(1f);
        c.setHorizontalAlignment(align);
        c.setPaddingTop(8f);
        c.setPaddingBottom(8f);
        c.setPaddingLeft(8f);
        c.setPaddingRight(8f);
        table.addCell(c);
    }

    private static PdfPCell dataCell(Phrase content, int align, Color bg) {
        PdfPCell c = new PdfPCell(content);
        c.setBackgroundColor(bg);
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColor(BORDER_LIGHT);
        c.setBorderWidth(0.8f);
        c.setHorizontalAlignment(align);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPaddingTop(10f);
        c.setPaddingBottom(10f);
        c.setPaddingLeft(8f);
        c.setPaddingRight(8f);
        return c;
    }

    private PdfPTable buildAmountInWords(Receipt receipt) {
        PdfPTable box = new PdfPTable(1);
        box.setWidthPercentage(100);

        String words = FrenchAmountInWords.format(receipt.getAmount(), receipt.getCurrency());
        Font labelF = FontFactory.getFont(FontFactory.HELVETICA, 9f, INK_BODY);
        Font wordsF = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, INK_DARK);

        Paragraph p = new Paragraph();
        p.setLeading(14.5f);
        p.add(new Chunk("Arrêté le présent reçu officiel à la somme de : ", labelF));
        p.add(new Chunk(words + " (" + receipt.getAmount().toPlainString() + " " + receipt.getCurrency() + ").", wordsF));

        PdfPCell cell = new PdfPCell(p);
        cell.setBorder(Rectangle.LEFT);
        cell.setBorderColorLeft(ACCENT);
        cell.setBorderWidthLeft(2.5f);
        cell.setPaddingLeft(10f);
        cell.setPaddingTop(4f);
        cell.setPaddingBottom(4f);
        box.addCell(cell);
        return box;
    }

    private PdfPTable buildVerificationRow(Receipt receipt, PayPalDonation donation)
            throws DocumentException, IOException {
        PdfPTable row = new PdfPTable(new float[]{18f, 47f, 35f});
        row.setWidthPercentage(100);

        String verifyUrl = verifyBaseUrl + "/api/donations/receipts/verify/" + receipt.getReceiptNumber();
        Image qrImage = Image.getInstance(generateQrPng(verifyUrl, 120));
        qrImage.scaleAbsolute(72f, 72f);

        PdfPCell qrCell = new PdfPCell(qrImage, false);
        qrCell.setBorder(Rectangle.NO_BORDER);
        qrCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        qrCell.setPadding(2f);
        row.addCell(qrCell);

        Font qrTitle = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.8f, INK_DARK);
        Font qrBody = FontFactory.getFont(FontFactory.HELVETICA, 8.2f, INK_MUTED);

        Paragraph qrInfo = new Paragraph();
        qrInfo.setLeading(12.5f);
        qrInfo.add(new Chunk("Vérification d’authenticité\n", qrTitle));
        qrInfo.add(new Chunk("Scannez ce code QR pour vérifier la validité de ce reçu en ligne.\n", qrBody));
        qrInfo.add(new Chunk("Numéro officiel : " + receipt.getReceiptNumber(),
                FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.2f, INK_BODY)));

        PdfPCell infoCell = new PdfPCell(qrInfo);
        infoCell.setBorder(Rectangle.NO_BORDER);
        infoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        infoCell.setPaddingLeft(6f);
        row.addCell(infoCell);

        // Mention sobre de validation (sans gros bloc charge)
        String stampDate = (donation.getPaidAt() != null ? donation.getPaidAt() : receipt.getIssuedAt()).format(SHORT_DATE);
        Font paidF = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10.5f, ACCENT);
        Font metaF = FontFactory.getFont(FontFactory.HELVETICA, 8f, INK_MUTED);

        Paragraph statusP = new Paragraph();
        statusP.setAlignment(Element.ALIGN_RIGHT);
        statusP.setLeading(13.5f);
        statusP.add(new Chunk("PAYÉ ET VALIDÉ\n", paidF));
        statusP.add(new Chunk("Confirmé le " + stampDate + "\n", FontFactory.getFont(FontFactory.HELVETICA, 8.5f, INK_BODY)));
        statusP.add(new Chunk("Attestation électronique MadrassaSolidarité", metaF));

        PdfPCell statusCell = new PdfPCell(statusP);
        statusCell.setBorder(Rectangle.RIGHT);
        statusCell.setBorderColorRight(ACCENT);
        statusCell.setBorderWidthRight(2f);
        statusCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        statusCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        statusCell.setPaddingRight(10f);
        row.addCell(statusCell);

        return row;
    }

    private PdfPTable buildLegalFooter(Receipt receipt) {
        PdfPTable footer = new PdfPTable(1);
        footer.setWidthPercentage(100);

        Font footFont = FontFactory.getFont(FontFactory.HELVETICA, 7.8f, INK_MUTED);
        Font footBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.8f, INK_BODY);

        Paragraph p = new Paragraph();
        p.setLeading(11.5f);
        p.setAlignment(Element.ALIGN_CENTER);
        p.add(new Chunk("Merci pour votre soutien en faveur de la réussite scolaire. ", footBold));
        p.add(new Chunk("Aucune donnée bancaire n'est collectée ni conservée par MadrassaSolidarité : le règlement est traité de manière sécurisée par PayPal.\n", footFont));
        p.add(new Chunk("Document généré électroniquement par MadrassaSolidarité — Reçu " + receipt.getReceiptNumber(), footFont));

        PdfPCell cell = new PdfPCell(p);
        cell.setBorder(Rectangle.TOP);
        cell.setBorderColor(BORDER_LIGHT);
        cell.setBorderWidth(0.8f);
        cell.setPaddingTop(10f);
        footer.addCell(cell);
        return footer;
    }

    /** Masque partiellement l'email sur le recu imprime pour proteger la confidentialite (ex: k***@gmail.com). */
    static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String trimmed = email.trim();
        int at = trimmed.indexOf('@');
        if (at <= 1) {
            return "***" + (at >= 0 ? trimmed.substring(at) : "");
        }
        return trimmed.charAt(0) + "***" + trimmed.substring(at);
    }

    private static byte[] generateQrPng(String content, int size) throws IOException {
        try {
            QRCodeWriter qrWriter = new QRCodeWriter();
            Map<EncodeHintType, Object> hints = Map.of(
                    EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name(),
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN, 1);
            BitMatrix matrix = qrWriter.encode(content, BarcodeFormat.QR_CODE, size, size, hints);
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", png);
            return png.toByteArray();
        } catch (WriterException e) {
            throw new IOException("Generation du QR code impossible", e);
        }
    }

    private static Paragraph spacer(float points) {
        Paragraph p = new Paragraph(" ");
        p.setLeading(points);
        p.setSpacingAfter(0);
        return p;
    }

    private static String notBlankOr(String v, String fallback) {
        return (v != null && !v.isBlank()) ? v.trim() : fallback;
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
