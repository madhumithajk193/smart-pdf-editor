
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class PdfPasswordService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfPasswordService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String protectPdf(
            Long id,
            String guestId,
            String password,
            String outputFileName) throws IOException {

        if (id == null || guestId == null || guestId.isBlank()) {
            throw new IOException("Invalid PDF or guest information.");
        }

        if (password == null || password.isBlank()) {
            throw new IOException("Password cannot be empty.");
        }

        // 1. Find PDF belonging to this guest.

        PdfFile pdfFile = pdfRepository
                .findByIdAndGuestId(id, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found or access denied.")
                );

        // 2. Validate output filename.

        if (outputFileName == null || outputFileName.isBlank()) {
            outputFileName = "protected.pdf";
        }

        outputFileName = Path.of(outputFileName)
                .getFileName()
                .toString()
                .replaceAll("[^a-zA-Z0-9._-]", "_");

        if (!outputFileName.toLowerCase().endsWith(".pdf")) {
            outputFileName += ".pdf";
        }

        String uniqueFileName =
                UUID.randomUUID() + "_" + outputFileName;

        String objectKey =
                "protected-pdfs/" + UUID.randomUUID() + "/" + uniqueFileName;

        Path inputPath = null;
        Path outputPath = null;

        boolean uploaded = false;

        try {

            // 3. Download original PDF from Backblaze B2.

            inputPath = storageService.downloadFile(
                    pdfFile.getFilePath()
            );

            if (!Files.exists(inputPath)) {
                throw new IOException("Source PDF could not be downloaded.");
            }

            // 4. Create temporary output file.

            outputPath = Files.createTempFile(
                    "protected-pdf-",
                    ".pdf"
            );

            // 5. Load PDF and apply password protection.

            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                AccessPermission accessPermission =
                        new AccessPermission();

                StandardProtectionPolicy policy =
                        new StandardProtectionPolicy(
                                password,
                                password,
                                accessPermission
                        );

                policy.setEncryptionKeyLength(256);

                document.protect(policy);

                document.save(outputPath.toFile());
            }

            if (!Files.exists(outputPath) ||
                    Files.size(outputPath) == 0) {

                throw new IOException(
                        "Protected PDF was not created."
                );
            }

            // 6. Upload protected PDF to Backblaze B2.

            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // 7. Save protected PDF database record.

            PdfFile protectedFile = new PdfFile();

            protectedFile.setFileName(uniqueFileName);
            protectedFile.setFilePath(objectKey);
            protectedFile.setFileSize(Files.size(outputPath));
            protectedFile.setGuestId(guestId);

            try {

                pdfRepository.save(protectedFile);

            } catch (Exception databaseException) {

                storageService.deleteFile(objectKey);
                uploaded = false;

                throw new IOException(
                        "Protected PDF uploaded, but database saving failed.",
                        databaseException
                );
            }

            return uniqueFileName;

        } catch (Exception e) {

            if (uploaded) {
                try {
                    storageService.deleteFile(objectKey);
                } catch (Exception cleanupException) {
                    e.addSuppressed(cleanupException);
                }
            }

            if (e instanceof IOException) {
                throw (IOException) e;
            }

            throw new IOException(
                    "PDF protection failed: " + e.getMessage(),
                    e
            );

        } finally {

            // 8. Clean temporary files.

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
