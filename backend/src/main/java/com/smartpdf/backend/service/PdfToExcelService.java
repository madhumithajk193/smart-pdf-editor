
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;
import com.smartpdf.backend.service.BackblazeStorageService;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import org.springframework.stereotype.Service;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class PdfToExcelService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfToExcelService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService
    ) {
        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String convertPdfToExcel(
            Long id,
            String guestId,
            String outputFileName
    ) throws IOException {

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest identity is missing.");
        }

        // 1. Find the PDF belonging to this guest.
        PdfFile pdfFile = pdfRepository.findByIdAndGuestId(id, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found or access denied. ID: " + id)
                );

        String objectKey = pdfFile.getFilePath();

        if (objectKey == null || objectKey.isBlank()) {
            throw new IOException("PDF storage path is empty.");
        }

        // 2. Prepare the Excel filename.
        if (outputFileName == null || outputFileName.isBlank()) {
            outputFileName = "converted.xlsx";
        }

        outputFileName = Path.of(outputFileName)
                .getFileName()
                .toString();

        outputFileName = outputFileName.replaceAll("[^a-zA-Z0-9._-]", "_");

        if (!outputFileName.toLowerCase().endsWith(".xlsx")) {
            outputFileName += ".xlsx";
        }

        String uniqueFileName =
                UUID.randomUUID() + "_" + outputFileName;

        String excelObjectKey =
                "pdf-to-excel/" + UUID.randomUUID() + "/" + uniqueFileName;

        Path downloadedPdf = null;
        Path generatedExcel = null;
        boolean uploadedToStorage = false;

        try {
            // 3. Download the original PDF from Backblaze B2.
            downloadedPdf = storageService.downloadFile(objectKey);

            if (downloadedPdf == null || !Files.exists(downloadedPdf)) {
                throw new IOException("Could not download the original PDF.");
            }

            // 4. Extract text from the PDF.
            String text;

            try (PDDocument document =
                         Loader.loadPDF(downloadedPdf.toFile())) {

                PDFTextStripper stripper = new PDFTextStripper();
                text = stripper.getText(document);
            }

            // 5. Create the Excel workbook.
            generatedExcel = Files.createTempFile(
                    "pdf-to-excel-",
                    ".xlsx"
            );

            try (Workbook workbook = new XSSFWorkbook()) {

                Sheet sheet = workbook.createSheet("PDF Data");

                String[] lines = text.split("\\R");

                int rowNumber = 0;

                for (String line : lines) {

                    if (line == null || line.trim().isEmpty()) {
                        continue;
                    }

                    Row row = sheet.createRow(rowNumber++);

                    // Try tab-separated columns first.
                    String[] columns = line.trim().split("\\t");

                    // If there are no tabs, try multiple spaces.
                    if (columns.length == 1) {
                        columns = line.trim().split("\\s{2,}");
                    }

                    for (int columnNumber = 0;
                         columnNumber < columns.length;
                         columnNumber++) {

                        row.createCell(columnNumber)
                                .setCellValue(columns[columnNumber].trim());
                    }
                }

                // Automatically adjust column widths.
                int maxColumns = 0;

                for (Row row : sheet) {
                    if (row.getLastCellNum() > maxColumns) {
                        maxColumns = row.getLastCellNum();
                    }
                }

                for (int i = 0; i < maxColumns; i++) {
                    sheet.autoSizeColumn(i);
                }

                try (FileOutputStream outputStream =
                             new FileOutputStream(generatedExcel.toFile())) {

                    workbook.write(outputStream);
                }
            }

            // 6. Upload the generated Excel file to Backblaze B2.
            storageService.uploadPath(
                    generatedExcel,
                    excelObjectKey
            );

            uploadedToStorage = true;

            // 7. Save the generated file record for this guest.
            PdfFile convertedFile = new PdfFile();

            convertedFile.setFileName(uniqueFileName);
            convertedFile.setFilePath(excelObjectKey);
            convertedFile.setFileSize(Files.size(generatedExcel));
            convertedFile.setGuestId(guestId);

            pdfRepository.save(convertedFile);

            System.out.println("PDF TO EXCEL SUCCESS");
            System.out.println("Original PDF ID: " + id);
            System.out.println("Generated Excel: " + uniqueFileName);
            System.out.println("B2 object key: " + excelObjectKey);

            return uniqueFileName;

        } catch (Exception e) {

            // Remove the uploaded B2 object if saving the DB record failed.
            if (uploadedToStorage) {
                try {
                    storageService.deleteFile(excelObjectKey);
                } catch (Exception cleanupError) {
                    e.addSuppressed(cleanupError);
                }
            }

            if (e instanceof IOException) {
                throw (IOException) e;
            }

            throw new IOException(
                    "PDF to Excel conversion failed: " + e.getMessage(),
                    e
            );

        } finally {

            // Remove temporary local files.
            if (downloadedPdf != null) {
                try {
                    Files.deleteIfExists(downloadedPdf);
                } catch (IOException e) {
                    System.err.println(
                            "Could not delete temporary PDF: " + e.getMessage()
                    );
                }
            }

            if (generatedExcel != null) {
                try {
                    Files.deleteIfExists(generatedExcel);
                } catch (IOException e) {
                    System.err.println(
                            "Could not delete temporary Excel file: " + e.getMessage()
                    );
                }
            }
        }
    }
}
