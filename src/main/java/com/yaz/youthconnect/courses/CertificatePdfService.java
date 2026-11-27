package com.yaz.youthconnect.courses;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * Replacement for utils/certificate_generator.py (xhtml2pdf). Draws the same
 * 1000 x 617 certificate: background image, user name in upper case
 * (#6c016e, 40pt) and the course title (#0e0d0d, 20pt), centred.
 */
@Service
public class CertificatePdfService {

    private static final float WIDTH = 1000f;
    private static final float HEIGHT = 617f;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMMM dd, yyyy", Locale.ENGLISH)
            .withZone(ZoneOffset.UTC);

    public byte[] render(CourseCertificate certificate) throws IOException {
        String name = safe(certificate.getUser().getFullName()).toUpperCase(Locale.ROOT);
        String course = safe(certificate.getCourse().getTitle());

        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(WIDTH, HEIGHT));
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.setNonStrokingColor(new Color(0xFC, 0xF8, 0xD3));
                cs.addRect(0, 0, WIDTH, HEIGHT);
                cs.fill();

                ClassPathResource bg = new ClassPathResource("static/certificates/certificate.png");
                if (bg.exists()) {
                    try (InputStream in = bg.getInputStream()) {
                        PDImageXObject image = PDImageXObject.createFromByteArray(doc, in.readAllBytes(), "certificate.png");
                        cs.drawImage(image, 0, 0, WIDTH, HEIGHT);
                    }
                }

                PDFont font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
                // h1: padding-top 250px, 40px font -> baseline ~ 290px from the top
                centered(cs, font, 40, new Color(0x6c, 0x01, 0x6e), name, HEIGHT - 290);
                // p: 20px font right below the name
                centered(cs, font, 20, new Color(0x0e, 0x0d, 0x0d), course, HEIGHT - 330);
            }
            doc.getDocumentInformation().setTitle("Certificate of Completion");
            doc.getDocumentInformation().setSubject(certificate.getCertificateNumber()
                    + (certificate.getIssuedAt() == null ? "" : " - " + DATE.format(certificate.getIssuedAt())));
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static void centered(PDPageContentStream cs, PDFont font, float size, Color color, String text, float y)
            throws IOException {
        String printable = printable(font, text);
        float width = font.getStringWidth(printable) / 1000 * size;
        cs.beginText();
        cs.setFont(font, size);
        cs.setNonStrokingColor(color);
        cs.newLineAtOffset((WIDTH - width) / 2, y);
        cs.showText(printable);
        cs.endText();
    }

    /** Standard fonts only cover WinAnsi; drop characters they cannot encode. */
    private static String printable(PDFont font, String text) {
        StringBuilder sb = new StringBuilder();
        text.codePoints().forEach(cp -> {
            String ch = new String(Character.toChars(cp));
            try {
                font.encode(ch);
                sb.append(ch);
            } catch (IllegalArgumentException | IOException e) {
                sb.append('?');
            }
        });
        return sb.toString();
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
