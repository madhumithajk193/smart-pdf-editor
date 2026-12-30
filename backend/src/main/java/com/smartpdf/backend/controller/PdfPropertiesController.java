
package com.smartpdf.backend.controller;

import com.smartpdf.backend.service.PdfPropertiesService;
import com.smartpdf.backend.security.GuestIdentityFilter;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
@RestController
@RequestMapping("/api/pdf-properties")
@CrossOrigin(origins = "*")
        
 @RestController
@RequestMapping("/api/pdf-properties")
@CrossOrigin(
        origins = "https://smartpdf-editor-frontend.onrender.com",
        allowCredentials = "true"
)
public class PdfPropertiesController {

    @Autowired
    private PdfPropertiesService pdfPropertiesService;

    @GetMapping("/{pdfId}")
    public ResponseEntity<?> getPdfProperties(
            @PathVariable Long pdfId,
            HttpServletRequest request
    ) {
        try {
            String guestId = (String) request.getAttribute(
                    GuestIdentityFilter.GUEST_ID_ATTRIBUTE
            );

            if (guestId == null || guestId.isBlank()) {
                return ResponseEntity
                        .status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of(
                                "success", false,
                                "message", "Guest identity not found"
                        ));
            }

            Map<String, Object> properties =
                    pdfPropertiesService.getProperties(pdfId, guestId);

            return ResponseEntity.ok(properties);

        } catch (RuntimeException e) {
            return ResponseEntity
                    .status(HttpStatus.NOT_FOUND)
                    .body(Map.of(
                            "success", false,
                            "message", e.getMessage() == null
                                    ? "PDF not found or access denied"
                                    : e.getMessage()
                    ));

        } catch (Exception e) {
            e.printStackTrace();

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "success", false,
                            "message", "Failed to read PDF properties"
                    ));
        }
    }
}

