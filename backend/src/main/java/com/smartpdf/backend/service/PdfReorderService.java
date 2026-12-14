
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class PdfReorderService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfReorderService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String reorderPages(
            Long id,
            String guestId,
            String pageOrder,
            String outputFileName) throws IOException {

        if (id == null) {
            throw new IOException("PDF ID is required.");
        }

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest session not found.");
        }

        if (pageOrder == null || pageOrder.isBlank()) {
            throw new IOException("Page order cannot be empty.");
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

        // Prepare safe filename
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
                "reordered-pdfs/" +
                UUID.randomUUID() + "/" +
                uniqueFileName;

        boolean uploaded = false;

        try {

            // Download original PDF from B2
            inputPath = storageService.downloadFile(
                    originalPdf.getFilePath()
            );

            if (inputPath == null || !Files.exists(inputPath)) {
                throw new IOException(
                        "Unable to download original PDF from storage."
                );
            }

            // Create temporary output file
            outputPath = Files.createTempFile(
                    "reordered-pdf-", ".pdf"
            );

            // Load source and create reordered document
            try (
                    PDDocument sourceDocument =
                            Loader.loadPDF(inputPath.toFile());

                    PDDocument newDocument =
                            new PDDocument()
            ) {

                int totalPages = sourceDocument.getNumberOfPages();

                String[] pageArray = pageOrder.split(",");

                if (pageArray.length == 0) {
                    throw new IOException("No pages were provided.");
                }

                for (String page : pageArray) {

                    int pageNumber;

                    try {
                        pageNumber = Integer.parseInt(page.trim());
                    } catch (NumberFormatException e) {
                        throw new IOException(
                                "Invalid page number: " + page
                        );
                    }

                    if (pageNumber < 1 || pageNumber > totalPages) {
                        throw new IOException(
                                "Invalid page number: " + pageNumber +
                                ". PDF contains " + totalPages + " pages."
                        );
                    }

                    newDocument.importPage(
                            sourceDocument.getPage(pageNumber - 1)
                    );
                }

                newDocument.save(outputPath.toFile());
            }

            if (!Files.exists(outputPath) || Files.size(outputPath) == 0) {
                throw new IOException(
                        "Reordered PDF was not created."
                );
            }

            // Upload reordered PDF to B2
            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // Save new PDF record
            PdfFile reorderedPdf = new PdfFile();

            reorderedPdf.setFileName(uniqueFileName);
            reorderedPdf.setFilePath(objectKey);
            reorderedPdf.setFileSize(Files.size(outputPath));
            reorderedPdf.setGuestId(guestId);

            pdfRepository.save(reorderedPdf);

            return uniqueFileName;

        } catch (Exception e) {

            // Clean uploaded object if database save fails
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
                    "Error reordering PDF: " + e.getMessage(), e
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
