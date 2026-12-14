package com.invoiceview.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Service
public class DocumentMediaService {

    private static final int MIN_TEXT_CHARACTERS_PER_PAGE = 80;

    private final int maxPdfPages;
    private final ProcessingStageTimer stageTimer;

    public DocumentMediaService(@Value("${invoiceview.upload.max-pdf-pages}") int maxPdfPages,
                                ProcessingStageTimer stageTimer) {
        this.maxPdfPages = maxPdfPages;
        this.stageTimer = stageTimer;
    }

    public String detectContentType(MultipartFile file) throws IOException {
        byte[] signature;
        try (InputStream input = file.getInputStream()) {
            signature = input.readNBytes(12);
        }
        if (startsWith(signature, new int[]{0x25, 0x50, 0x44, 0x46, 0x2D})) return "application/pdf";
        if (startsWith(signature, new int[]{0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A})) return "image/png";
        if (startsWith(signature, new int[]{0xFF, 0xD8, 0xFF})) return "image/jpeg";
        if (signature.length >= 12 && ascii(signature, 0, "RIFF") && ascii(signature, 8, "WEBP")) {
            return "image/webp";
        }
        throw new IllegalArgumentException("Unsupported or invalid file type");
    }

    public DocumentInput toModelInput(MultipartFile file, String contentType) throws IOException {
        if ("application/pdf".equals(contentType)) {
            return stageTimer.record("document_preparation", () -> preparePdf(file.getBytes()));
        }
        Media media = Media.builder()
                .mimeType(MediaType.parseMediaType(contentType))
                .data(new ByteArrayResource(file.getBytes()))
                .build();
        return new DocumentInput("", List.of(media));
    }

    private DocumentInput preparePdf(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            int pageCount = document.getNumberOfPages();
            if (pageCount == 0) throw new IllegalArgumentException("PDF has no pages");
            if (pageCount > maxPdfPages) {
                throw new IllegalArgumentException("PDF exceeds the " + maxPdfPages + " page limit");
            }

            PDFRenderer renderer = new PDFRenderer(document);
            StringBuilder extractedText = new StringBuilder();
            List<Media> scannedPages = new ArrayList<>();
            for (int page = 0; page < pageCount; page++) {
                String pageText = extractPageText(document, page);
                if (visibleCharacters(pageText) >= MIN_TEXT_CHARACTERS_PER_PAGE) {
                    extractedText.append("\n--- Page ").append(page + 1).append(" ---\n")
                            .append(pageText.strip()).append('\n');
                } else {
                    scannedPages.add(renderPage(renderer, page));
                }
            }
            return new DocumentInput(extractedText.toString(), List.copyOf(scannedPages));
        } catch (InvalidPasswordException exception) {
            throw new IllegalArgumentException("Password-protected PDFs are not supported", exception);
        }
    }

    private String extractPageText(PDDocument document, int zeroBasedPage) throws IOException {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        stripper.setStartPage(zeroBasedPage + 1);
        stripper.setEndPage(zeroBasedPage + 1);
        return stripper.getText(document);
    }

    private Media renderPage(PDFRenderer renderer, int page) throws IOException {
        BufferedImage image = renderer.renderImageWithDPI(page, 150, ImageType.GRAY);
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", output);
            return Media.builder()
                    .mimeType(MediaType.IMAGE_PNG)
                    .data(new ByteArrayResource(output.toByteArray()))
                    .build();
        }
    }

    private int visibleCharacters(String value) {
        return value == null ? 0 : value.replaceAll("\\s", "").length();
    }

    private boolean startsWith(byte[] value, int[] signature) {
        if (value.length < signature.length) return false;
        for (int index = 0; index < signature.length; index++) {
            if (Byte.toUnsignedInt(value[index]) != signature[index]) return false;
        }
        return true;
    }

    private boolean ascii(byte[] value, int offset, String expected) {
        if (value.length < offset + expected.length()) return false;
        for (int index = 0; index < expected.length(); index++) {
            if (value[offset + index] != (byte) expected.charAt(index)) return false;
        }
        return true;
    }

    public record DocumentInput(String extractedText, List<Media> media) {}
}
