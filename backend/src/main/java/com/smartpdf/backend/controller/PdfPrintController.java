
package com.smartpdf.backend.controller;

import com.smartpdf.backend.service.PdfPrintService;
import com.smartpdf.backend.security.GuestIdentityFilter;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@RestController
@RequestMapping("/api/pdf-print")
public class PdfPrintController {

    @Autowired
    private PdfPrintService pdfPrintService;

    private String getCurrentGuestId() {

        ServletRequestAttributes attributes =
                (ServletRequestAttributes)
                        RequestContextHolder.getRequestAttributes();

        if (attributes == null) {
            throw new IllegalStateException(
                    "Request context is unavailable"
            );
        }

        HttpServletRequest request =
                attributes.getRequest();

        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            throw new IllegalStateException(
                    "Guest identity not found"
            );
        }

        return guestId;
    }

    @GetMapping("/{pdfId}")
    public ResponseEntity<?> getPdfForPrinting(
            @PathVariable Long pdfId) {

        Path pdfPath = null;
        InputStream inputStream = null;
        boolean temporaryFile = false;

        try {

            String guestId = getCurrentGuestId();

            pdfPath = pdfPrintService.getPdfForPrinting(
                    pdfId,
                    guestId
            );

            temporaryFile = pdfPath.getFileName()
                    .toString()
                    .startsWith("smartpdf-");

            inputStream = Files.newInputStream(pdfPath);

            InputStream finalInputStream = inputStream;
            Path finalPdfPath = pdfPath;
            boolean deleteAfterResponse = temporaryFile;

            InputStreamResource resource =
                    new InputStreamResource(finalInputStream) {
                        @Override
                        public void close() throws java.io.IOException {
                            try {
                                super.getInputStream().close();
                            } finally {
                                if (deleteAfterResponse) {
                                    pdfPrintService.deleteTemporaryFile(
                                            finalPdfPath
                                    );
                                }
                            }
                        }
                    };

            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            "inline; filename=\"document.pdf\""
                    )
                    .body(resource);

        } catch (RuntimeException e) {

            if (temporaryFile && pdfPath != null) {
                pdfPrintService.deleteTemporaryFile(pdfPath);
            }

            return ResponseEntity.notFound().build();

        } catch (Exception e) {

            e.printStackTrace();

            if (inputStream != null) {
                try {
                    inputStream.close();
                } catch (Exception ignored) {
                }
            }

            if (temporaryFile && pdfPath != null) {
                pdfPrintService.deleteTemporaryFile(pdfPath);
            }

            return ResponseEntity.internalServerError().build();
        }
    }
}
