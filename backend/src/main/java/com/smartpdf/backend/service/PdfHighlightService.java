
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;

import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class PdfHighlightService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfHighlightService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String highlightArea(
            Long id,
            String guestId,
            int pageNumber,
            float x,
            float y,
            float width,
            float height,
            String outputFileName
    ) throws IOException {

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest session not found.");
        }

        if (outputFileName == null || outputFileName.isBlank()) {
            throw new IOException("Output file name cannot be empty.");
        }

        if (width <= 0 || height <= 0) {
            throw new IOException("Highlight width and height must be positive.");
        }

        PdfFile originalPdf = pdfRepository.findByIdAndGuestId(id, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found or access denied."));

        String safeName = outputFileName.trim()
                .replaceAll("[\\\\/:*?\"<>|]", "_");

        if (!safeName.toLowerCase().endsWith(".pdf")) {
            safeName += ".pdf";
        }

        String baseName = safeName.substring(0, safeName.length() - 4);

        String uniqueFileName =
                baseName + "-" + UUID.randomUUID() + ".pdf";

        String objectKey =
                "highlighted-pdfs/" + UUID.randomUUID() + "/" + uniqueFileName;

        Path inputPath = null;
        Path outputPath = null;
        boolean uploaded = false;

        try {

            // Download original PDF from Backblaze B2
            inputPath = storageService.downloadFile(
                    originalPdf.getFilePath()
            );

            if (inputPath == null || !Files.exists(inputPath)) {
                throw new IOException("Unable to download the source PDF.");
            }

            outputPath = Files.createTempFile(
                    "highlighted-pdf-", ".pdf"
            );

            try (PDDocument document = Loader.loadPDF(inputPath.toFile())) {

                if (pageNumber < 0 ||
                        pageNumber >= document.getNumberOfPages()) {
                    throw new IOException("Invalid page number.");
                }

                PDPage page = document.getPage(pageNumber);

                try (PDPageContentStream contentStream =
                             new PDPageContentStream(
                                     document,
                                     page,
                                     PDPageContentStream.AppendMode.APPEND,
                                     true,
                                     true)) {

                    // Yellow highlight
                    contentStream.setNonStrokingColor(Color.YELLOW);

                    contentStream.addRect(x, y, width, height);
                    contentStream.fill();
                }

                document.save(outputPath.toFile());
            }

            if (Files.size(outputPath) == 0) {
                throw new IOException("Generated PDF is empty.");
            }

            // Upload highlighted PDF to Backblaze B2
            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // Save generated PDF with the same guest identity
            PdfFile highlightedPdf = new PdfFile();
            highlightedPdf.setFileName(uniqueFileName);
            highlightedPdf.setFilePath(objectKey);
            highlightedPdf.setFileSize(Files.size(outputPath));
            highlightedPdf.setGuestId(guestId);

            pdfRepository.save(highlightedPdf);

            return uniqueFileName;

        } catch (Exception e) {

            if (uploaded) {
                try {
                    storageService.deleteFile(objectKey);
                } catch (Exception cleanupError) {
                    e.addSuppressed(cleanupError);
                }
            }

            if (e instanceof IOException) {
                throw (IOException) e;
            }

            throw new IOException(
                    "Error highlighting PDF: " + e.getMessage(), e
            );

        } finally {

            if (inputPath != null) {
                try {
                    Files.deleteIfExists(inputPath);
                } catch (IOException ignored) {
                }
            }

            if (outputPath != null) {
                try {
                    Files.deleteIfExists(outputPath);
                } catch (IOException ignored) {
                }
            }
        }
    }
}
