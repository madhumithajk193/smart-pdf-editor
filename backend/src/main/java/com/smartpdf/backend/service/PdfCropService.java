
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
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class PdfCropService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfCropService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {
        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String cropPdf(
            Long pdfId,
            String guestId,
            Integer pageNumber,
            Float x,
            Float y,
            Float width,
            Float height,
            String outputFileName
    ) throws Exception {

        if (guestId == null || guestId.isBlank()) {
            throw new IllegalArgumentException(
                    "Guest identity is missing"
            );
        }

        if (pdfId == null) {
            throw new IllegalArgumentException("PDF ID is required");
        }

        if (pageNumber == null || pageNumber < 1) {
            throw new IllegalArgumentException(
                    "Page number must be at least 1"
            );
        }

        if (x == null) x = 0f;
        if (y == null) y = 0f;

        if (width == null || width <= 0 ||
                height == null || height <= 0) {
            throw new IllegalArgumentException(
                    "Crop width and height must be greater than zero"
            );
        }

        // Find the PDF belonging to this guest.
        PdfFile originalPdf = pdfRepository
                .findByIdAndGuestId(pdfId, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found for this guest")
                );

        if (originalPdf.getFilePath() == null ||
                originalPdf.getFilePath().isBlank()) {
            throw new IOException("PDF storage path is empty");
        }

        String safeFileName = outputFileName;

        if (safeFileName == null || safeFileName.isBlank()) {
            safeFileName = "cropped-" + originalPdf.getFileName();
        }

        // Prevent directory traversal.
        safeFileName = Paths.get(safeFileName)
                .getFileName()
                .toString();

        if (!safeFileName.toLowerCase().endsWith(".pdf")) {
            safeFileName += ".pdf";
        }

        Path inputPath = null;
        Path outputPath = null;
        String objectKey = null;
        boolean uploaded = false;

        try {
            // Download original PDF from Backblaze B2.
            inputPath = storageService.downloadFile(
                    originalPdf.getFilePath()
            );

            if (inputPath == null || !Files.exists(inputPath)) {
                throw new IOException(
                        "Unable to download the original PDF"
                );
            }

            Path uploadDirectory = Paths.get("uploads")
                    .toAbsolutePath()
                    .normalize();

            Files.createDirectories(uploadDirectory);

            outputPath = Files.createTempFile(
                    uploadDirectory,
                    "cropped-",
                    ".pdf"
            );

            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                int totalPages = document.getNumberOfPages();

                if (pageNumber > totalPages) {
                    throw new IllegalArgumentException(
                            "Invalid page number. PDF has "
                                    + totalPages + " pages."
                    );
                }

                PDPage page = document.getPage(pageNumber - 1);

                PDRectangle mediaBox = page.getMediaBox();

                float pageWidth = mediaBox.getWidth();
                float pageHeight = mediaBox.getHeight();

                // Validate crop coordinates.
                if (x < 0 || y < 0 ||
                        x + width > pageWidth ||
                        y + height > pageHeight) {
                    throw new IllegalArgumentException(
                            "Crop area is outside the PDF page. "
                                    + "Page size: "
                                    + pageWidth + " x " + pageHeight
                    );
                }

                // Account for the page's MediaBox origin.
                float cropLeft = mediaBox.getLowerLeftX() + x;
                float cropBottom = mediaBox.getLowerLeftY() + y;

                PDRectangle cropRectangle = new PDRectangle(
                        cropLeft,
                        cropBottom,
                        width,
                        height
                );

                page.setMediaBox(cropRectangle);
                page.setCropBox(cropRectangle);
                page.setBleedBox(cropRectangle);
                page.setTrimBox(cropRectangle);
                page.setArtBox(cropRectangle);

                document.save(outputPath.toFile());
            }

            if (!Files.exists(outputPath) ||
                    Files.size(outputPath) == 0) {
                throw new IOException(
                        "Cropped PDF was not created correctly"
                );
            }

            // Upload the cropped PDF to Backblaze B2.
            objectKey = "cropped/" + UUID.randomUUID()
                    + "_" + safeFileName;

            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // Save the new PDF record.
            PdfFile croppedPdf = new PdfFile();

            croppedPdf.setFileName(safeFileName);
            croppedPdf.setFilePath(objectKey);
            croppedPdf.setFileSize(Files.size(outputPath));
            croppedPdf.setGuestId(guestId);

            pdfRepository.save(croppedPdf);

            return safeFileName;

        } catch (Exception e) {

            // Remove uploaded object if database saving fails.
            if (uploaded && objectKey != null) {
                try {
                    storageService.deleteFile(objectKey);
                } catch (Exception cleanupError) {
                    cleanupError.printStackTrace();
                }
            }

            throw e;

        } finally {

            // Remove temporary local files.
            if (inputPath != null) {
                try {
                    Files.deleteIfExists(inputPath);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            if (outputPath != null) {
                try {
                    Files.deleteIfExists(outputPath);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }
}
