package com.mycompany.freelancemanager;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

public class InvoicePdf {
    private final PDDocument doc = new PDDocument();
    private final PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private final PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private PDPageContentStream page;
    private float y;

    public static void write(File file, int number, String from, String payment,
            Client client, List<InvoiceLine> lines) throws IOException {
        InvoicePdf pdf = new InvoicePdf();
        try (PDDocument doc = pdf.doc) {
            pdf.newPage();
            pdf.line("INVOICE #" + number, 20, true);
            pdf.line("Date: " + LocalDate.now(), 11, false);
            pdf.block("From", from);
            pdf.block("Bill to", client.name() + "\n" + client.email());
            pdf.y -= 10;
            pdf.row(true, "Date", "Project", "Time", "Rate (R)", "Amount (R)");
            BigDecimal total = BigDecimal.ZERO;
            for (InvoiceLine l : lines) {
                TimeEntry t = l.entry();
                pdf.row(false, LocalDate.ofInstant(t.started(), ZoneId.systemDefault()).toString(),
                        t.project(), t.duration(), t.rate().toPlainString(),
                        t.earned().toPlainString());
                total = total.add(t.earned());
            }
            pdf.y -= 8;
            pdf.line("Total due: R" + total.toPlainString(), 14, true);
            pdf.block("Payment details", payment);
            pdf.page.close();
            doc.save(file);
        }
    }

    private void newPage() throws IOException {
        if (page != null) {
            page.close();
        }
        PDPage next = new PDPage(PDRectangle.A4);
        doc.addPage(next);
        page = new PDPageContentStream(doc, next);
        y = 790;
    }

    private void text(String value, float x, int size, boolean heavy) throws IOException {
        // The built-in font can't draw emoji or control characters
        String safe = value.replaceAll("[^\\x20-\\x7E\\xA0-\\xFF]", "").strip();
        page.beginText();
        page.setFont(heavy ? bold : regular, size);
        page.newLineAtOffset(x, y);
        page.showText(safe);
        page.endText();
    }

    private void line(String value, int size, boolean heavy) throws IOException {
        if (y < 60) {
            newPage();
        }
        text(value, 50, size, heavy);
        y -= size + 7;
    }

    private void block(String heading, String body) throws IOException {
        if (body.isBlank()) {
            return;
        }
        y -= 10;
        line(heading, 11, true);
        for (String part : body.split("\n")) {
            line(part.strip(), 11, false);
        }
    }

    private void row(boolean heavy, String date, String project, String time,
            String rate, String amount) throws IOException {
        if (y < 60) {
            newPage();
        }
        String title = project.length() > 32 ? project.substring(0, 29) + "..." : project;
        text(date, 50, 10, heavy);
        text(title, 125, 10, heavy);
        text(time, 340, 10, heavy);
        text(rate, 405, 10, heavy);
        text(amount, 475, 10, heavy);
        y -= 17;
    }
}
