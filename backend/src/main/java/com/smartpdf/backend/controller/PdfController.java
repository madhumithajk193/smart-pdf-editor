package com.smartpdf.backend.controller;
import java.util.UUID;
import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;
import com.smartpdf.backend.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Autowired;
import java.io.FileOutputStream;
import java.util.Map;
import java.nio.file.Paths;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.core.io.InputStreamResource;
import com.smartpdf.backend.entity.CustomFormField;
import com.smartpdf.backend.service.PdfFormFillService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.io.IOException;
import com.smartpdf.backend.dto.PdfFormFillRequest;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpdf.backend.service.PdfBookmarkService;
import com.smartpdf.backend.service.BackblazeStorageService;
import jakarta.servlet.http.HttpServletRequest;
import com.smartpdf.backend.security.GuestIdentityFilter;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import com.smartpdf.backend.service.BackblazeStorageService;
import org.springframework.http.ContentDisposition;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
@RestController
@RequestMapping("/api/pdfs")
@CrossOrigin(origins = "*")
public class PdfController {

    @Autowired
    private PdfService pdfService;
    @Autowired
    private PdfFormFillService pdfFormFillService;
    @Autowired
    private PdfTextService pdfTextService;

    @Autowired
    private PdfEditService pdfEditService;

    @Autowired
    private PdfModifyService pdfModifyService;
    @Autowired
    private PdfHighlightService pdfHighlightService;
    @Autowired
    private PdfWordHighlightService pdfWordHighlightService;
    @Autowired
    private PdfMergeService pdfMergeService;
    @Autowired
    private PdfSplitService pdfSplitService;
    @Autowired
    private PdfDeleteService pdfDeleteService;
    @Autowired
    private PdfRotateService pdfRotateService;
    @Autowired
    private PdfExtractPagesService pdfExtractPagesService;
    @Autowired
    private PdfReorderService pdfReorderService;
    @Autowired
    private PdfPageNumberService pdfPageNumberService;
    @Autowired
    private PdfWatermarkService pdfWatermarkService;
    @Autowired
    private PdfPasswordService pdfPasswordService;
    @Autowired
    private PdfPasswordRemoveService pdfPasswordRemoveService;
    @Autowired
    private PdfMetadataService pdfMetadataService;
    @Autowired
    private PdfCompressionService pdfCompressionService;
    @Autowired
    private PdfToImageService pdfToImageService;
    @Autowired
    private ImageToPdfService imageToPdfService;
    @Autowired
    private PdfPermissionService pdfPermissionService;
    @Autowired
    private PdfThumbnailService pdfThumbnailService;
    @Autowired
    private PdfSignatureService pdfSignatureService;
    @Autowired
    private PdfToWordService pdfToWordService;
    @Autowired
    private WordToPdfService wordToPdfService;
    @Autowired
    private PdfRepository pdfRepository;
    @Autowired
    private PdfToExcelService pdfToExcelService;
    @Autowired
    private PdfSearchService pdfSearchService;
    @Autowired
    private PdfOcrService pdfOcrService;
    @Autowired
    private PdfFindReplaceService pdfFindReplaceService;
    @Autowired
    private PdfFormFillerService pdfFormFillerService;
    @Autowired
    private CustomFormFieldService customFormFieldService;
@Autowired
private ObjectMapper objectMapper;
    @Autowired
    private PdfBookmarkService pdfBookmarkService;
@Autowired
private BackblazeStorageService storageService;
    @Autowired
private BackblazeStorageService backblazeStorageService;
    //upload
  @PostMapping(
          value = "/upload",
          consumes = MediaType.MULTIPART_FORM_DATA_VALUE
  )
  public ResponseEntity<?> uploadPdf(
          @RequestParam(value = "file", required = false) MultipartFile file) {

      System.out.println("=================================");
      System.out.println("UPLOAD ENDPOINT CALLED");

      try {

          if (file == null) {
              System.out.println("FILE IS NULL");
              return ResponseEntity
                      .badRequest()
                      .body("No file received. The form field must be named 'file'.");
          }

          System.out.println("Received file: " + file.getOriginalFilename());
          System.out.println("File size: " + file.getSize());
          System.out.println("Content type: " + file.getContentType());

          if (file.isEmpty()) {
              return ResponseEntity
                      .badRequest()
                      .body("Selected file is empty.");
          }

          PdfFile uploadedPdf = pdfService.uploadPdf(file, getCurrentGuestId());

          System.out.println("UPLOAD SUCCESS");
          System.out.println("Database ID: " + uploadedPdf.getId());
          System.out.println("Saved path: " + uploadedPdf.getFilePath());

          return ResponseEntity.ok(uploadedPdf);

      } catch (Exception e) {

          System.out.println("=================================");
          System.out.println("UPLOAD ERROR");
          System.out.println("Message: " + e.getMessage());
          e.printStackTrace();
          System.out.println("=================================");

          return ResponseEntity
                  .status(HttpStatus.INTERNAL_SERVER_ERROR)
                  .body("Upload failed: " + e.getMessage());
      }
  }

    // Get all PDFs
   @GetMapping
public ResponseEntity<List<PdfFile>> getAllPdfs() {
    return ResponseEntity.ok(
            pdfService.getAllPdfs(getCurrentGuestId())
    );
}

    // Get PDF by ID
    @GetMapping("/{id}")
    public ResponseEntity<PdfFile> getPdfById(@PathVariable Long id) {
        PdfFile pdf = pdfService.getPdfById(id, getCurrentGuestId());
        if (pdf == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(pdf);
    }

    // Download PDF
  
@GetMapping("/download/{id}")
public ResponseEntity<Resource> downloadPdf(
        @PathVariable Long id) {

    try {
        PdfFile pdf = pdfService.getPdfById(id, getCurrentGuestId());

        if (pdf == null ||
                pdf.getFilePath() == null ||
                pdf.getFilePath().isBlank()) {

            return ResponseEntity.notFound().build();
        }

        // Retrieve the PDF from Backblaze B2
        Path downloadedFile = storageService.downloadFile(
                pdf.getFilePath()
        );

        Resource resource =
                new FileSystemResource(downloadedFile);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"download.pdf\""
                )
                .body(resource);

    } catch (Exception e) {
        e.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .build();
    }
}

    
// Download generated PDF from Backblaze B2
@GetMapping("/download-file/{fileName:.+}")
public ResponseEntity<Resource> downloadGeneratedPdf(
        @PathVariable String fileName,
        HttpServletRequest request) {

    try {

        // 1. Get guest ID
        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        System.out.println("=== BOOKMARK DOWNLOAD DEBUG ===");
        System.out.println("Filename: " + fileName);
        System.out.println("Guest ID: " + guestId);

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(
                    HttpStatus.UNAUTHORIZED
            ).build();
        }

        // 2. Find PDF belonging to this guest
        PdfFile pdfFile = pdfRepository
                .findByFileNameAndGuestId(fileName, guestId)
                .orElse(null);

        System.out.println(
                "PDF found in database: " + (pdfFile != null)
        );

        if (pdfFile == null) {
            System.out.println("PDF DATABASE LOOKUP FAILED");
            return ResponseEntity.notFound().build();
        }

        // 3. Get Backblaze storage path
        String storedPath = pdfFile.getFilePath();

        System.out.println("Stored B2 path: " + storedPath);
        System.out.println("Database guest ID: " + pdfFile.getGuestId());

        if (storedPath == null || storedPath.isBlank()) {
            return ResponseEntity.notFound().build();
        }

        // 4. Download from Backblaze
        Path filePath = storageService.downloadFile(storedPath);

        if (filePath == null ||
                !Files.isRegularFile(filePath)) {

            System.out.println("BACKBLAZE DOWNLOAD FAILED");

            return ResponseEntity.notFound().build();
        }

        // 5. Return PDF to browser
        Resource resource = new FileSystemResource(filePath);

        System.out.println("BOOKMARK DOWNLOAD SUCCESS");

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(pdfFile.getFileName())
                                .build()
                                .toString()
                )
                .body(resource);

    } catch (Exception e) {

        System.err.println("BOOKMARK DOWNLOAD ERROR");
        e.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .build();
    }
}


    // Download merged PDF
@GetMapping("/download-merged/{fileName}")
public ResponseEntity<Resource> downloadMergedPdf(
        @PathVariable String fileName,
        HttpServletRequest request) {

    try {
        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        // Find the PDF belonging to this guest only
        PdfFile pdf = pdfRepository
                .findByFileNameAndGuestId(fileName, guestId)
                .orElse(null);

        if (pdf == null || pdf.getFilePath() == null
                || pdf.getFilePath().isBlank()) {
            return ResponseEntity.notFound().build();
        }

        // Download PDF from Backblaze B2
        Path downloadedFile =
                storageService.downloadFile(pdf.getFilePath());

        if (!Files.exists(downloadedFile)) {
            return ResponseEntity.notFound().build();
        }

        Resource resource = new FileSystemResource(downloadedFile);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(pdf.getFileName())
                                .build()
                                .toString()
                )
                .body(resource);

    } catch (Exception e) {
        e.printStackTrace();

        return ResponseEntity.status(
                HttpStatus.INTERNAL_SERVER_ERROR
        ).build();
    }
}

    // ============================================================
// Preview PDF
// ============================================================
@GetMapping("/view/{id}")
public ResponseEntity<Resource> viewPdf(
        @PathVariable Long id) {

    Path downloadedFile = null;

    try {
        // Find PDF record in database
        PdfFile pdf = pdfService.getPdfById(id, getCurrentGuestId());

        if (pdf == null ||
                pdf.getFilePath() == null ||
                pdf.getFilePath().isBlank()) {

            return ResponseEntity.notFound().build();
        }

        // Download PDF from Backblaze B2
        downloadedFile = storageService.downloadFile(
                pdf.getFilePath()
        );

        // Create resource
        Resource resource =
                new FileSystemResource(downloadedFile);

        // Display PDF in browser
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(Files.size(downloadedFile))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"preview.pdf\""
                )
                .body(resource);

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .build();
    }
}

    // Extract text from PDF
    @GetMapping("/text/{id}")
    public ResponseEntity<String> extractPdfText(@PathVariable Long id) {
        try {
            PdfFile pdf = pdfService.getPdfById(id, getCurrentGuestId());
            if (pdf == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("PDF not found");
            }

            String text = pdfTextService.extractText(pdf.getFilePath());
            return ResponseEntity.ok(text);

        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error extracting PDF text: " + e.getMessage());
        }
    }

    // Create edited PDF from text
    @PostMapping("/edit")
    public ResponseEntity<String> createEditedPdf(
            @RequestParam("text") String text,
            @RequestParam("fileName") String fileName) {
        try {
            String savedPath = pdfEditService.createEditedPdf(text, fileName);
            return ResponseEntity.ok("Edited PDF created successfully at: " + savedPath);
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error creating edited PDF: " + e.getMessage());
        }
    }
  
@PostMapping("/add-text/{id}")
public ResponseEntity<String> addTextToPdf(
        @PathVariable Long id,
        @RequestParam("text") String text,
        @RequestParam("pageNumber") int pageNumber,
        @RequestParam("x") float x,
        @RequestParam("y") float y,
        @RequestParam("fontSize") float fontSize,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {

        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Guest identity is missing.");
        }

        String savedFileName = pdfModifyService.addTextToPdf(
                id,
                guestId,
                text,
                pageNumber,
                x,
                y,
                fontSize,
                outputFileName
        );

        return ResponseEntity.ok(savedFileName);

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Error adding text to PDF: " + e.getMessage());
    }
}
 

// Delete PDF
@DeleteMapping("/{id}")
public ResponseEntity<String> deletePdf(
        @PathVariable Long id) {

    try {
        // Get the current guest ID once
        String guestId = getCurrentGuestId();

        // Find the PDF belonging to this guest
        PdfFile pdf = pdfService.getPdfById(id, guestId);

        if (pdf == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("PDF not found");
        }

        // Delete the PDF
        pdfService.deletePdf(id, guestId);

        return ResponseEntity.ok("PDF deleted successfully");

    } catch (IOException e) {
        e.printStackTrace();

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Error deleting PDF: " + e.getMessage());
    }
}

  
@PostMapping("/highlight/{id}")
public ResponseEntity<?> highlightArea(
        @PathVariable Long id,
        @RequestParam("pageNumber") int pageNumber,
        @RequestParam("x") float x,
        @RequestParam("y") float y,
        @RequestParam("width") float width,
        @RequestParam("height") float height,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {

        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Guest session not found."));
        }

        String fileName = pdfHighlightService.highlightArea(
                id,
                guestId,
                pageNumber,
                x,
                y,
                width,
                height,
                outputFileName
        );

        return ResponseEntity.ok(Map.of(
                "message", "PDF highlighted successfully!",
                "fileName", fileName,
                "downloadUrl", "/api/pdfs/download-file/" + fileName
        ));

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity.badRequest().body(Map.of(
                "error", "Error highlighting PDF: " + e.getMessage()
        ));
    }
}

@PostMapping("/highlight-word/{id}")
public ResponseEntity<?> highlightWord(
        @PathVariable Long id,
        @RequestParam("word") String word,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {

        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "error",
                            "Guest session not found. Please refresh and try again."
                    ));
        }

        String fileName = pdfWordHighlightService.highlightWord(
                id,
                guestId,
                word,
                outputFileName
        );

        return ResponseEntity.ok(Map.of(
                "message", "Word highlighted successfully!",
                "fileName", fileName,
                "downloadUrl", "/api/pdfs/download-file/" + fileName
        ));

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity.badRequest().body(Map.of(
                "error", "Error highlighting word: " + e.getMessage()
        ));
    }
}

 
@PostMapping("/merge")
public ResponseEntity<String> mergePdfs(
        @RequestParam("pdfIds") String pdfIds,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    System.out.println("=== PDF MERGE REQUEST RECEIVED ===");

    try {
        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Guest identity is missing. Please refresh the page.");
        }

        String savedPath = pdfMergeService.mergePdfs(
                pdfIds,
                outputFileName,
                guestId
        );

        System.out.println("=== PDF MERGE SUCCESS ===");

        return ResponseEntity.ok(
                "Merged PDF saved at: " + savedPath
        );

    } catch (Exception e) {
        System.err.println("=== PDF MERGE FAILED ===");
        e.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("PDF merge failed: "
                        + e.getClass().getSimpleName()
                        + ": " + e.getMessage());
    }
}

@PostMapping("/split/{id}")
public ResponseEntity<?> splitPdf(
        @PathVariable("id") Long id,
        @RequestParam("pages") String pages,
        @RequestParam("outputPrefix") String outputPrefix,
        HttpServletRequest request) {

    try {

        String guestId = (String) request.getAttribute(
                com.smartpdf.backend.security.GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Guest identity is missing.");
        }

        List<String> result = pdfSplitService.splitPdf(
                id,
                pages,
                outputPrefix,
                guestId
        );

        return ResponseEntity.ok(result);

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body("Error splitting PDF: " + e.getMessage());
    }
}

    @PostMapping("/delete-pages/{id}")
    public ResponseEntity<?> deletePages(
            @PathVariable("id") Long id,
            @RequestParam("pages") String pages,
            @RequestParam("outputFileName") String outputFileName) {

        try {

            String result = pdfDeleteService.deletePages(
                    id,
                    pages,
                    outputFileName
            );

            return ResponseEntity.ok(result);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .badRequest()
                    .body(
                            "Error deleting pages: "
                                    + e.getMessage()
                    );
        }
    }
    @PostMapping("/bookmarks/{pdfId}")
    public ResponseEntity<?> addBookmark(
            @PathVariable Long pdfId,

            @RequestParam String bookmarkTitle,

            @RequestParam Integer pageNumber,

            @RequestParam(
                    value = "outputFileName",
                    required = false
            ) String outputFileName
    ) {

        try {

            if (outputFileName == null ||
                    outputFileName.trim().isEmpty()) {

                outputFileName =
                        "bookmarked-" + pdfId + ".pdf";
            }

            String savedPath =
                    pdfBookmarkService.addBookmark(
                            pdfId,
                            bookmarkTitle,
                            pageNumber,
                            outputFileName
                    );

            String fileName =
                    Paths.get(savedPath)
                            .getFileName()
                            .toString();

            return ResponseEntity.ok(
                    Map.of(
                            "message",
                            "Bookmark added successfully",

                            "fileName",
                            fileName,

                            "downloadUrl",
                            "/api/pdfs/download-file/"
                                    + fileName
                    )
            );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(
                            "Error adding bookmark: "
                                    + e.getMessage()
                    );
        }
    }
  
@PostMapping("/rotate/{id}")
public ResponseEntity<?> rotatePdf(
        @PathVariable("id") Long id,
        @RequestParam("pages") String pages,
        @RequestParam("rotation") int rotation,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {

        String guestId = (String) request.getAttribute(
                com.smartpdf.backend.security.GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Guest identity is missing.");
        }

        String result = pdfRotateService.rotatePdf(
                id,
                pages,
                rotation,
                outputFileName,
                guestId
        );

        return ResponseEntity.ok(result);

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .badRequest()
                .body("Error rotating PDF: " + e.getMessage());
    }
}

   
@PostMapping("/extract-pages/{id}")
public ResponseEntity<?> extractPages(
        @PathVariable("id") Long id,
        @RequestParam("pages") String pages,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {

        String guestId = (String) request.getAttribute(
                com.smartpdf.backend.security.GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Guest identity is missing.");
        }

        String result = pdfExtractPagesService.extractPages(
                id,
                pages,
                outputFileName,
                guestId
        );

        return ResponseEntity.ok(result);

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .badRequest()
                .body("Error extracting pages: " + e.getMessage());
    }
}
@PostMapping("/reorder/{id}")
public ResponseEntity<?> reorderPages(
        @PathVariable("id") Long id,
        @RequestParam("pageOrder") String pageOrder,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {

        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "error",
                            "Guest session not found. Please refresh and try again."
                    ));
        }

        String fileName = pdfReorderService.reorderPages(
                id,
                guestId,
                pageOrder,
                outputFileName
        );

        return ResponseEntity.ok(Map.of(
                "message", "PDF pages reordered successfully!",
                "fileName", fileName,
                "downloadUrl", "/api/pdfs/download-file/" + fileName
        ));

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity.badRequest().body(Map.of(
                "error", "Error reordering pages: " + e.getMessage()
        ));
    }
}

@PostMapping("/add-page-numbers/{id}")
public ResponseEntity<?> addPageNumbers(
        @PathVariable("id") Long id,
        @RequestParam("startingPageNumber") int startingPageNumber,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {

        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "error",
                            "Guest session not found. Please refresh and try again."
                    ));
        }

        String fileName = pdfPageNumberService.addPageNumbers(
                id,
                guestId,
                startingPageNumber,
                outputFileName
        );

        return ResponseEntity.ok(Map.of(
                "message", "Page numbers added successfully!",
                "fileName", fileName,
                "downloadUrl", "/api/pdfs/download-file/" + fileName
        ));

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity.badRequest().body(Map.of(
                "error", "Error adding page numbers: " + e.getMessage()
        ));
    }
}

    @PostMapping("/watermark/{id}")
public ResponseEntity<?> addWatermark(
        @PathVariable Long id,
        @RequestParam("watermarkText") String watermarkText,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {
        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body("Guest identity is missing.");
        }

        String result = pdfWatermarkService.addWatermark(
                id,
                watermarkText,
                outputFileName,
                guestId
        );

        return ResponseEntity.ok(result);

    } catch (Exception e) {
        e.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Error adding watermark: " + e.getMessage());
    }
}

@PostMapping("/protect/{id}")
public ResponseEntity<?> protectPdf(
        @PathVariable("id") Long id,
        @RequestParam("password") String password,
        @RequestParam("outputFileName") String outputFileName,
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

        String fileName = pdfPasswordService.protectPdf(
                id,
                guestId,
                password,
                outputFileName
        );

        return ResponseEntity.ok(
                Map.of(
                        "message", "PDF protected successfully.",
                        "fileName", fileName,
                        "downloadUrl", "/api/pdfs/download-file/" + fileName
                )
        );

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .badRequest()
                .body(Map.of(
                        "error",
                        "Error protecting PDF: " + e.getMessage()
                ));
    }
}

    @PostMapping("/remove-password/{id}")
    public ResponseEntity<?> removePassword(
            @PathVariable("id") Long id,
            @RequestParam("password") String password,
            @RequestParam("outputFileName") String outputFileName) {

        try {

            String result = pdfPasswordRemoveService.removePassword(
                    id,
                    password,
                    outputFileName
            );

            return ResponseEntity.ok(result);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .badRequest()
                    .body(
                            "Error removing password: "
                                    + e.getMessage()
                    );
        }

    }
   
@PostMapping("/metadata/{id}")
public ResponseEntity<?> editMetadata(
        @PathVariable("id") Long id,
        @RequestParam("title") String title,
        @RequestParam("author") String author,
        @RequestParam("subject") String subject,
        @RequestParam("keywords") String keywords,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {

        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Guest identity is missing.");
        }

        String savedFileName = pdfMetadataService.editMetadata(
                id,
                guestId,
                title,
                author,
                subject,
                keywords,
                outputFileName
        );

        return ResponseEntity.ok(savedFileName);

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Error editing metadata: " + e.getMessage());
    }
}

 
@PostMapping("/compress/{id}")
public ResponseEntity<?> compressPdf(
        @PathVariable("id") Long id,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {

        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message", "Guest identity is missing."
                    ));
        }

        String result = pdfCompressionService.compressPdf(
                id,
                guestId,
                outputFileName
        );

        return ResponseEntity.ok(
                Map.of(
                        "message", "PDF compressed successfully!",
                        "fileName", result
                )
        );

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .badRequest()
                .body(
                        Map.of(
                                "message",
                                "Error compressing PDF: " +
                                        (e.getMessage() != null
                                                ? e.getMessage()
                                                : "Unknown error")
                        )
                );
    }
}
@PostMapping("/pdf-to-images/{id}")
public ResponseEntity<?> convertPdfToImages(
        @PathVariable("id") Long id,
        @RequestParam("outputFolder") String outputFolder,
        HttpServletRequest request) {

    try {
        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE);

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message", "Guest identity is missing."));
        }

        String zipFileName =
                pdfToImageService.convertPdfToImages(
                        id, guestId, outputFolder);

        return ResponseEntity.ok(Map.of(
                "message", "PDF pages converted successfully.",
                "fileName", zipFileName));

    } catch (Exception e) {
        e.printStackTrace();

        return ResponseEntity.badRequest().body(Map.of(
                "message", "Error converting PDF to images: "
                        + (e.getMessage() != null
                        ? e.getMessage() : "Unknown error")));
    }
} @GetMapping("/download-images/{fileName:.+}")
public ResponseEntity<?> downloadImages(
        @PathVariable String fileName,
        HttpServletRequest request) {

    Path downloadedPath = null;

    try {
        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE);

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Guest identity is missing.");
        }

        PdfFile zipFile = pdfRepository
                .findByFileNameAndGuestId(fileName, guestId)
                .orElseThrow(() ->
                        new IOException("ZIP file not found."));

        downloadedPath = storageService.downloadFile(
                zipFile.getFilePath());

        byte[] fileBytes = Files.readAllBytes(downloadedPath);

        ByteArrayResource resource =
                new ByteArrayResource(fileBytes);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        "application/zip"))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + fileName + "\"")
                .contentLength(fileBytes.length)
                .body(resource);

    } catch (Exception e) {
        e.printStackTrace();

        return ResponseEntity.badRequest()
                .body("Unable to download image ZIP: "
                        + e.getMessage());

    } finally {
        if (downloadedPath != null) {
            try {
                Files.deleteIfExists(downloadedPath);
            } catch (IOException ignored) {
            }
        }
    }
}
@PostMapping("/images-to-pdf")
public ResponseEntity<?> imagesToPdf(
        @RequestParam("images") MultipartFile[] images,
        @RequestParam("outputFileName") String outputFileName,
        HttpServletRequest request) {

    try {
        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE);

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message", "Guest identity is missing."));
        }

        String result = imageToPdfService.convertImagesToPdf(
                images,
                guestId,
                outputFileName);

        return ResponseEntity.ok(Map.of(
                "message", "Images converted to PDF successfully.",
                "fileName", result));

    } catch (Exception e) {
        e.printStackTrace();

        return ResponseEntity.badRequest().body(Map.of(
                "message", "Error converting images to PDF: "
                        + (e.getMessage() != null
                        ? e.getMessage() : "Unknown error")));
    }
}

   
@PostMapping("/permissions/{id}")
public ResponseEntity<?> protectWithPermissions(
        @PathVariable("id") Long id,
        @RequestParam("ownerPassword") String ownerPassword,
        @RequestParam(value = "userPassword", defaultValue = "") String userPassword,
        @RequestParam("allowPrinting") boolean allowPrinting,
        @RequestParam("allowCopying") boolean allowCopying,
        @RequestParam("allowModification") boolean allowModification,
        @RequestParam("outputFileName") String outputFileName,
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
                            "Guest session not found. Please refresh and try again."
                    ));
        }

        String fileName =
                pdfPermissionService.protectWithPermissions(
                        id,
                        guestId,
                        ownerPassword,
                        userPassword,
                        allowPrinting,
                        allowCopying,
                        allowModification,
                        outputFileName
                );

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "PDF permissions applied successfully!",
                        "fileName",
                        fileName,
                        "downloadUrl",
                        "/api/pdfs/download-file/" +
                                UriUtils.encodePathSegment(
                                        fileName,
                                        StandardCharsets.UTF_8
                                )
                )
        );

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .badRequest()
                .body(Map.of(
                        "error",
                        "Error setting PDF permissions: " +
                                e.getMessage()
                ));
    }
}

    @PostMapping("/thumbnails/{id}")
    public ResponseEntity<?> generateThumbnails(
            @PathVariable("id") Long id,
            @RequestParam("outputFolder") String outputFolder) {

        try {

            String result = pdfThumbnailService.generateThumbnails(
                    id,
                    outputFolder
            );

            return ResponseEntity.ok(result);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .badRequest()
                    .body(
                            "Error generating thumbnails: "
                                    + e.getMessage()
                    );
        }
    }
   
@PostMapping("/to-word/{id}")
public ResponseEntity<?> convertToWord(
        @PathVariable Long id,
        @RequestParam(
                value = "outputFileName",
                defaultValue = "converted.docx"
        ) String outputFileName,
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
                            "error",
                            "Guest identity not found."
                    ));
        }

        String result = pdfToWordService.convertPdfToWord(
                id,
                guestId,
                outputFileName
        );

        return ResponseEntity.ok(
                Map.of(
                        "message", "PDF converted to Word successfully.",
                        "fileName", result,
                        "downloadUrl", "/api/pdfs/download-word/" + result
                )
        );

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "error",
                        "Error converting PDF to Word: " + e.getMessage()
                ));
    }
}


    @PostMapping("/signature/{id}")
    public ResponseEntity<?> addSignature(
            @PathVariable("id") Long id,
            @RequestParam("signature") MultipartFile signature,
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("x") float x,
            @RequestParam("y") float y,
            @RequestParam("width") float width,
            @RequestParam("height") float height,
            @RequestParam("outputFileName") String outputFileName) {

        try {

            String result = pdfSignatureService.addSignature(
                    id,
                    signature,
                    pageNumber,
                    x,
                    y,
                    width,
                    height,
                    outputFileName
            );

            return ResponseEntity.ok(result);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .badRequest()
                    .body(
                            "Error adding signature: "
                                    + e.getMessage()
                    );
        }
    }
    @PostMapping(
            value = "/excel-to-pdf",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_PDF_VALUE
    )
    public ResponseEntity<?> excelToPdf(
            @RequestParam("file") MultipartFile file) {

        try {

            System.out.println("=================================");
            System.out.println("EXCEL TO PDF REQUEST RECEIVED");
            System.out.println("File: " +
                    (file != null
                            ? file.getOriginalFilename()
                            : "NULL"));
            System.out.println("=================================");

            if (file == null || file.isEmpty()) {

                return ResponseEntity
                        .badRequest()
                        .body("Excel file is empty");
            }

            byte[] pdfBytes =
                    pdfService.convertExcelToPdf(file);

            System.out.println(
                    "Excel converted successfully"
            );

            return ResponseEntity.ok()
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"converted-excel.pdf\""
                    )
                    .contentType(
                            MediaType.APPLICATION_PDF
                    )
                    .body(pdfBytes);

        } catch (Exception e) {

            e.printStackTrace();

            System.out.println(
                    "EXCEL TO PDF FAILED: "
                            + e.getMessage()
            );

            return ResponseEntity
                    .status(
                            HttpStatus.INTERNAL_SERVER_ERROR
                    )
                    .body(
                            "Excel to PDF conversion failed: "
                                    + e.getMessage()
                    );
        }
    }
    @PostMapping("/upload-word")
    public ResponseEntity<?> uploadWord(
            @RequestParam("file") MultipartFile file) {

        try {

            // Check file
            if (file == null || file.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body("Please select a Word file");
            }

            // Get filename
            String fileName = file.getOriginalFilename();

            if (fileName == null || fileName.isBlank()) {
                return ResponseEntity.badRequest()
                        .body("Invalid file name");
            }

            // Check Word extension
            String lowerName = fileName.toLowerCase();

            if (!lowerName.endsWith(".docx")
                    && !lowerName.endsWith(".doc")) {

                return ResponseEntity.badRequest()
                        .body("Only .doc and .docx files are allowed");
            }

            // Create uploads folder
            Path uploadDir = Paths
                    .get(System.getProperty("user.dir"))
                    .resolve("uploads")
                    .toAbsolutePath()
                    .normalize();

            Files.createDirectories(uploadDir);

            // Prevent folder/path problems
            fileName = Paths.get(fileName)
                    .getFileName()
                    .toString();

            // File location
            Path filePath = uploadDir.resolve(fileName);

            // Save Word file
            file.transferTo(filePath.toFile());

            // Save database record
            PdfFile pdfFile = new PdfFile();

            pdfFile.setFileName(fileName);

            pdfFile.setFilePath(
                    filePath.toAbsolutePath().toString()
            );

            pdfFile.setFileSize(
                    Files.size(filePath)
            );

            PdfFile saved =
                    pdfRepository.save(pdfFile);

            return ResponseEntity.ok(saved);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .internalServerError()
                    .body(
                            "Word upload failed: "
                                    + e.getMessage()
                    );
        }
    }


    @GetMapping("/download-images")
    public ResponseEntity<Resource> downloadImages(
            @RequestParam("folder") String folder) {

        try {

            Path folderPath = Paths.get(folder).normalize();

            if (!Files.exists(folderPath) ||
                    !Files.isDirectory(folderPath)) {

                folderPath = Paths.get("uploads")
                        .resolve(folder)
                        .normalize();
            }

            if (!Files.exists(folderPath) ||
                    !Files.isDirectory(folderPath)) {

                return ResponseEntity.notFound().build();
            }

            Path zipPath = Paths.get("uploads")
                    .resolve("pdf_images.zip")
                    .normalize();

            try (ZipOutputStream zipOut =
                         new ZipOutputStream(
                                 new FileOutputStream(zipPath.toFile()))) {

                try (var files = Files.list(folderPath)) {

                    files.filter(Files::isRegularFile)
                            .forEach(file -> {

                                try {

                                    ZipEntry entry =
                                            new ZipEntry(
                                                    file.getFileName().toString()
                                            );

                                    zipOut.putNextEntry(entry);

                                    Files.copy(file, zipOut);

                                    zipOut.closeEntry();

                                } catch (IOException e) {

                                    throw new RuntimeException(e);

                                }

                            });
                }
            }

            Resource resource =
                    new FileSystemResource(zipPath);

            return ResponseEntity.ok()
                    .contentType(
                            MediaType.parseMediaType(
                                    "application/zip"
                            )
                    )
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"pdf_images.zip\""
                    )
                    .body(resource);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .build();
        }
    }
        @PostMapping("/to-excel/{id}")
        public ResponseEntity<?> convertToExcel(
                @PathVariable Long id,
                @RequestParam(value = "outputFileName", required = false)
                        String outputFileName) {

            try {

                System.out.println("=================================");
                System.out.println("PDF TO EXCEL REQUEST RECEIVED");
                System.out.println("PDF ID: " + id);
                System.out.println("Output File: " + outputFileName);
                System.out.println("=================================");

                if (outputFileName == null || outputFileName.isBlank()) {
                    outputFileName = "converted.xlsx";
                }

                String excelPath =
                        pdfToExcelService.convertPdfToExcel(
                                id,
                                outputFileName
                        );

                Path filePath = Paths.get(excelPath);

                if (!Files.exists(filePath)) {

                    return ResponseEntity
                            .status(HttpStatus.INTERNAL_SERVER_ERROR)
                            .body("Excel file was created but could not be found: "
                                    + excelPath);
                }

                if (!Files.isRegularFile(filePath)) {

                    return ResponseEntity
                            .status(HttpStatus.INTERNAL_SERVER_ERROR)
                            .body("Generated Excel path is not a file: "
                                    + excelPath);
                }

                Resource resource =
                        new FileSystemResource(filePath);

                String downloadName =
                        Paths.get(outputFileName)
                                .getFileName()
                                .toString();

                if (!downloadName.toLowerCase().endsWith(".xlsx")) {
                    downloadName += ".xlsx";
                }

                System.out.println("=================================");
                System.out.println("PDF TO EXCEL SUCCESS");
                System.out.println("Excel Path: " + excelPath);
                System.out.println("Download Name: " + downloadName);
                System.out.println("=================================");

                return ResponseEntity.ok()
                        .contentType(
                                MediaType.parseMediaType(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                )
                        )
                        .header(
                                HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=\"" + downloadName + "\""
                        )
                        .body(resource);

            } catch (Exception e) {

                e.printStackTrace();

                return ResponseEntity
                        .status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(
                                "PDF to Excel conversion failed: "
                                        + e.getMessage()
                        );
            }
        }
// =========================================================
// SEARCH PDF
// =========================================================

    @GetMapping("/search/{id}")
    public ResponseEntity<?> searchPdf(
            @PathVariable("id") Long id,
            @RequestParam("keyword") String keyword) {

        try {

            System.out.println("=================================");
            System.out.println("PDF SEARCH REQUEST RECEIVED");
            System.out.println("PDF ID : " + id);
            System.out.println("Keyword: " + keyword);
            System.out.println("=================================");

            if (keyword == null ||
                    keyword.trim().isEmpty()) {

                return ResponseEntity
                        .badRequest()
                        .body("Search keyword cannot be empty");
            }

            List<Map<String, Object>> results =
                    pdfSearchService.searchPdf(
                            id,
                            keyword
                    );

            return ResponseEntity.ok(results);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(
                            "PDF search failed: "
                                    + e.getMessage()
                    );
        }
    }
// =========================================================
// OCR PDF
// =========================================================

    @PostMapping("/ocr/{id}")
    public ResponseEntity<?> ocrPdf(
            @PathVariable("id") Long id,
            @RequestParam(
                    value = "language",
                    required = false,
                    defaultValue = "eng"
            )
            String language) {

        try {

            System.out.println("=================================");
            System.out.println("PDF OCR REQUEST RECEIVED");
            System.out.println("PDF ID  : " + id);
            System.out.println("Language: " + language);
            System.out.println("=================================");

            /*
             * Find PDF from database.
             */
            PdfFile pdf = pdfService.getPdfById(id, getCurrentGuestId());

            if (pdf == null) {

                return ResponseEntity
                        .status(HttpStatus.NOT_FOUND)
                        .body("PDF not found");
            }

            /*
             * Validate PDF path.
             */
            if (pdf.getFilePath() == null ||
                    pdf.getFilePath().isBlank()) {

                return ResponseEntity
                        .badRequest()
                        .body(
                                "PDF file path is missing"
                        );
            }

            /*
             * Perform OCR.
             */
            List<Map<String, Object>> results =
                    pdfOcrService.performOcr(
                            pdf.getFilePath(),
                            language
                    );

            /*
             * Return OCR results.
             */
            return ResponseEntity.ok(results);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .status(
                            HttpStatus.INTERNAL_SERVER_ERROR
                    )
                    .body(
                            "PDF OCR failed: "
                                    + e.getMessage()
                    );
        }

    }
@PostMapping("/find-replace/{id}")
public ResponseEntity<?> findAndReplacePdf(
        @PathVariable("id") Long id,
        @RequestParam("searchText") String searchText,
        @RequestParam("replaceText") String replaceText,
        @RequestParam("outputFileName") String outputFileName) {

    Path inputPath = null;
    Path resultPath = null;

    try {

        // 1. Validate input
        if (searchText == null || searchText.isBlank()) {
            return ResponseEntity.badRequest().body(
                    Map.of("success", false,
                           "message", "Search text cannot be empty")
            );
        }

        searchText = searchText.trim();
        replaceText = replaceText == null ? "" : replaceText.trim();

        if (outputFileName == null || outputFileName.isBlank()) {
            outputFileName = "find-replace-result.pdf";
        }

        outputFileName = Paths.get(outputFileName)
                .getFileName().toString();

        if (!outputFileName.toLowerCase().endsWith(".pdf")) {
            outputFileName += ".pdf";
        }

        // 2. Get current guest PDF
        String guestId = getCurrentGuestId();

        PdfFile originalPdf = pdfService.getPdfById(id, guestId);

        if (originalPdf == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("success", false,
                           "message", "PDF not found")
            );
        }

        String originalObjectKey = originalPdf.getFilePath();

        if (originalObjectKey == null || originalObjectKey.isBlank()) {
            throw new IllegalArgumentException(
                    "PDF storage key is missing"
            );
        }

        // 3. Download original PDF from Backblaze B2
        inputPath = backblazeStorageService.downloadFile(
                originalObjectKey
        );

        if (inputPath == null || !Files.exists(inputPath)) {
            throw new IOException("Could not download original PDF");
        }

        // 4. Run existing PDFBox Find & Replace logic
        String generatedPath = pdfFindReplaceService.findAndReplace(
                inputPath.toString(),
                searchText,
                replaceText,
                outputFileName
        );

        if (generatedPath == null || generatedPath.isBlank()) {
            throw new IOException("Generated PDF path is empty");
        }

        resultPath = Paths.get(generatedPath);

        if (!Files.exists(resultPath)) {
            throw new IOException("Generated PDF does not exist");
        }

        // 5. Upload generated PDF to Backblaze B2
        String newObjectKey =
                "find-replace/" + UUID.randomUUID() + "_" + outputFileName;

        backblazeStorageService.uploadPath(
                resultPath,
                newObjectKey
        );

        // 6. Save new PDF record in MySQL
        PdfFile newPdf = new PdfFile();

        newPdf.setFileName(outputFileName);
        newPdf.setFilePath(newObjectKey);
        newPdf.setFileSize(Files.size(resultPath));
        newPdf.setGuestId(guestId);

        PdfFile savedPdf = pdfRepository.save(newPdf);

        // 7. Return result
        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "Find & Replace completed successfully",
                        "pdfId", savedPdf.getId(),
                        "fileName", savedPdf.getFileName(),
                        "downloadUrl",
                        "/api/pdfs/download-file/" +
                                savedPdf.getFileName()
                )
        );

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity.status(
                HttpStatus.INTERNAL_SERVER_ERROR
        ).body(
                Map.of(
                        "success", false,
                        "message", "Find & Replace failed",
                        "error", e.getMessage() == null
                                ? "Unknown error"
                                : e.getMessage()
                )
        );

    } finally {

        // 8. Clean temporary files
        try {
            if (inputPath != null) {
                Files.deleteIfExists(inputPath);
            }

            if (resultPath != null) {
                Files.deleteIfExists(resultPath);
            }
        } catch (IOException cleanupError) {
            cleanupError.printStackTrace();
        }
    }
}

    @PostMapping("/form-fields/{pdfId}")
    public ResponseEntity<?> createFormField(
            @PathVariable Long pdfId,

            @RequestParam String fieldName,

            @RequestParam String fieldType,

            @RequestParam Integer pageNumber,

            @RequestParam Float x,

            @RequestParam Float y,

            @RequestParam Float width,

            @RequestParam Float height
    ) {

        try {

            CustomFormField field =
                    customFormFieldService.createField(
                            pdfId,
                            fieldName,
                            fieldType,
                            pageNumber,
                            x,
                            y,
                            width,
                            height
                    );

            return ResponseEntity.ok(field);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(e.getMessage());
        }
    }
    // =========================================================
// GET FORM FIELDS FOR PDF
// =========================================================

    @GetMapping("/form-fields/{pdfId}")
    public ResponseEntity<?> getFormFields(
            @PathVariable Long pdfId) {

        try {

            List<CustomFormField> fields =
                    customFormFieldService.getFields(pdfId);

            return ResponseEntity.ok(fields);

        } catch (IllegalArgumentException e) {

            return ResponseEntity
                    .status(HttpStatus.NOT_FOUND)
                    .body(e.getMessage());

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error getting form fields: "
                            + e.getMessage());
        }
    }
 
    // =========================================================
// DOWNLOAD FILLED PDF FORM
// =========================================================

    @GetMapping("/download-form/{fileName:.+}")
    public ResponseEntity<Resource> downloadFilledForm(
            @PathVariable String fileName) {

        try {

            Path uploadDirectory =
                    Paths.get(
                                    System.getProperty("user.dir")
                            )
                            .resolve("uploads")
                            .toAbsolutePath()
                            .normalize();

            Path filePath =
                    uploadDirectory
                            .resolve(fileName)
                            .normalize();

            // Prevent path traversal
            if (!filePath.getParent()
                    .equals(uploadDirectory)) {

                return ResponseEntity
                        .badRequest()
                        .build();
            }

            if (!Files.exists(filePath) ||
                    !Files.isRegularFile(filePath)) {

                return ResponseEntity
                        .notFound()
                        .build();
            }

            Resource resource =
                    new FileSystemResource(filePath);

            return ResponseEntity
                    .ok()
                    .contentType(
                            MediaType.APPLICATION_PDF
                    )
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\""
                                    + fileName
                                    + "\""
                    )
                    .body(resource);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .status(
                            HttpStatus.INTERNAL_SERVER_ERROR
                    )
                    .build();
        }
    }
    @PostMapping("/form-fields/fill/{pdfId}")
    public ResponseEntity<?> fillPdfForm(
            @PathVariable Long pdfId,

            @RequestBody Map<String, Object> request
    ) {

        try {

            Object fieldsObject = request.get("fields");
            List<CustomFormField> fields =
                    objectMapper.convertValue(
                            fieldsObject,
                            new TypeReference<List<CustomFormField>>() {}
                    );



            String signatureImage =
                    (String) request.get("signatureImage");

            String outputFileName =
                    (String) request.get("outputFileName");

            String savedPath =
                    pdfFormFillService.fillPdf(
                            pdfId,
                            fields,
                            signatureImage,
                            outputFileName
                    );

            String fileName =
                    Paths.get(savedPath)
                            .getFileName()
                            .toString();

            return ResponseEntity.ok(
                    Map.of(
                            "message",
                            "PDF filled successfully",

                            "fileName",
                            fileName,

                            "downloadUrl",
                            "/api/pdfs/download-file/"
                                    + fileName
                    )
            );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(
                            "Error filling PDF: "
                                    + e.getMessage()
                    );
        }
    }
    private String getCurrentGuestId() {

    ServletRequestAttributes attributes =
            (ServletRequestAttributes)
                    RequestContextHolder.getRequestAttributes();

    if (attributes == null) {
        throw new IllegalStateException(
                "Guest identity is unavailable."
        );
    }

    HttpServletRequest request = attributes.getRequest();

   String guestId = (String) attributes.getRequest().getAttribute(
            GuestIdentityFilter.GUEST_ID_ATTRIBUTE
    );
    if (guestId == null || guestId.isBlank()) {
        throw new IllegalStateException(
                "Guest identity is missing."
        );
    }

    return guestId;
}
}
