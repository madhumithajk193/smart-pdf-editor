
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class PdfPageNumberService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfPageNumberService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String addPageNumbers(
            Long id,
            String guestId,
            int startingPageNumber,
            String outputFileName) throws IOException {

        if (id == null) {
            throw new IOException("PDF ID is required.");
        }

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest session not found.");
        }

        if (startingPageNumber < 1) {
            throw new IOException(
                    "Starting page number must be at least 1."
            );
        }

        if (outputFileName == null || outputFileName.isBlank()) {
            throw new IOException("Output file name cannot be empty.");
        }

        // Find PDF belonging to this guest
        PdfFile originalPdf = pdfRepository
                .findByIdAndGuestId(id, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found or access denied.")
                );

        // Prepare safe output filename
        String safeFileName = outputFileName.trim()
                .replaceAll("[\\\\/:*?\"<>|]", "_");

        if (!safeFileName.toLowerCase().endsWith(".pdf")) {
            safeFileName += ".pdf";
        }

        String baseName = safeFileName.substring(
                0, safeFileName.length() - 4
        );

        String uniqueFileName =
                baseName + "-" + UUID.randomUUID() + ".pdf";

        Path inputPath = null;
        Path outputPath = null;

        String objectKey =
                "numbered-pdfs/" +
                UUID.randomUUID() + "/" +
                uniqueFileName;

        boolean uploaded = false;

        try {

            // Download original PDF from Backblaze B2
            inputPath = storageService.downloadFile(
                    originalPdf.getFilePath()
            );

            if (inputPath == null || !Files.exists(inputPath)) {
                throw new IOException(
                        "Unable to download original PDF from storage."
                );
            }

            // Create temporary output PDF
            outputPath = Files.createTempFile(
                    "numbered-pdf-", ".pdf"
            );

            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                int pageNumber = startingPageNumber;

                PDType1Font font = new PDType1Font(
                        Standard14Fonts.FontName.HELVETICA
                );

                for (PDPage page : document.getPages()) {

                    PDRectangle pageSize = page.getMediaBox();

                    float pageWidth = pageSize.getWidth();

                    String text = String.valueOf(pageNumber);

                    float textWidth =
                            font.getStringWidth(text) / 1000 * 12;

                    float x = (pageWidth - textWidth) / 2;
                    float y = 20;

                    try (PDPageContentStream contentStream =
                                 new PDPageContentStream(
                                         document,
                                         page,
                                         PDPageContentStream.AppendMode.APPEND,
                                         true,
                                         true
                                 )) {

                        contentStream.setFont(font, 12);
                        contentStream.setNonStrokingColor(0, 0, 0);

                        contentStream.beginText();
                        contentStream.newLineAtOffset(x, y);
                        contentStream.showText(text);
                        contentStream.endText();
                    }

                    pageNumber++;
                }

                document.save(outputPath.toFile());
            }

            if (!Files.exists(outputPath) || Files.size(outputPath) == 0) {
                throw new IOException(
                        "Numbered PDF was not created."
                );
            }

            // Upload numbered PDF to B2
            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // Save new PDF record
            PdfFile numberedPdf = new PdfFile();

            numberedPdf.setFileName(uniqueFileName);
            numberedPdf.setFilePath(objectKey);
            numberedPdf.setFileSize(Files.size(outputPath));
            numberedPdf.setGuestId(guestId);

            pdfRepository.save(numberedPdf);

            return uniqueFileName;

        } catch (Exception e) {

            // Delete uploaded object if database save fails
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
                    "Error adding page numbers: " + e.getMessage(), e
            );

        } finally {

            // Clean temporary files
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
