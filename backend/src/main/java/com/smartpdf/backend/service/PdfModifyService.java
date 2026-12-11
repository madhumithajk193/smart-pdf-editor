
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class PdfModifyService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    private final Path uploadDir =
            Paths.get("uploads").toAbsolutePath().normalize();

    public PdfModifyService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String addTextToPdf(
            Long id,
            String guestId,
            String text,
            int pageNumber,
            float x,
            float y,
            float fontSize,
            String outputFileName) throws IOException {

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest identity is missing.");
        }

        if (text == null || text.isBlank()) {
            throw new IOException("Text cannot be empty.");
        }

        if (pageNumber < 1) {
            throw new IOException("Invalid page number.");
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

        Path inputPath = null;
        Path temporaryInput = null;

        String objectKey = "edited/" + UUID.randomUUID()
                + "_" + safeFileName;

        boolean uploaded = false;

        try {

            // Download original PDF from B2 if it is not local.
            Path possibleLocalPath = Paths.get(
                    originalPdf.getFilePath()
            );

            if (Files.isRegularFile(possibleLocalPath)) {
                inputPath = possibleLocalPath;
            } else {
                temporaryInput = storageService.downloadFile(
                        originalPdf.getFilePath()
                );
                inputPath = temporaryInput;
            }

            // Load and edit the existing PDF.
            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                if (pageNumber > document.getNumberOfPages()) {
                    throw new IOException(
                            "Invalid page number. This PDF contains "
                                    + document.getNumberOfPages()
                                    + " pages."
                    );
                }

                if (fontSize < 1) {
                    fontSize = 12;
                }

                if (fontSize > 100) {
                    fontSize = 100;
                }

                PDPage page = document.getPage(pageNumber - 1);

                try (PDPageContentStream contentStream =
                             new PDPageContentStream(
                                     document,
                                     page,
                                     PDPageContentStream.AppendMode.APPEND,
                                     true,
                                     true
                             )) {

                    contentStream.beginText();

                    contentStream.setFont(
                            new PDType1Font(
                                    Standard14Fonts.FontName.HELVETICA
                            ),
                            fontSize
                    );

                    contentStream.newLineAtOffset(x, y);

                    String[] lines = text.split("\\r?\\n");

                    for (int i = 0; i < lines.length; i++) {

                        contentStream.showText(lines[i]);

                        if (i < lines.length - 1) {
                            contentStream.newLineAtOffset(
                                    0,
                                    -fontSize * 1.2f
                            );
                        }
                    }

                    contentStream.endText();
                }

                document.save(outputPath.toFile());
            }

            // Upload the edited PDF to Backblaze B2.
            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // Save a new database record for the edited PDF.
            PdfFile editedPdf = new PdfFile();

            editedPdf.setFileName(safeFileName);
            editedPdf.setFilePath(objectKey);
            editedPdf.setFileSize(Files.size(outputPath));
            editedPdf.setGuestId(guestId);

            pdfRepository.save(editedPdf);

            // Return the filename used by the download endpoint.
            return safeFileName;

        } catch (Exception e) {

            // Remove uploaded object if database saving or later
            // processing fails.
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
                    "Unable to edit and save PDF: " + e.getMessage(),
                    e
            );

        } finally {

            // Remove temporary downloaded source.
            if (temporaryInput != null) {
                Files.deleteIfExists(temporaryInput);
            }

            // Remove local edited copy after uploading to B2.
            Files.deleteIfExists(outputPath);
        }
    }
}
