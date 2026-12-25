
package com.smartpdf.backend.service;

import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PdfOcrService {

    private final BackblazeStorageService storageService;

    public PdfOcrService(BackblazeStorageService storageService) {
        this.storageService = storageService;
    }

    public List<Map<String, Object>> performOcr(
            String pdfPath,
            String language
    ) throws IOException, TesseractException {

        if (pdfPath == null || pdfPath.isBlank()) {
            throw new IOException("PDF path is missing.");
        }

        if (language == null || language.isBlank()) {
            language = "eng";
        }

        Path actualPdfPath;
        boolean downloadedFromB2 = false;

        // Use a local file only if it really exists.
        Path possibleLocalPath = Path.of(pdfPath);

        if (Files.isRegularFile(possibleLocalPath)) {
            actualPdfPath = possibleLocalPath;
        } else {
            // B2 object keys should be relative paths.
            if (possibleLocalPath.isAbsolute()) {
                throw new IOException(
                        "Local PDF path is unavailable on the server: "
                                + pdfPath
                                + ". The PDF must be uploaded to Backblaze B2."
                );
            }

            actualPdfPath = storageService.downloadFile(pdfPath);
            downloadedFromB2 = true;
        }

        try {
            System.out.println("OCR PDF: " + actualPdfPath);
            System.out.println("PDF size: " + Files.size(actualPdfPath));

            if (Files.size(actualPdfPath) == 0) {
                throw new IOException("Downloaded PDF is empty.");
            }

            String tessdataPath = System.getenv("TESSDATA_PATH");

            if (tessdataPath == null || tessdataPath.isBlank()) {
                throw new IOException(
                        "TESSDATA_PATH environment variable is not configured."
                );
            }

            Tesseract tesseract = new Tesseract();
            tesseract.setDatapath(tessdataPath);
            tesseract.setLanguage(language);

            List<Map<String, Object>> results = new ArrayList<>();

            try (PDDocument document = Loader.loadPDF(actualPdfPath.toFile())) {

                PDFRenderer renderer = new PDFRenderer(document);

                for (int pageIndex = 0;
                     pageIndex < document.getNumberOfPages();
                     pageIndex++) {

                    BufferedImage image = renderer.renderImageWithDPI(
                            pageIndex,
                            300,
                            ImageType.RGB
                    );

                    String text = tesseract.doOCR(image);
                    String extractedText = text == null ? "" : text.trim();

                    Map<String, Object> pageResult = new HashMap<>();
                    pageResult.put("page", pageIndex + 1);
                    pageResult.put("text", extractedText);
                    pageResult.put("characterCount", extractedText.length());

                    results.add(pageResult);

                    System.out.println(
                            "OCR completed for page " + (pageIndex + 1)
                    );
                }
            }

            return results;

        } finally {
            if (downloadedFromB2) {
                Files.deleteIfExists(actualPdfPath);
            }
        }
    }
}
