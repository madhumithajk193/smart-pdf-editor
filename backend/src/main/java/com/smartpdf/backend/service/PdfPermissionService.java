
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
public class PdfPermissionService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfPermissionService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String protectWithPermissions(
            Long id,
            String guestId,
            String ownerPassword,
            String userPassword,
            boolean allowPrinting,
            boolean allowCopying,
            boolean allowModification,
            String outputFileName) throws IOException {

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest session not found.");
        }

        if (ownerPassword == null || ownerPassword.isBlank()) {
            throw new IOException("Owner password cannot be empty.");
        }

        if (userPassword == null) {
            userPassword = "";
        }

        if (outputFileName == null || outputFileName.isBlank()) {
            throw new IOException("Output file name cannot be empty.");
        }

        // 1. Find the original PDF belonging to this guest.
        PdfFile originalPdf = pdfRepository
                .findByIdAndGuestId(id, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found or access denied.")
                );

        // 2. Prepare a safe, unique output filename.
        String safeFileName = outputFileName.trim()
                .replaceAll("[\\\\/:*?\"<>|]", "_");

        if (!safeFileName.toLowerCase().endsWith(".pdf")) {
            safeFileName += ".pdf";
        }

        String baseName = safeFileName.substring(
                0,
                safeFileName.length() - 4
        );

        String uniqueFileName =
                baseName + "-" + UUID.randomUUID() + ".pdf";

        // 3. Temporary files for processing.
        Path inputPath = null;
        Path outputPath = null;

        String objectKey =
                "permissions-protected/" +
                UUID.randomUUID() + "/" +
                uniqueFileName;

        boolean uploaded = false;

        try {

            // 4. Download the original PDF from Backblaze B2.
            inputPath = storageService.downloadFile(
                    originalPdf.getFilePath()
            );

            if (inputPath == null || !Files.exists(inputPath)) {
                throw new IOException(
                        "Unable to download the original PDF."
                );
            }

            // 5. Create a temporary output PDF.
            outputPath = Files.createTempFile(
                    "protected-permissions-",
                    ".pdf"
            );

            // 6. Load and protect the PDF.
            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                AccessPermission permission =
                        new AccessPermission();

                permission.setCanPrint(allowPrinting);
                permission.setCanExtractContent(allowCopying);
                permission.setCanModify(allowModification);

                StandardProtectionPolicy policy =
                        new StandardProtectionPolicy(
                                ownerPassword,
                                userPassword,
                                permission
                        );

                // Use 256-bit AES encryption.
                policy.setEncryptionKeyLength(256);
                policy.setPreferAES(true);

                document.protect(policy);

                document.save(outputPath.toFile());
            }

            // 7. Check the generated PDF.
            if (!Files.exists(outputPath) ||
                    Files.size(outputPath) == 0) {

                throw new IOException(
                        "Failed to generate the protected PDF."
                );
            }

            // 8. Upload the protected PDF to Backblaze B2.
            storageService.uploadPath(
                    outputPath,
                    objectKey
            );

            uploaded = true;

            // 9. Save the new PDF record for this guest.
            PdfFile protectedPdf = new PdfFile();

            protectedPdf.setFileName(uniqueFileName);
            protectedPdf.setFilePath(objectKey);
            protectedPdf.setFileSize(Files.size(outputPath));
            protectedPdf.setGuestId(guestId);

            pdfRepository.save(protectedPdf);

            // 10. Return the generated filename.
            return uniqueFileName;

        } catch (Exception e) {

            // Remove the uploaded B2 object if saving the DB record fails.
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
                    "Error protecting PDF: " + e.getMessage(),
                    e
            );

        } finally {

            // 11. Clean up temporary files.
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
