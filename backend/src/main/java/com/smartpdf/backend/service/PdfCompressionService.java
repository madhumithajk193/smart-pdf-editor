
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
public class PdfCompressionService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfCompressionService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String compressPdf(
            Long id,
            String guestId,
            String outputFileName) throws IOException {

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest identity is missing.");
        }

        // Find only the PDF belonging to this guest.
        PdfFile originalPdf = pdfRepository
                .findByIdAndGuestId(id, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found or access denied.")
                );

        // Validate output filename.
        String safeFileName = outputFileName == null
                ? ""
                : outputFileName.trim()
                        .replaceAll("[\\\\/]", "_");

        if (safeFileName.isBlank()) {
            throw new IOException("Output filename is required.");
        }

        if (!safeFileName.toLowerCase().endsWith(".pdf")) {
            safeFileName += ".pdf";
        }

        if (safeFileName.equals(".pdf")) {
            throw new IOException("Invalid output filename.");
        }

        Path inputPath = null;
        Path outputPath = null;

        String objectKey =
                "compressed/" + UUID.randomUUID() + "_" + safeFileName;

        boolean uploaded = false;

        try {

            // Download original PDF from Backblaze B2.
            inputPath = storageService.downloadFile(
                    originalPdf.getFilePath()
            );

            if (inputPath == null || !Files.exists(inputPath)) {
                throw new IOException(
                        "Unable to download original PDF from storage."
                );
            }

            // Create temporary output file.
            outputPath = Files.createTempFile(
                    "compressed-",
                    ".pdf"
            );

            // Compress/save PDF using PDFBox.
            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                document.save(outputPath.toFile());
            }

            long outputSize = Files.size(outputPath);

            if (outputSize <= 0) {
                throw new IOException("Compressed PDF is empty.");
            }

            // Upload generated PDF to Backblaze B2.
            storageService.uploadPath(
                    outputPath,
                    objectKey
            );

            uploaded = true;

            // Save new PDF record.
            PdfFile compressedPdf = new PdfFile();

            compressedPdf.setFileName(safeFileName);
            compressedPdf.setFilePath(objectKey);
            compressedPdf.setFileSize(outputSize);
            compressedPdf.setGuestId(guestId);

            pdfRepository.save(compressedPdf);

            return safeFileName;

        } catch (Exception e) {

            // Remove uploaded object if database saving fails.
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
                    "Unable to compress PDF: " + e.getMessage(),
                    e
            );

        } finally {

            // Clean up temporary local files.
            if (outputPath != null) {
                try {
                    Files.deleteIfExists(outputPath);
                } catch (IOException ignored) {
                    // Temporary file cleanup failure.
                }
            }

            if (inputPath != null) {
                try {
                    Files.deleteIfExists(inputPath);
                } catch (IOException ignored) {
                    // Temporary file cleanup failure.
                }
            }
        }
    }
}
