
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
public class PdfPrintService {

    @Autowired
    private PdfRepository pdfRepository;

    @Autowired
    private BackblazeStorageService storageService;

    /**
     * Retrieves a PDF only if it belongs to the current guest.
     */
    public Path getPdfForPrinting(Long pdfId, String guestId)
            throws IOException {

        PdfFile pdfFile = pdfRepository
                .findByIdAndGuestId(pdfId, guestId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "PDF not found or access denied"
                        )
                );

        String filePath = pdfFile.getFilePath();

        if (filePath == null || filePath.isBlank()) {
            throw new RuntimeException(
                    "PDF file path is missing"
            );
        }

        // Support older records stored as local file paths.
        File localFile = new File(filePath);

        if (localFile.isAbsolute() && localFile.exists()
                && localFile.isFile()) {

            return localFile.toPath();
        }

        // Otherwise, retrieve the PDF from Backblaze.
        Path downloadedFile =
                storageService.downloadFile(filePath);

        if (!Files.exists(downloadedFile)
                || !Files.isRegularFile(downloadedFile)) {

            Files.deleteIfExists(downloadedFile);

            throw new IOException(
                    "Downloaded PDF file is unavailable"
            );
        }

        return downloadedFile;
    }

    /**
     * Deletes a temporary Backblaze download after printing.
     * Do not call this for an original local file.
     */
    public void deleteTemporaryFile(Path file) {

        if (file == null) {
            return;
        }

        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            System.err.println(
                    "Could not delete temporary PDF: "
                            + e.getMessage()
            );
        }
    }
}
