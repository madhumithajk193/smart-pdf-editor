
package com.smartpdf.backend.controller;

import com.smartpdf.backend.security.GuestIdentityFilter;
import com.smartpdf.backend.service.ExcelToPdfService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/pdfs")
public class ExcelToPdfController {

    private final ExcelToPdfService excelToPdfService;

    public ExcelToPdfController(
            ExcelToPdfService excelToPdfService) {

        this.excelToPdfService = excelToPdfService;
    }

    // =====================================================
    // EXCEL TO PDF
    // =====================================================

    @PostMapping(
            value = "/excel-to-pdf",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> convertExcelToPdf(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String outputFileName,
            HttpServletRequest request) {

        try {

            String guestId = (String) request.getAttribute(
                    GuestIdentityFilter.GUEST_ID_ATTRIBUTE
            );

            if (guestId == null || guestId.isBlank()) {
                return ResponseEntity
                        .status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of(
                                "error",
                                "Guest identity not found."
                        ));
            }

            String fileName = excelToPdfService.convertExcelToPdf(
                    file,
                    guestId,
                    outputFileName
            );

            return ResponseEntity.ok(
                    Map.of(
                            "message", "Excel converted to PDF successfully.",
                            "fileName", fileName,
                            "downloadUrl",
                            "/api/pdfs/download-file/" + fileName
                    )
            );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(Map.of(
                            "error",
                            "Excel to PDF conversion failed: " +
                                    e.getMessage()
                    ));
        }
    }
}
