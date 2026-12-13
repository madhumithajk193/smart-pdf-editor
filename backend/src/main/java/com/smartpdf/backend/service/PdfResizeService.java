
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class PdfResizeService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfResizeService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {
        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String resizePdf(
            Long pdfId,
            String guestId,
            String pageSize,
            String orientation,
            String applyTo,
            Integer pageNumber,
            String outputFileName) throws IOException {

        if (pdfId == null) {
            throw new IllegalArgumentException("PDF ID is required.");
        }

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest identity is missing.");
        }

        if (pageSize == null || pageSize.isBlank()) {
            throw new IllegalArgumentException("Page size is required.");
        }

        if (orientation == null || orientation.isBlank()) {
            orientation = "PORTRAIT";
        }

        if (applyTo == null || applyTo.isBlank()) {
            applyTo = "ALL";
        }

        if (!orientation.equalsIgnoreCase("PORTRAIT")
                && !orientation.equalsIgnoreCase("LANDSCAPE")) {
            throw new IllegalArgumentException(
                    "Orientation must be PORTRAIT or LANDSCAPE.");
        }

        // Find the source PDF belonging to this guest.
        PdfFile originalPdf = pdfRepository
                .findByIdAndGuestId(pdfId, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found or access denied."));

        String safeName = outputFileName == null
                ? ""
                : outputFileName.trim()
                    .replace("/", "_")
                    .replace("\\", "_")
                    .replaceAll("[^a-zA-Z0-9._-]", "_");

        if (safeName.isBlank()) {
            safeName = "resized-" + originalPdf.getFileName();
        }

        if (!safeName.toLowerCase().endsWith(".pdf")) {
            safeName += ".pdf";
        }

        if (safeName.equalsIgnoreCase(".pdf")) {
            throw new IllegalArgumentException(
                    "Invalid output filename.");
        }

        // Unique filename prevents collisions in the download lookup.
        int dotIndex = safeName.lastIndexOf(".");
        String uniqueFileName =
                safeName.substring(0, dotIndex) + "_"
                + UUID.randomUUID().toString().substring(0, 8)
                + ".pdf";

        String objectKey = "resized-pdfs/"
                + UUID.randomUUID() + "/" + uniqueFileName;

        Path inputPath = null;
        Path outputPath = null;
        boolean uploaded = false;

        try {
            // Download original PDF from B2.
            inputPath = storageService.downloadFile(
                    originalPdf.getFilePath());

            if (inputPath == null || !Files.exists(inputPath)) {
                throw new IOException(
                        "Unable to download original PDF from storage.");
            }

            outputPath = Files.createTempFile(
                    "resized-pdf-", ".pdf");

            PDRectangle targetSize = getPageSize(pageSize);

            if ("LANDSCAPE".equalsIgnoreCase(orientation)) {
                targetSize = new PDRectangle(
                        targetSize.getHeight(),
                        targetSize.getWidth());
            }

            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                int totalPages = document.getNumberOfPages();

                if (totalPages == 0) {
                    throw new IOException("The source PDF has no pages.");
                }

                if ("ALL".equalsIgnoreCase(applyTo)) {

                    for (PDPage page : document.getPages()) {
                        resizePage(page, targetSize);
                    }

                } else if ("CURRENT".equalsIgnoreCase(applyTo)) {

                    if (pageNumber == null
                            || pageNumber < 1
                            || pageNumber > totalPages) {
                        throw new IllegalArgumentException(
                                "Page number must be between 1 and "
                                        + totalPages + ".");
                    }

                    PDPage page = document.getPage(pageNumber - 1);
                    resizePage(page, targetSize);

                } else {
                    throw new IllegalArgumentException(
                            "Apply To must be ALL or CURRENT.");
                }

                document.save(outputPath.toFile());
            }

            long fileSize = Files.size(outputPath);

            if (fileSize <= 0) {
                throw new IOException("Resized PDF is empty.");
            }

            // Upload resized PDF to B2.
            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // Save the generated PDF with guest ownership.
            PdfFile resizedPdf = new PdfFile();
            resizedPdf.setFileName(uniqueFileName);
            resizedPdf.setFilePath(objectKey);
            resizedPdf.setFileSize(fileSize);
            resizedPdf.setGuestId(guestId);

            pdfRepository.save(resizedPdf);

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
                    "Unable to resize PDF: " + e.getMessage(), e);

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

    private void resizePage(
            PDPage page,
            PDRectangle targetSize) {

        // Use a separate rectangle instance for each page.
        PDRectangle pageSize = new PDRectangle(
                targetSize.getWidth(),
                targetSize.getHeight());

        page.setMediaBox(pageSize);
        page.setCropBox(pageSize);
        page.setBleedBox(pageSize);
        page.setTrimBox(pageSize);
        page.setArtBox(pageSize);
    }

    private PDRectangle getPageSize(String pageSize) {

        if ("A4".equalsIgnoreCase(pageSize)) {
            return PDRectangle.A4;
        }

        if ("A3".equalsIgnoreCase(pageSize)) {
            return PDRectangle.A3;
        }

        if ("A5".equalsIgnoreCase(pageSize)) {
            return PDRectangle.A5;
        }

        if ("LETTER".equalsIgnoreCase(pageSize)) {
            return PDRectangle.LETTER;
        }

        if ("LEGAL".equalsIgnoreCase(pageSize)) {
            return PDRectangle.LEGAL;
        }

        throw new IllegalArgumentException(
                "Unsupported page size: " + pageSize
                        + ". Supported sizes: A3, A4, A5, LETTER, LEGAL.");
    }
}
