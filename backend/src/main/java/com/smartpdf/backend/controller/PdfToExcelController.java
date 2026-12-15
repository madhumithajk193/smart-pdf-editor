
package com.smartpdf.backend.controller;

import com.smartpdf.backend.security.GuestIdentityFilter;
import com.smartpdf.backend.service.PdfToExcelService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/pdfs")
public class PdfToExcelController {

    private final PdfToExcelService pdfToExcelService;

    public PdfToExcelController(PdfToExcelService pdfToExcelService) {
        this.pdfToExcelService = pdfToExcelService;
    }

    @PostMapping("/pdf-to-excel/{id}")
    public ResponseEntity<?> convertPdfToExcel(
            @PathVariable Long id,
            @RequestParam(defaultValue = "converted.xlsx")
            String outputFileName,
            HttpServletRequest request
    ) {

        try {

            String guestId = (String) request.getAttribute(
                    GuestIdentityFilter.GUEST_ID_ATTRIBUTE
            );

            if (guestId == null || guestId.isBlank()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body("Guest identity is missing.");
            }

            String generatedFileName =
                    pdfToExcelService.convertPdfToExcel(
                            id,
                            guestId,
                            outputFileName
                    );

            Map<String, String> response = new HashMap<>();

            response.put("message", "PDF converted to Excel successfully.");
            response.put("fileName", generatedFileName);
            response.put(
                    "downloadUrl",
                    "/api/pdfs/download-file/" + generatedFileName
            );

            return ResponseEntity.ok(response);

        } catch (IOException e) {

            e.printStackTrace();

            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(e.getMessage());

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.internalServerError()
                    .body("PDF to Excel conversion failed.");
        }
    }
}
