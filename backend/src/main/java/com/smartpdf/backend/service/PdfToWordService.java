
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class PdfToWordService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfToWordService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String convertPdfToWord(
            Long id,
            String guestId,
            String outputFileName) throws IOException {

        if (id == null || guestId == null || guestId.isBlank()) {
            throw new IOException("Invalid PDF or guest information.");
        }

        // 1. Find PDF belonging to this guest.

        PdfFile pdfFile = pdfRepository
                .findByIdAndGuestId(id, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found or access denied.")
                );

        // 2. Validate output filename.

        if (outputFileName == null || outputFileName.isBlank()) {
            outputFileName = "converted.docx";
        }

        outputFileName = Path.of(outputFileName)
                .getFileName()
                .toString()
                .replaceAll("[^a-zA-Z0-9._-]", "_");

        if (!outputFileName.toLowerCase().endsWith(".docx")) {
            outputFileName += ".docx";
        }

        String uniqueFileName =
                UUID.randomUUID() + "_" + outputFileName;

        Path inputPath = null;
        Path outputPath = null;

        String objectKey =
                "pdf-to-word/" + UUID.randomUUID() + "/" + uniqueFileName;

        boolean uploaded = false;

        try {

            // 3. Download original PDF from Backblaze B2.

            inputPath = storageService.downloadFile(
                    pdfFile.getFilePath()
            );

            if (!Files.exists(inputPath)) {
                throw new IOException("Source PDF could not be downloaded.");
            }

            // 4. Create temporary Word file.

            outputPath = Files.createTempFile(
                    "pdf-to-word-",
                    ".docx"
            );

            // 5. Extract PDF text and create Word document.

            try (
                    PDDocument pdfDocument =
                            Loader.loadPDF(inputPath.toFile());

                    XWPFDocument wordDocument =
                            new XWPFDocument()
            ) {

                PDFTextStripper stripper = new PDFTextStripper();

                String extractedText =
                        stripper.getText(pdfDocument);

                XWPFParagraph paragraph =
                        wordDocument.createParagraph();

                paragraph.createRun().setText(extractedText);

                wordDocument.write(
                        Files.newOutputStream(outputPath)
                );
            }

            if (!Files.exists(outputPath) ||
                    Files.size(outputPath) == 0) {

                throw new IOException(
                        "Word document was not created."
                );
            }

            // 6. Upload Word document to Backblaze B2.

            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // 7. Save guest-scoped database record.

            PdfFile wordFile = new PdfFile();

            wordFile.setFileName(uniqueFileName);
            wordFile.setFilePath(objectKey);
            wordFile.setFileSize(Files.size(outputPath));
            wordFile.setGuestId(guestId);

            try {
                pdfRepository.save(wordFile);
            } catch (Exception databaseException) {

                storageService.deleteFile(objectKey);
                uploaded = false;

                throw new IOException(
                        "Word file uploaded, but database saving failed.",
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
                    "PDF to Word conversion failed: " + e.getMessage(),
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
