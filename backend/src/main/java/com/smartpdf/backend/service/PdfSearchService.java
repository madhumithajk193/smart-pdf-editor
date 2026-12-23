
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class PdfSearchService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfSearchService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public List<Map<String, Object>> searchPdf(
            Long id,
            String keyword
    ) throws IOException {

        if (keyword == null || keyword.isBlank()) {
            throw new IOException("Search keyword cannot be empty");
        }

        keyword = keyword.trim();

        PdfFile pdfFile = pdfRepository.findById(id)
                .orElseThrow(() ->
                        new IOException("PDF not found. ID: " + id)
                );

        String storedPath = pdfFile.getFilePath();

        if (storedPath == null || storedPath.isBlank()) {
            throw new IOException("PDF file path is empty. ID: " + id);
        }

        // Use local file if it exists; otherwise download from B2.
        Path pdfPath = Paths.get(storedPath);

        if (!Files.isRegularFile(pdfPath)) {
            pdfPath = storageService.downloadFile(storedPath);
        }

        if (pdfPath == null || !Files.isRegularFile(pdfPath)) {
            throw new IOException("PDF could not be found in storage.");
        }

        List<Map<String, Object>> results = new ArrayList<>();

        String searchKeyword = keyword.toLowerCase(Locale.ROOT);

        try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {

            int totalPages = document.getNumberOfPages();

            for (int pageNumber = 1;
                 pageNumber <= totalPages;
                 pageNumber++) {

                PDFTextStripper stripper = new PDFTextStripper();

                stripper.setStartPage(pageNumber);
                stripper.setEndPage(pageNumber);

                String pageText = stripper.getText(document);

                if (pageText == null || pageText.isBlank()) {
                    continue;
                }

                String[] lines = pageText.split("\\R");

                for (String line : lines) {

                    if (line == null || line.isBlank()) {
                        continue;
                    }

                    String trimmedLine = line.trim();

                    if (trimmedLine.toLowerCase(Locale.ROOT)
                            .contains(searchKeyword)) {

                        Map<String, Object> result =
                                new LinkedHashMap<>();

                        result.put("page", pageNumber);
                        result.put("text", trimmedLine);

                        results.add(result);
                    }
                }
            }
        }

        System.out.println("====================================");
        System.out.println("PDF SEARCH SUCCESS");
        System.out.println("PDF ID  : " + id);
        System.out.println("Keyword : " + keyword);
        System.out.println("Results : " + results.size());
        System.out.println("====================================");

        return results;
    }
}
