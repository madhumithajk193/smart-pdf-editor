
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

@Service
public class PdfPropertiesService {

    @Autowired
    private PdfRepository pdfRepository;

    @Autowired
    private BackblazeStorageService storageService;

    public Map<String, Object> getProperties(
            Long pdfId, String guestId
    ) throws Exception {

        PdfFile pdfFile = pdfRepository
                .findByIdAndGuestId(pdfId, guestId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "PDF not found or access denied"
                        )
                );

        String filePath = pdfFile.getFilePath();

        if (filePath == null || filePath.isBlank()) {
            throw new RuntimeException("PDF file path is missing");
        }

        Path pdfPath = null;
        boolean temporaryFile = false;

        try {
            File localFile = new File(filePath);

            if (localFile.isFile()) {
                pdfPath = localFile.toPath();
            } else {
                pdfPath = storageService.downloadFile(filePath);
                temporaryFile = true;
            }

            if (!Files.isRegularFile(pdfPath)) {
                throw new IOException("PDF file is unavailable");
            }

            File inputFile = pdfPath.toFile();

            Map<String, Object> result = new HashMap<>();

            result.put("success", true);
            result.put("pdfId", pdfId);
            result.put("fileName", pdfFile.getFileName());
            result.put("fileSize", inputFile.length());

            try (PDDocument document = Loader.loadPDF(inputFile)) {

                result.put("pageCount", document.getNumberOfPages());
                result.put("pdfVersion", document.getVersion());

                PDDocumentInformation information =
                        document.getDocumentInformation();

                if (information != null) {
                    result.put("title",
                            emptyIfNull(information.getTitle()));
                    result.put("author",
                            emptyIfNull(information.getAuthor()));
                    result.put("subject",
                            emptyIfNull(information.getSubject()));
                    result.put("keywords",
                            emptyIfNull(information.getKeywords()));
                    result.put("creator",
                            emptyIfNull(information.getCreator()));
                    result.put("producer",
                            emptyIfNull(information.getProducer()));
                    result.put("creationDate",
                            formatDate(information.getCreationDate()));
                    result.put("modificationDate",
                            formatDate(information.getModificationDate()));
                } else {
                    addEmptyMetadata(result);
                }
            }

            return result;

        } finally {
            if (temporaryFile && pdfPath != null) {
                try {
                    Files.deleteIfExists(pdfPath);
                } catch (IOException e) {
                    System.err.println(
                            "Could not delete temporary PDF: "
                                    + e.getMessage()
                    );
                }
            }
        }
    }

    private void addEmptyMetadata(Map<String, Object> result) {
        result.put("title", "");
        result.put("author", "");
        result.put("subject", "");
        result.put("keywords", "");
        result.put("creator", "");
        result.put("producer", "");
        result.put("creationDate", "");
        result.put("modificationDate", "");
    }

    private String emptyIfNull(String value) {
        return value == null ? "" : value;
    }

    private String formatDate(Calendar calendar) {
        if (calendar == null) {
            return "";
        }

        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                .format(calendar.getTime());
    }
}
