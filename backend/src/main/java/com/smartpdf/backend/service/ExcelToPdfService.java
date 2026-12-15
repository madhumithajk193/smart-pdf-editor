
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class ExcelToPdfService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public ExcelToPdfService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String convertExcelToPdf(
            MultipartFile file,
            String guestId,
            String outputFileName) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IOException("Excel file is empty.");
        }

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest identity not found.");
        }

        String originalName = file.getOriginalFilename();

        if (originalName == null ||
                !originalName.toLowerCase().endsWith(".xlsx")) {
            throw new IOException("Only Excel .xlsx files are supported.");
        }

        // 1. Validate output filename.

        if (outputFileName == null || outputFileName.isBlank()) {
            outputFileName = originalName.replaceFirst(
                    "(?i)\\.xlsx$", ".pdf"
            );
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
                "excel-to-pdf/" + UUID.randomUUID() + "/" + uniqueFileName;

        Path inputPath = null;
        Path outputPath = null;

        boolean uploaded = false;

        try {

            // 2. Create temporary Excel file.

            inputPath = Files.createTempFile(
                    "excel-input-",
                    ".xlsx"
            );

            file.transferTo(inputPath);

            // 3. Create temporary PDF file.

            outputPath = Files.createTempFile(
                    "excel-output-",
                    ".pdf"
            );

            // 4. Read Excel and generate PDF.

            try (
                    InputStream inputStream =
                            Files.newInputStream(inputPath);

                    Workbook workbook =
                            new XSSFWorkbook(inputStream);

                    PDDocument document =
                            new PDDocument()
            ) {

                if (workbook.getNumberOfSheets() == 0) {
                    throw new IOException("Excel workbook contains no sheets.");
                }

                DataFormatter formatter = new DataFormatter();

                // Preserve the existing first-sheet conversion behavior.
                Sheet sheet = workbook.getSheetAt(0);

                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);

                try (PDPageContentStream content =
                             new PDPageContentStream(document, page)) {

                    content.beginText();

                    content.setFont(
                            new PDType1Font(
                                    Standard14Fonts.FontName.HELVETICA
                            ),
                            10
                    );

                    content.setLeading(15);
                    content.newLineAtOffset(40, 750);

                    for (Row row : sheet) {

                        StringBuilder rowText = new StringBuilder();

                        for (Cell cell : row) {

                            String value =
                                    formatter.formatCellValue(cell);

                            if (rowText.length() > 0) {
                                rowText.append("    ");
                            }

                            rowText.append(value);
                        }

                        content.showText(rowText.toString());
                        content.newLine();
                    }

                    content.endText();
                }

                document.save(outputPath.toFile());
            }

            // 5. Verify generated PDF.

            if (!Files.exists(outputPath) ||
                    Files.size(outputPath) == 0) {
                throw new IOException("PDF file was not created.");
            }

            // 6. Upload PDF to Backblaze B2.

            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // 7. Save guest-scoped PDF database record.

            PdfFile pdfFile = new PdfFile();

            pdfFile.setFileName(uniqueFileName);
            pdfFile.setFilePath(objectKey);
            pdfFile.setFileSize(Files.size(outputPath));
            pdfFile.setGuestId(guestId);

            try {
                pdfRepository.save(pdfFile);

            } catch (Exception databaseException) {

                storageService.deleteFile(objectKey);
                uploaded = false;

                throw new IOException(
                        "PDF uploaded, but database saving failed.",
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
                    "Excel to PDF conversion failed: " + e.getMessage(),
                    e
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
