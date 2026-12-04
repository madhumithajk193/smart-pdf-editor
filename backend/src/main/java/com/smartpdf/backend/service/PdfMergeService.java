
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class PdfMergeService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    private final Path uploadDir =
            Paths.get("uploads").toAbsolutePath().normalize();

    public PdfMergeService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    // =========================================================
    // MERGE PDFs
    // =========================================================

    @Transactional
    public String mergePdfs(
            String pdfIds,
            String outputFileName,
            String guestId) throws IOException {

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest identity is missing.");
        }

        if (pdfIds == null || pdfIds.isBlank()) {
            throw new IOException(
                    "Please select at least two PDFs.");
        }

        String[] ids = pdfIds.split(",");

        Set<Long> uniqueIds = new HashSet<>();

        List<Path> sourceFiles = new ArrayList<>();

        List<Path> temporaryFiles = new ArrayList<>();

        Path outputPath = null;

        String uploadedObjectKey = null;

        try {

            // =================================================
            // 1. DOWNLOAD AND VALIDATE SELECTED PDFs
            // =================================================

            for (String idText : ids) {

                final Long id;

                try {

                    id = Long.parseLong(idText.trim());

                } catch (NumberFormatException e) {

                    throw new IOException(
                            "Invalid PDF ID: " + idText, e);
                }

                if (id <= 0 || !uniqueIds.add(id)) {

                    throw new IOException(
                            "PDF IDs must be positive and must not repeat.");
                }

                // Retrieve only PDFs belonging to this guest.
                PdfFile pdf = pdfRepository
                        .findByIdAndGuestId(id, guestId)
                        .orElseThrow(() ->
                                new IOException(
                                        "PDF not found or access denied: " + id
                                )
                        );

                String storedPath = pdf.getFilePath();

                if (storedPath == null || storedPath.isBlank()) {

                    throw new IOException(
                            "Stored file reference is missing for PDF ID "
                                    + id);
                }

                Path source = null;

                // Check whether the file exists locally.
                try {

                    Path possibleLocalPath =
                            Paths.get(storedPath)
                                    .toAbsolutePath()
                                    .normalize();

                    if (Files.isRegularFile(possibleLocalPath)
                            && Files.isReadable(possibleLocalPath)) {

                        source = possibleLocalPath;
                    }

                } catch (InvalidPathException ignored) {

                    // If not a valid local path, use Backblaze.
                }

                // Download from Backblaze if not found locally.
                if (source == null) {

                    source = storageService.downloadFile(storedPath);

                    if (source == null
                            || !Files.isRegularFile(source)
                            || !Files.isReadable(source)) {

                        throw new IOException(
                                "Unable to download PDF ID "
                                        + id + " from storage.");
                    }

                    temporaryFiles.add(source);
                }

                // Validate the PDF filename.
                String originalName = pdf.getFileName();

                if (originalName == null
                        || !originalName.toLowerCase()
                                .endsWith(".pdf")) {

                    throw new IOException(
                            "Selected file is not a PDF: "
                                    + originalName);
                }

                // Validate that PDFBox can read the PDF.
                try (PDDocument document =
                             Loader.loadPDF(source.toFile())) {

                    if (document.getNumberOfPages() == 0) {

                        throw new IOException(
                                "PDF ID " + id
                                        + " contains no pages.");
                    }

                } catch (IOException e) {

                    throw new IOException(
                            "Cannot read PDF ID " + id
                                    + ". The file may be damaged or password-protected.",
                            e);
                }

                sourceFiles.add(source);
            }

            if (sourceFiles.size() < 2) {

                throw new IOException(
                        "Select at least two PDFs to merge.");
            }

            // =================================================
            // 2. VALIDATE OUTPUT FILENAME
            // =================================================

            if (outputFileName == null
                    || outputFileName.isBlank()) {

                outputFileName = "merged.pdf";
            }

            String safeName;

            try {

                safeName = Paths.get(outputFileName.trim())
                        .getFileName()
                        .toString();

            } catch (InvalidPathException e) {

                throw new IOException(
                        "Invalid output filename.", e);
            }

            if (!safeName.toLowerCase().endsWith(".pdf")) {

                safeName += ".pdf";
            }

            if (!safeName.matches("[a-zA-Z0-9 _.-]+\\.pdf")
                    || safeName.equals(".pdf")
                    || safeName.equals("..pdf")) {

                throw new IOException(
                        "Invalid output PDF filename.");
            }

            // Create a unique filename.
            safeName = System.currentTimeMillis()
                    + "-" + safeName;

            // =================================================
            // 3. CREATE LOCAL OUTPUT FILE
            // =================================================

            Files.createDirectories(uploadDir);

            outputPath = uploadDir.resolve(safeName).normalize();

            if (!outputPath.getParent().equals(uploadDir)) {

                throw new IOException(
                        "Invalid output path.");
            }

            // =================================================
            // 4. MERGE SELECTED PDFs
            // =================================================

            PDFMergerUtility merger = new PDFMergerUtility();

            merger.setDestinationFileName(
                    outputPath.toString());

            for (Path source : sourceFiles) {

                merger.addSource(source.toFile());
            }

            merger.mergeDocuments(null);

            if (!Files.isRegularFile(outputPath)
                    || Files.size(outputPath) == 0) {

                throw new IOException(
                        "The merged PDF was not created.");
            }

            // =================================================
            // 5. UPLOAD MERGED PDF TO BACKBLAZE
            // =================================================

            uploadedObjectKey = "merged/" + safeName;

            storageService.uploadPath(
                    outputPath,
                    uploadedObjectKey
            );

            // =================================================
            // 6. SAVE MERGED PDF DETAILS IN MYSQL
            // =================================================

            PdfFile mergedPdf = new PdfFile();

            mergedPdf.setFileName(safeName);

            mergedPdf.setFilePath(uploadedObjectKey);

            mergedPdf.setFileSize(
                    Files.size(outputPath));

            // IMPORTANT: Associate merged PDF with its owner.
            mergedPdf.setGuestId(guestId);

            pdfRepository.save(mergedPdf);

            System.out.println(
                    "=== MERGED PDF SAVED SUCCESSFULLY ===");

            System.out.println(
                    "Filename: " + safeName);

            System.out.println(
                    "Backblaze object key: " + uploadedObjectKey);

            // Return the actual saved filename.
            return safeName;

        } catch (Exception e) {

            System.err.println(
                    "=== PDF MERGE SERVICE FAILED ===");

            e.printStackTrace();

            if (e instanceof IOException ioException) {

                throw ioException;
            }

            throw new IOException(
                    "PDF merge failed: " + e.getMessage(), e);

        } finally {

            // =================================================
            // 7. CLEAN UP TEMPORARY SOURCE FILES
            // =================================================

            for (Path temp : temporaryFiles) {

                try {

                    Files.deleteIfExists(temp);

                } catch (IOException cleanupError) {

                    System.err.println(
                            "Could not delete temporary source file: "
                                    + temp);
                }
            }

            // =================================================
            // 8. CLEAN UP LOCAL MERGED FILE
            // =================================================

            if (outputPath != null) {

                try {

                    Files.deleteIfExists(outputPath);

                } catch (IOException cleanupError) {

                    System.err.println(
                            "Could not delete local merged file: "
                                    + outputPath);
                }
            }
        }
    }
}
