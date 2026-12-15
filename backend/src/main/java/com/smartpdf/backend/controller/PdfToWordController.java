
package com.smartpdf.backend.controller;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;
import com.smartpdf.backend.security.GuestIdentityFilter;
import com.smartpdf.backend.service.BackblazeStorageService;
import com.smartpdf.backend.service.PdfToWordService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@RestController
@RequestMapping("/api/pdfs")
public class PdfToWordController {

    private final PdfToWordService pdfToWordService;
    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfToWordController(
            PdfToWordService pdfToWordService,
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfToWordService = pdfToWordService;
        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    // =====================================================
    // PDF TO WORD
    // =====================================================

    @PostMapping("/pdf-to-word/{id}")
    public ResponseEntity<?> convertPdfToWord(
            @PathVariable Long id,
            @RequestParam(defaultValue = "converted.docx")
            String outputFileName,
            HttpServletRequest request) {

        try {

            String guestId = (String) request.getAttribute(
                    GuestIdentityFilter.GUEST_ID_ATTRIBUTE
            );

            if (guestId == null || guestId.isBlank()) {
                return ResponseEntity.status(401)
                        .body(Map.of("error", "Guest identity not found."));
            }

            String fileName = pdfToWordService.convertPdfToWord(
                    id,
                    guestId,
                    outputFileName
            );

            return ResponseEntity.ok(
                    Map.of(
                            "message", "PDF converted to Word successfully.",
                            "fileName", fileName,
                            "downloadUrl", "/api/pdfs/download-word/" + fileName
                    )
            );

        } catch (IOException e) {

            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    // =====================================================
    // DOWNLOAD WORD FROM BACKBLAZE B2
    // =====================================================

    @GetMapping("/download-word/{fileName:.+}")
    public ResponseEntity<?> downloadWord(
            @PathVariable String fileName,
            HttpServletRequest request) {

        Path temporaryFile = null;

        try {

            String guestId = (String) request.getAttribute(
                    GuestIdentityFilter.GUEST_ID_ATTRIBUTE
            );

            if (guestId == null || guestId.isBlank()) {
                return ResponseEntity.status(401)
                        .body(Map.of("error", "Guest identity not found."));
            }

            String safeFileName = Path.of(fileName)
                    .getFileName()
                    .toString();

            // Only allow downloading a Word file owned by this guest.

            PdfFile wordFile = pdfRepository
                    .findByFileNameAndGuestId(safeFileName, guestId)
                    .orElseThrow(() ->
                            new IOException("Word file not found or access denied.")
                    );

            if (!safeFileName.toLowerCase().endsWith(".docx")) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Invalid Word file."));
            }

            // Retrieve the file from B2.

            temporaryFile = storageService.downloadFile(
                    wordFile.getFilePath()
            );

            byte[] fileBytes = Files.readAllBytes(temporaryFile);

            ByteArrayResource resource =
                    new ByteArrayResource(fileBytes);

            return ResponseEntity.ok()
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + safeFileName + "\""
                    )
                    .contentType(
                            MediaType.parseMediaType(
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                            )
                    )
                    .contentLength(fileBytes.length)
                    .body(resource);

        } catch (IOException e) {

            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));

        } finally {

            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException ignored) {
                }
            }
        }
    }
}
