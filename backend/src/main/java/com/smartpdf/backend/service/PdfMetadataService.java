
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class PdfMetadataService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    private final Path uploadDir =
            Paths.get("uploads").toAbsolutePath().normalize();

    public PdfMetadataService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String editMetadata(
            Long id,
            String guestId,
            String title,
            String author,
            String subject,
            String keywords,
            String outputFileName) throws IOException {

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest identity is missing.");
        }

        if (outputFileName == null || outputFileName.isBlank()) {
            throw new IOException("Output filename is required.");
        }

        // Find the original PDF belonging to this guest.
        PdfFile originalPdf = pdfRepository
                .findByIdAndGuestId(id, guestId)
                .orElseThrow(() -> new IOException(
                        "PDF not found or access denied."
                ));

        String safeFileName = Paths.get(outputFileName)
                .getFileName()
                .toString()
                .replaceAll("[^a-zA-Z0-9._-]", "_");

        if (!safeFileName.toLowerCase().endsWith(".pdf")) {
            safeFileName += ".pdf";
        }

        Files.createDirectories(uploadDir);

        Path outputPath = uploadDir.resolve(
                UUID.randomUUID() + "_" + safeFileName
        ).normalize();

        Path temporaryInput = null;
        String objectKey = "metadata/" + UUID.randomUUID()
                + "_" + safeFileName;

        boolean uploaded = false;

        try {

            // Download original PDF from Backblaze B2.
            Path inputPath = storageService.downloadFile(
                    originalPdf.getFilePath()
            );

            temporaryInput = inputPath;

            // Update metadata while preserving the existing PDF pages.
            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                PDDocumentInformation info =
                        document.getDocumentInformation();

                info.setTitle(title == null ? "" : title);
                info.setAuthor(author == null ? "" : author);
                info.setSubject(subject == null ? "" : subject);
                info.setKeywords(keywords == null ? "" : keywords);

                document.setDocumentInformation(info);

                document.save(outputPath.toFile());
            }

            // Upload the updated PDF to Backblaze B2.
            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // Save a new database record.
            PdfFile editedPdf = new PdfFile();

            editedPdf.setFileName(safeFileName);
            editedPdf.setFilePath(objectKey);
            editedPdf.setFileSize(Files.size(outputPath));
            editedPdf.setGuestId(guestId);

            pdfRepository.save(editedPdf);

            // Return the filename used by the download endpoint.
            return safeFileName;

        } catch (Exception e) {

            // Remove uploaded B2 object if database saving fails.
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
                    "Unable to update PDF metadata: " + e.getMessage(),
                    e
            );

        } finally {

            if (temporaryInput != null) {
                Files.deleteIfExists(temporaryInput);
            }

            Files.deleteIfExists(outputPath);
        }
    }
}
