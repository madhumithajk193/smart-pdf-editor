
package com.smartpdf.backend.controller;

import com.smartpdf.backend.security.GuestIdentityFilter;
import com.smartpdf.backend.service.PdfResizeService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/pdfs")
public class PdfResizeController {

    @Autowired
    private PdfResizeService pdfResizeService;

    @PostMapping("/resize/{pdfId}")
    public ResponseEntity<?> resizePdf(
            @PathVariable Long pdfId,
            @RequestParam String pageSize,
            @RequestParam(
                    required = false,
                    defaultValue = "PORTRAIT")
            String orientation,
            @RequestParam(
                    required = false,
                    defaultValue = "ALL")
            String applyTo,
            @RequestParam(required = false)
            Integer pageNumber,
            @RequestParam(required = false)
            String outputFileName,
            HttpServletRequest request) {

        try {
            String guestId = (String) request.getAttribute(
                    GuestIdentityFilter.GUEST_ID_ATTRIBUTE);

            if (guestId == null || guestId.isBlank()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of(
                                "message", "Guest identity is missing."));
            }

            String fileName = pdfResizeService.resizePdf(
                    pdfId,
                    guestId,
                    pageSize,
                    orientation,
                    applyTo,
                    pageNumber,
                    outputFileName
            );

            return ResponseEntity.ok(Map.of(
                    "message", "PDF resized successfully.",
                    "fileName", fileName,
                    "downloadUrl",
                            "/api/pdfs/download-file/" + fileName
            ));

        } catch (Exception e) {
            e.printStackTrace();

            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Error resizing PDF.",
                    "error", e.getMessage() != null
                            ? e.getMessage()
                            : "Unknown error."
            ));
        }
    }
}
