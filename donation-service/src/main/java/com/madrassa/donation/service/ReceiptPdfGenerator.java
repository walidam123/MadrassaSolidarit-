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
 * Genere un recu officiel de don PDF au design institutionnel (OpenPDF + QR code ZXing).
 */
@Component
public class ReceiptPdfGenerator {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // Palette institutionnelle MadrassaSolidarite
    private static final Color EMERALD_DARK = new Color(6, 78, 59);       // #064E3B
    private static final Color EMERALD_PRIMARY = new Color(5, 150, 105);  // #059669
    private static final Color EMERALD_SOFT = new Color(236, 253, 245);   // #ECFDF5
    private static final Color EMERALD_BORDER = new Color(167, 243, 208); // #A7F3D0
    private static final Color SLATE_DARK = new Color(15, 23, 42);        // #0F172A
    private static final Color SLATE_TEXT = new Color(51, 65, 85);        // #334155
    private static final Color SLATE_MUTED = new Color(100, 116, 139);    // #64748B
    private static final Color SLATE_LIGHT = new Color(248, 250, 252);    // #F8FAFC
    private static final Color SLATE_BORDER = new Color(226, 232, 240);   // #E2E8F0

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
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 38, 38, 34, 34);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            doc.open();

            addTopAccentStrip(writer);
            doc.add(buildHeaderBanner(receipt));
            doc.add(spacer(14));
            doc.add(buildPartiesSection(donation));
            doc.add(spacer(14));
            doc.add(buildFinancialTable(receipt, donation));
            doc.add(spacer(12));
            doc.add(buildAmountInWordsBox(receipt));
            doc.add(spacer(16));
            doc.add(buildVerificationAndStampSection(receipt, donation));
            doc.add(spacer(16));
            doc.add(buildLegalFooter(receipt, donation));

        } catch (DocumentException | IOException e) {
            throw ApiException.badGateway("Generation du recu PDF impossible");
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
        return out.toByteArray();
    }

    private static void addTopAccentStrip(PdfWriter writer) {
        PdfContentByte cb = writer.getDirectContent();
        cb.saveState();
        cb.setColorFill(EMERALD_PRIMARY);
        cb.rectangle(0, PageSize.A4.getHeight() - 8, PageSize.A4.getWidth(), 8);
        cb.fill();
        cb.restoreState();
    }

    private PdfPTable buildHeaderBanner(Receipt receipt) throws DocumentException {
        PdfPTable header = new PdfPTable(new float[]{11f, 54f, 35f});
        header.setWidthPercentage(100);

        // Cellule 1 : Embleme vectoriel (bouclier + livre ouvert)
        PdfPCell logoCell = new PdfPCell();
        logoCell.setBackgroundColor(EMERALD_DARK);
        logoCell.setBorder(Rectangle.NO_BORDER);
        logoCell.setFixedHeight(74f);
        logoCell.setCellEvent((cell, pos, canvases) -> drawVectorLogo(canvases[PdfPTable.TEXTCANVAS], pos));
        header.addCell(logoCell);

        // Cellule 2 : Identite de la plateforme
        Font brandFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 17, Color.WHITE);
        Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 9.2f, new Color(209, 250, 229));
        Font metaFont = FontFactory.getFont(FontFactory.HELVETICA, 8f, new Color(167, 243, 208));

        Paragraph brandBlock = new Paragraph();
        brandBlock.setLeading(14f);
        brandBlock.add(new Chunk("MADRASSA SOLIDARITÉ\n", brandFont));
        brandBlock.add(new Chunk("Plateforme solidaire pour les écoles & associations\n", subFont));
        brandBlock.add(new Chunk("portail.madrassasolidarite.ma  •  Service des dons vérifiés", metaFont));

        PdfPCell brandCell = new PdfPCell(brandBlock);
        brandCell.setBackgroundColor(EMERALD_DARK);
        brandCell.setBorder(Rectangle.NO_BORDER);
        brandCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        brandCell.setPaddingTop(10f);
        brandCell.setPaddingBottom(10f);
        brandCell.setPaddingLeft(4f);
        header.addCell(brandCell);

        // Cellule 3 : Encadre numero de recu & date
        Font badgeLabel = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, new Color(167, 243, 208));
        Font badgeNumber = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12.5f, Color.WHITE);
        Font badgeDate = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, new Color(236, 253, 245));

        Paragraph numBlock = new Paragraph();
        numBlock.setAlignment(Element.ALIGN_RIGHT);
        numBlock.setLeading(14f);
        numBlock.add(new Chunk("REÇU OFFICIEL DE DON\n", badgeLabel));
        numBlock.add(new Chunk("N° " + receipt.getReceiptNumber() + "\n", badgeNumber));
        numBlock.add(new Chunk("Émis le " + receipt.getIssuedAt().format(DATE_FMT), badgeDate));

        PdfPCell numCell = new PdfPCell(numBlock);
        numCell.setBackgroundColor(new Color(4, 108, 78));
        numCell.setBorder(Rectangle.NO_BORDER);
        numCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        numCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        numCell.setPadding(12f);
        header.addCell(numCell);

        return header;
    }

    private static void drawVectorLogo(PdfContentByte cb, Rectangle pos) {
        cb.saveState();
        float cx = pos.getLeft() + pos.getWidth() / 2f + 4f;
        float cy = pos.getBottom() + pos.getHeight() / 2f;

        // Cercle / medaillon emeraude clair
        cb.setColorFill(EMERALD_PRIMARY);
        cb.circle(cx, cy, 20f);
        cb.fill();

        cb.setColorStroke(Color.WHITE);
        cb.setLineWidth(1.5f);
        cb.circle(cx, cy, 20f);
        cb.stroke();

        // Livre ouvert stylise au centre
        cb.setColorFill(Color.WHITE);
        // Page gauche
        cb.moveTo(cx - 1f, cy - 8f);
        cb.lineTo(cx - 11f, cy - 5f);
        cb.lineTo(cx - 11f, cy + 7f);
        cb.lineTo(cx - 1f, cy + 4f);
        cb.closePathFillStroke();
        // Page droite
        cb.moveTo(cx + 1f, cy - 8f);
        cb.lineTo(cx + 11f, cy - 5f);
        cb.lineTo(cx + 11f, cy + 7f);
        cb.lineTo(cx + 1f, cy + 4f);
        cb.closePathFillStroke();

        cb.restoreState();
    }

    private PdfPTable buildPartiesSection(PayPalDonation donation) throws DocumentException {
        PdfPTable grid = new PdfPTable(new float[]{48.5f, 3f, 48.5f});
        grid.setWidthPercentage(100);

        String donorName = notBlankOr(donation.getDonorName(), "Donateur MadrassaSolidarité");
        String donorEmail = notBlankOr(donation.getDonorEmail(), "Compte authentifié");
        String donorRef = donation.getDonorId() != null ? donation.getDonorId().toString() : "-";

        PdfPCell donorCard = partyCard(
                "DONATEUR",
                donorName,
                "Email : " + donorEmail,
                "Réf. donateur : " + donorRef);

        String destinationTitle = donation.getNeedId() != null
                ? notBlankOr(donation.getNeedTitle(), "Besoin scolaire #" + shortUuid(donation.getNeedId()))
                : "Fonds solidaire général MadrassaSolidarité";
        String structureLabel = donation.getNeedId() != null
                ? "Établissement : " + notBlankOr(donation.getBeneficiaryName(), "Structure scolaire partenaire vérifiée")
                : "Affectation : Mutualisé au profit des écoles publiques validées";
        String notesLine = donation.getNotes() != null && !donation.getNotes().isBlank()
                ? "Message : « " + truncate(donation.getNotes().trim(), 70) + " »"
                : "Statut bénéficiaire : Structure contrôlée par l'administration";

        PdfPCell beneficiaryCard = partyCard(
                "BÉNÉFICIAIRE & AFFECTATION",
                destinationTitle,
                structureLabel,
                notesLine);

        PdfPCell gap = new PdfPCell(new Phrase(""));
        gap.setBorder(Rectangle.NO_BORDER);

        grid.addCell(donorCard);
        grid.addCell(gap);
        grid.addCell(beneficiaryCard);
        return grid;
    }

    private static PdfPCell partyCard(String header, String mainTitle, String line1, String line2) {
        Font hFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, EMERALD_PRIMARY);
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, SLATE_DARK);
        Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 8.8f, SLATE_TEXT);
        Font mutedFont = FontFactory.getFont(FontFactory.HELVETICA, 8f, SLATE_MUTED);

        Paragraph p = new Paragraph();
        p.setLeading(13.5f);
        p.add(new Chunk(header + "\n", hFont));
        p.add(new Chunk(mainTitle + "\n", titleFont));
        p.add(new Chunk(line1 + "\n", bodyFont));
        p.add(new Chunk(line2, mutedFont));

        PdfPCell cell = new PdfPCell(p);
        cell.setBackgroundColor(SLATE_LIGHT);
        cell.setBorderColor(SLATE_BORDER);
        cell.setBorderWidth(1f);
        cell.setPadding(11f);
        return cell;
    }

    private PdfPTable buildFinancialTable(Receipt receipt, PayPalDonation donation) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{40f, 26f, 14f, 20f});
        table.setWidthPercentage(100);

        addTableHeader(table, "DÉSIGNATION DU VERSEMENT", Element.ALIGN_LEFT);
        addTableHeader(table, "RÉFÉRENCES PAYPAL", Element.ALIGN_LEFT);
        addTableHeader(table, "DEVISE", Element.ALIGN_CENTER);
        addTableHeader(table, "MONTANT RÉGLÉ", Element.ALIGN_RIGHT);

        String desc = donation.getNeedId() != null
                ? "Contribution financière dédiée à un besoin scolaire"
                : "Contribution financière au fonds solidaire général";
        String subDesc = "Mode : PayPal Checkout (Orders v2 — Capture serveur)";

        Font mainF = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, SLATE_DARK);
        Font subF = FontFactory.getFont(FontFactory.HELVETICA, 8f, SLATE_MUTED);
        Font amountF = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, EMERALD_DARK);

        Paragraph descP = new Paragraph();
        descP.setLeading(13f);
        descP.add(new Chunk(desc + "\n", mainF));
        descP.add(new Chunk(subDesc, subF));
        table.addCell(bodyCell(descP, Element.ALIGN_LEFT, Color.WHITE));

        Paragraph refP = new Paragraph();
        refP.setLeading(12.5f);
        refP.add(new Chunk("Commande : " + notBlankOr(donation.getPaypalOrderId(), "-") + "\n", subF));
        refP.add(new Chunk("Capture : " + notBlankOr(donation.getPaypalCaptureId(), "-"), mainF));
        table.addCell(bodyCell(refP, Element.ALIGN_LEFT, Color.WHITE));

        table.addCell(bodyCell(new Phrase(receipt.getCurrency(), mainF), Element.ALIGN_CENTER, Color.WHITE));
        table.addCell(bodyCell(
                new Phrase(receipt.getAmount().toPlainString() + " " + receipt.getCurrency(), amountF),
                Element.ALIGN_RIGHT, Color.WHITE));

        // Ligne recapitulatif equivalent MAD + date de paiement
        String paidAtStr = (donation.getPaidAt() != null ? donation.getPaidAt() : receipt.getIssuedAt()).format(DATE_FMT);
        PdfPCell metaLeft = bodyCell(
                new Phrase("Date de validation serveur : " + paidAtStr, subF),
                Element.ALIGN_LEFT, SLATE_LIGHT);
        metaLeft.setColspan(2);
        table.addCell(metaLeft);

        String madText = donation.getEquivalentMad() != null
                ? "Équivalent indicatif : " + donation.getEquivalentMad().toPlainString() + " MAD"
                : "Paiement international vérifié";
        PdfPCell metaRight = bodyCell(
                new Phrase(madText, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.8f, SLATE_TEXT)),
                Element.ALIGN_RIGHT, SLATE_LIGHT);
        metaRight.setColspan(2);
        table.addCell(metaRight);

        return table;
    }

    private static void addTableHeader(PdfPTable table, String label, int align) {
        Font f = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.2f, Color.WHITE);
        PdfPCell c = new PdfPCell(new Phrase(label, f));
        c.setBackgroundColor(SLATE_DARK);
        c.setBorderColor(SLATE_DARK);
        c.setHorizontalAlignment(align);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPaddingTop(8f);
        c.setPaddingBottom(8f);
        c.setPaddingLeft(9f);
        c.setPaddingRight(9f);
        table.addCell(c);
    }

    private static PdfPCell bodyCell(Phrase content, int align, Color bg) {
        PdfPCell c = new PdfPCell(content);
        c.setBackgroundColor(bg);
        c.setBorderColor(SLATE_BORDER);
        c.setBorderWidth(0.8f);
        c.setHorizontalAlignment(align);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPadding(9f);
        return c;
    }

    private PdfPTable buildAmountInWordsBox(Receipt receipt) {
        PdfPTable box = new PdfPTable(1);
        box.setWidthPercentage(100);

        String words = FrenchAmountInWords.format(receipt.getAmount(), receipt.getCurrency());
        Font labelF = FontFactory.getFont(FontFactory.HELVETICA, 8.8f, EMERALD_DARK);
        Font wordsF = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10.5f, EMERALD_DARK);

        Paragraph p = new Paragraph();
        p.setLeading(14f);
        p.add(new Chunk("Arrêté le présent reçu officiel à la somme de :\n", labelF));
        p.add(new Chunk("« " + words + " (" + receipt.getAmount().toPlainString() + " " + receipt.getCurrency() + ") »", wordsF));

        PdfPCell cell = new PdfPCell(p);
        cell.setBackgroundColor(EMERALD_SOFT);
        cell.setBorderColor(EMERALD_BORDER);
        cell.setBorderWidth(1f);
        cell.setBorderWidthLeft(4f);
        cell.setBorderColorLeft(EMERALD_PRIMARY);
        cell.setPadding(11f);
        box.addCell(cell);
        return box;
    }

    private PdfPTable buildVerificationAndStampSection(Receipt receipt, PayPalDonation donation)
            throws DocumentException, IOException {
        PdfPTable row = new PdfPTable(new float[]{22f, 40f, 38f});
        row.setWidthPercentage(100);

        String verifyUrl = verifyBaseUrl + "/api/donations/receipts/verify/" + receipt.getReceiptNumber();
        Image qrImage = Image.getInstance(generateQrPng(verifyUrl, 130));
        qrImage.scaleAbsolute(88f, 88f);

        PdfPCell qrCell = new PdfPCell(qrImage, false);
        qrCell.setBorderColor(SLATE_BORDER);
        qrCell.setBorderWidth(0.8f);
        qrCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        qrCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        qrCell.setPadding(6f);
        row.addCell(qrCell);

        Font qrTitle = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, SLATE_DARK);
        Font qrBody = FontFactory.getFont(FontFactory.HELVETICA, 8.2f, SLATE_TEXT);
        Font qrLink = FontFactory.getFont(FontFactory.COURIER, 7.2f, EMERALD_DARK);

        Paragraph qrInfo = new Paragraph();
        qrInfo.setLeading(12.5f);
        qrInfo.add(new Chunk("VÉRIFICATION D'AUTHENTICITÉ (QR)\n", qrTitle));
        qrInfo.add(new Chunk("Scannez ce code ou consultez l'adresse ci-dessous pour contrôler en temps réel la validité du reçu auprès du serveur MadrassaSolidarité :\n", qrBody));
        qrInfo.add(new Chunk(verifyUrl, qrLink));

        PdfPCell infoCell = new PdfPCell(qrInfo);
        infoCell.setBorderColor(SLATE_BORDER);
        infoCell.setBorderWidth(0.8f);
        infoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        infoCell.setPadding(10f);
        row.addCell(infoCell);

        // Cachet officiel "PAYE & VERIFIE"
        String stampDate = (donation.getPaidAt() != null ? donation.getPaidAt() : receipt.getIssuedAt()).format(SHORT_DATE);
        PdfPCell stampCell = new PdfPCell();
        stampCell.setBorderColor(SLATE_BORDER);
        stampCell.setBorderWidth(0.8f);
        stampCell.setFixedHeight(100f);
        stampCell.setCellEvent((c, pos, canvases) -> drawPaidStamp(canvases[PdfPTable.TEXTCANVAS], pos, stampDate));
        row.addCell(stampCell);

        return row;
    }

    private static void drawPaidStamp(PdfContentByte cb, Rectangle pos, String stampDate) {
        cb.saveState();
        float w = 156f;
        float h = 58f;
        float x = pos.getLeft() + (pos.getWidth() - w) / 2f;
        float y = pos.getBottom() + (pos.getHeight() - h) / 2f + 6f;

        cb.setColorStroke(EMERALD_PRIMARY);
        cb.setColorFill(EMERALD_SOFT);
        cb.setLineWidth(1.8f);
        cb.roundRectangle(x, y, w, h, 6f);
        cb.fillStroke();

        cb.setLineWidth(0.7f);
        cb.roundRectangle(x + 3.5f, y + 3.5f, w - 7f, h - 7f, 4f);
        cb.stroke();

        try {
            var bfBold = com.lowagie.text.pdf.BaseFont.createFont(
                    com.lowagie.text.pdf.BaseFont.HELVETICA_BOLD,
                    com.lowagie.text.pdf.BaseFont.WINANSI,
                    com.lowagie.text.pdf.BaseFont.NOT_EMBEDDED);
            var bfReg = com.lowagie.text.pdf.BaseFont.createFont(
                    com.lowagie.text.pdf.BaseFont.HELVETICA,
                    com.lowagie.text.pdf.BaseFont.WINANSI,
                    com.lowagie.text.pdf.BaseFont.NOT_EMBEDDED);

            cb.beginText();
            cb.setColorFill(EMERALD_DARK);
            cb.setFontAndSize(bfBold, 11.5f);
            cb.showTextAligned(Element.ALIGN_CENTER, "PAYÉ & VÉRIFIÉ", x + w / 2f, y + 36f, 0);
            cb.setFontAndSize(bfReg, 7.8f);
            cb.showTextAligned(Element.ALIGN_CENTER, "CAPTURE SERVEUR PAYPAL", x + w / 2f, y + 23f, 0);
            cb.showTextAligned(Element.ALIGN_CENTER, "Validé le " + stampDate, x + w / 2f, y + 11f, 0);
            cb.endText();

            cb.beginText();
            cb.setColorFill(SLATE_MUTED);
            cb.setFontAndSize(bfReg, 7.3f);
            cb.showTextAligned(Element.ALIGN_CENTER, "Cachet électronique MadrassaSolidarité",
                    pos.getLeft() + pos.getWidth() / 2f, pos.getBottom() + 7f, 0);
            cb.endText();
        } catch (DocumentException | IOException ignored) {
            // Police standard Helvetica toujours disponible
        }
        cb.restoreState();
    }

    private PdfPTable buildLegalFooter(Receipt receipt, PayPalDonation donation) {
        PdfPTable footer = new PdfPTable(1);
        footer.setWidthPercentage(100);

        Font footFont = FontFactory.getFont(FontFactory.HELVETICA, 7.8f, SLATE_MUTED);
        Font footBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.8f, SLATE_TEXT);

        Paragraph p = new Paragraph();
        p.setLeading(11.5f);
        p.setAlignment(Element.ALIGN_CENTER);
        p.add(new Chunk("Merci pour votre engagement solidaire en faveur de la réussite scolaire. ", footBold));
        p.add(new Chunk("Conformément à notre politique de sécurité (RG-04 / PCI-DSS), aucune donnée de carte ou de compte bancaire n'est collectée ni conservée par MadrassaSolidarité : la transaction a été traitée exclusivement par PayPal.\n", footFont));
        p.add(new Chunk("Document généré électroniquement — Reçu " + receipt.getReceiptNumber()
                + " • ID Don : " + (donation.getId() != null ? donation.getId() : "-"), footFont));

        PdfPCell cell = new PdfPCell(p);
        cell.setBorder(Rectangle.TOP);
        cell.setBorderColor(SLATE_BORDER);
        cell.setBorderWidth(0.8f);
        cell.setPaddingTop(9f);
        cell.setBorderWidthBottom(0);
        cell.setBorderWidthLeft(0);
        cell.setBorderWidthRight(0);
        footer.addCell(cell);
        return footer;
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

    private static String shortUuid(java.util.UUID id) {
        return id == null ? "-" : id.toString().substring(0, 8).toUpperCase();
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
