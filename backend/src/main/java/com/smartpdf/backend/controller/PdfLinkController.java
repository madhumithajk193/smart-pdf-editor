
package com.smartpdf.backend.controller;

import com.smartpdf.backend.security.GuestIdentityFilter;
import com.smartpdf.backend.service.PdfLinkService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/pdfs")
@CrossOrigin(origins = "*")
public class PdfLinkController {

    @Autowired
    private PdfLinkService pdfLinkService;

    @PostMapping("/add-link")
    public ResponseEntity<?> addLink(
            @RequestParam Long pdfId,
            @RequestParam Integer pageNumber,
            @RequestParam Float x,
            @RequestParam Float y,
            @RequestParam Float width,
            @RequestParam Float height,
            @RequestParam String url,
            @RequestParam(required = false) String outputFileName,
            HttpServletRequest request
    ) {
        try {

            // Get the guest ID created by GuestIdentityFilter
            String guestId = (String) request.getAttribute(
                    GuestIdentityFilter.GUEST_ID_ATTRIBUTE
            );

            if (guestId == null || guestId.isBlank()) {
                throw new IllegalArgumentException(
                        "Guest identity not found. Please refresh the page."
                );
            }

            // Call the updated service with all 9 arguments
            String uploadedObjectKey = pdfLinkService.addLink(
                    pdfId,
                    pageNumber,
                    x,
                    y,
                    width,
                    height,
                    url,
                    outputFileName,
                    guestId
            );

            // Extract the filename from the Backblaze object key.
            // Example: linked/1234567890_result.pdf -> result.pdf
            String storedName = Paths.get(uploadedObjectKey)
                    .getFileName()
                    .toString();

            String fileName = storedName.replaceFirst("^\\d+_", "");

            Map<String, Object> response = new HashMap<>();

            response.put("success", true);
            response.put("message", "PDF link added successfully");
            response.put("fileName", fileName);
            response.put("filePath", uploadedObjectKey);
            response.put(
                    "downloadUrl",
                    "/api/pdfs/download-file/" + fileName
            );

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", e.getMessage());

            return ResponseEntity.badRequest().body(response);

        } catch (Exception e) {

            e.printStackTrace();

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put(
                    "error",
                    e.getMessage() != null
                            ? e.getMessage()
                            : "Failed to add PDF link"
            );

            return ResponseEntity.status(
                    HttpStatus.INTERNAL_SERVER_ERROR
            ).body(response);
        }
    }
}
