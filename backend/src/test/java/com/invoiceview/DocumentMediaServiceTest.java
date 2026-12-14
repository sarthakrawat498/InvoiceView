package com.invoiceview;

import com.invoiceview.service.DocumentMediaService;
import com.invoiceview.service.ProcessingStageTimer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentMediaServiceTest {

    private final DocumentMediaService service = new DocumentMediaService(12,
            new ProcessingStageTimer(new SimpleMeterRegistry()));

    @Test
    void detectsContentFromBytesInsteadOfBrowserHeader() throws Exception {
        var pdf = new MockMultipartFile("files", "invoice.png", "image/png", "%PDF-1.7".getBytes());
        var png = new MockMultipartFile("files", "invoice.pdf", "application/pdf",
                new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a});

        assertThat(service.detectContentType(pdf)).isEqualTo("application/pdf");
        assertThat(service.detectContentType(png)).isEqualTo("image/png");
    }

    @Test
    void rejectsUnknownFileSignatures() {
        var file = new MockMultipartFile("files", "invoice.pdf", "application/pdf", "not a pdf".getBytes());
        assertThatThrownBy(() -> service.detectContentType(file))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void usesLocalTextForDigitalPdfPages() throws Exception {
        String text = "Vendor Acme Supplies Invoice INV-42 Date 01/12/2026 "
                + "Description Consulting Quantity 2 Rate 50 Subtotal 100 Tax 18 Total 118";
        var file = new MockMultipartFile("files", "invoice.pdf", "application/pdf", pdfWithText(text));

        var input = service.toModelInput(file, "application/pdf");

        assertThat(input.extractedText()).contains("Acme Supplies", "INV-42", "Total 118");
        assertThat(input.media()).isEmpty();
    }

    @Test
    void rendersTextSparsePdfPagesForVision() throws Exception {
        var file = new MockMultipartFile("files", "scan.pdf", "application/pdf", pdfWithText("scan"));
        var input = service.toModelInput(file, "application/pdf");
        assertThat(input.extractedText()).isBlank();
        assertThat(input.media()).hasSize(1);
    }

    private byte[] pdfWithText(String text) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(40, 700);
                content.showText(text);
                content.endText();
            }
            document.save(output);
            return output.toByteArray();
        }
    }
}
