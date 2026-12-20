
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class WordToPdfService {

    @Autowired
    private PdfRepository pdfRepository;

    @Autowired
    private BackblazeStorageService storageService;

    private final Path uploadDir =
            Paths.get(System.getProperty("user.dir"))
                    .resolve("uploads")
                    .toAbsolutePath()
                    .normalize();

    public String convertWordToPdf(
            Long id,
            String outputFileName
    ) throws IOException {

        // 1. Find database record
        PdfFile file = pdfRepository.findById(id)
                .orElseThrow(() ->
                        new IOException(
                                "File not found in database. ID: " + id
                        )
                );

        System.out.println("=================================");
        System.out.println("WORD TO PDF");
        System.out.println("ID            : " + id);
        System.out.println("Database name : " + file.getFileName());
        System.out.println("Database path : " + file.getFilePath());
        System.out.println("=================================");

        // 2. Download Word file from B2
        Path inputPath = null;

        if (file.getFilePath() != null &&
                !file.getFilePath().isBlank()) {

            inputPath = storageService.downloadFile(
                    file.getFilePath()
            );
        }

        // Fallback for older locally stored files
        if ((inputPath == null || !Files.exists(inputPath))
                && file.getFileName() != null) {

            Path fallbackPath = uploadDir
                    .resolve(file.getFileName())
                    .normalize();

            if (Files.exists(fallbackPath)) {
                inputPath = fallbackPath;
            }
        }

        if (inputPath == null || !Files.exists(inputPath)) {
            throw new IOException(
                    "Word file not found in Backblaze B2 or local storage. " +
                    "Filename: " + file.getFileName() +
                    ", Database path: " + file.getFilePath()
            );
        }

        // 3. Create upload directory
        Files.createDirectories(uploadDir);

        // 4. Validate output filename
        if (outputFileName == null || outputFileName.isBlank()) {
            outputFileName = "converted.pdf";
        }

        outputFileName = Paths.get(outputFileName)
                .getFileName()
                .toString();

        if (!outputFileName.toLowerCase().endsWith(".pdf")) {
            outputFileName += ".pdf";
        }

        // 5. Output path
        Path outputPath = uploadDir
                .resolve(outputFileName)
                .normalize();

        System.out.println("Input Word : " + inputPath);
        System.out.println("Output PDF : " + outputPath);

        // 6. Read Word and create PDF
        try (
                InputStream inputStream =
                        Files.newInputStream(inputPath);

                XWPFDocument wordDocument =
                        new XWPFDocument(inputStream);

                PDDocument pdfDocument =
                        new PDDocument()
        ) {

            PDPage page = new PDPage();
            pdfDocument.addPage(page);

            try (PDPageContentStream contentStream =
                         new PDPageContentStream(pdfDocument, page)) {

                contentStream.beginText();

                contentStream.setFont(
                        new PDType1Font(
                                Standard14Fonts.FontName.HELVETICA
                        ),
                        12
                );

                contentStream.newLineAtOffset(50, 750);

                for (XWPFParagraph paragraph :
                        wordDocument.getParagraphs()) {

                    String text = paragraph.getText();

                    if (text == null || text.isBlank()) {
                        contentStream.newLineAtOffset(0, -15);
                        continue;
                    }

                    contentStream.showText(cleanText(text));
                    contentStream.newLineAtOffset(0, -18);
                }

                contentStream.endText();
            }

            pdfDocument.save(outputPath.toFile());
        }

        // 7. Verify generated PDF
        if (!Files.exists(outputPath)) {
            throw new IOException(
                    "PDF file was not created: " + outputPath
            );
        }

        System.out.println("PDF created successfully: " + outputPath);

        // 8. Save generated PDF record
        PdfFile pdfFile = new PdfFile();

        pdfFile.setFileName(outputFileName);
        pdfFile.setFilePath(
                outputPath.toAbsolutePath().toString()
        );
        pdfFile.setFileSize(Files.size(outputPath));

        pdfRepository.save(pdfFile);

        return outputPath.toAbsolutePath().toString();
    }

    private String cleanText(String text) {
        return text
                .replace("\n", " ")
                .replace("\r", " ")
                .replace("\t", " ")
                .replaceAll("[^\\x20-\\x7E]", "");
    }
}
