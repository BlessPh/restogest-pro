package com.restogest.backend.receipt.service;

import com.restogest.backend.common.exception.ApiException;
import com.restogest.backend.receipt.repository.ReceiptRepository;
import com.restogest.backend.receipt.repository.ReceiptRepository.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceiptService {
    private static final float WIDTH_80_MM = 226.77f;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
        .withZone(ZoneId.of("Africa/Kinshasa"));
    private final ReceiptRepository repository;

    public ReceiptService(ReceiptRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public byte[] generate(long billId) {
        ReceiptData receipt = repository.receipt(billId);
        if (receipt == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Addition inconnue");
        }
        if (!"PAID".equals(receipt.header().status())) {
            throw new ApiException(HttpStatus.CONFLICT, "BILL_NOT_PAID", "Le ticket est disponible après paiement complet");
        }
        try {
            return render(receipt);
        } catch (IOException exception) {
            throw new IllegalStateException("Impossible de générer le ticket PDF", exception);
        }
    }

    private byte[] render(ReceiptData receipt) throws IOException {
        List<TextLine> lines = content(receipt);
        float height = Math.max(320, 32 + lines.size() * 13f);
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(WIDTH_80_MM, height));
            document.addPage(page);
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                float y = height - 20;
                for (TextLine line : lines) {
                    stream.beginText();
                    stream.setFont(line.bold() ? bold : regular, line.size());
                    stream.newLineAtOffset(12, y);
                    stream.showText(ascii(trim(line.text(), line.size() >= 11 ? 31 : 38)));
                    stream.endText();
                    y -= 13;
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private List<TextLine> content(ReceiptData receipt) {
        ReceiptHeader h = receipt.header();
        List<TextLine> lines = new ArrayList<>();
        lines.add(new TextLine(h.restaurantName(), true, 12));
        lines.add(new TextLine(h.salesPoint(), false, 9));
        lines.add(new TextLine("Ticket " + h.number(), true, 10));
        lines.add(new TextLine("Table " + h.tableNumber() + "  " + DATE.format(h.closedAt()), false, 8));
        lines.add(new TextLine("--------------------------------------", false, 8));
        for (ReceiptLine item : receipt.lines()) {
            lines.add(new TextLine(quantity(item.quantity()) + " x " + item.label(), false, 9));
            lines.add(new TextLine("                         " + money(item.total()) + " " + h.currency(), false, 9));
        }
        lines.add(new TextLine("--------------------------------------", false, 8));
        lines.add(new TextLine("TOTAL: " + money(h.total()) + " " + h.currency(), true, 11));
        lines.add(new TextLine("PAIEMENTS", true, 9));
        for (ReceiptPayment payment : receipt.payments()) {
            lines.add(new TextLine(payment.method() + "  " + money(payment.amount()) + " " + payment.currency(), false, 9));
        }
        lines.add(new TextLine("Merci et à bientôt", true, 9));
        return lines;
    }

    private String money(BigDecimal value) {
        return value.setScale(2).toPlainString();
    }

    private String quantity(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private String trim(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + ".";
    }

    private String ascii(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private record TextLine(String text, boolean bold, float size) {}
}
