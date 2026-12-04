
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;

import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class PdfBookmarkService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfBookmarkService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    // ============================================================
    // ADD BOOKMARK
    // ============================================================

    @Transactional
    public String addBookmark(
            Long pdfId,
            String bookmarkTitle,
            Integer pageNumber,
            String outputFileName
    ) throws Exception {

        Path inputFile = null;
        Path outputPath = null;

        boolean temporaryInput = false;

        try {

            // ----------------------------------------------------
            // VALIDATE INPUT
            // ----------------------------------------------------

            if (pdfId == null || pdfId <= 0) {
                throw new IllegalArgumentException(
                        "Valid PDF ID is required."
                );
            }

            if (bookmarkTitle == null ||
                    bookmarkTitle.isBlank()) {

                throw new IllegalArgumentException(
                        "Bookmark title is required."
                );
            }

            if (pageNumber == null || pageNumber < 1) {
                throw new IllegalArgumentException(
                        "Page number must be at least 1."
                );
            }

            // ----------------------------------------------------
            // FIND ORIGINAL PDF
            // ----------------------------------------------------

            PdfFile pdfFile = pdfRepository.findById(pdfId)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "PDF not found with ID: " + pdfId
                            )
                    );

            String storedPath = pdfFile.getFilePath();

            if (storedPath == null || storedPath.isBlank()) {
                throw new IOException(
                        "Original PDF storage path is missing."
                );
            }

            // ----------------------------------------------------
            // DOWNLOAD ORIGINAL PDF
            // ----------------------------------------------------

            try {

                Path possibleLocalPath =
                        Paths.get(storedPath)
                                .toAbsolutePath()
                                .normalize();

                if (Files.isRegularFile(possibleLocalPath)
                        && Files.isReadable(possibleLocalPath)) {

                    inputFile = possibleLocalPath;

                }

            } catch (InvalidPathException ignored) {
                // The path may be a Backblaze object key.
            }

            if (inputFile == null) {

                inputFile = storageService.downloadFile(storedPath);

                temporaryInput = true;

                if (inputFile == null ||
                        !Files.isRegularFile(inputFile) ||
                        !Files.isReadable(inputFile)) {

                    throw new IOException(
                            "Unable to download the original PDF from Backblaze."
                    );
                }
            }

            // ----------------------------------------------------
            // GENERATE OUTPUT FILENAME
            // ----------------------------------------------------

            String safeName = outputFileName;

            if (safeName == null || safeName.isBlank()) {
                safeName = "bookmarked-result.pdf";
            }

            safeName = safeName.trim();

            try {
                safeName = Paths.get(safeName)
                        .getFileName()
                        .toString();
            } catch (InvalidPathException e) {
                throw new IOException(
                        "Invalid output filename.", e
                );
            }

            if (!safeName.toLowerCase().endsWith(".pdf")) {
                safeName += ".pdf";
            }

            if (!safeName.matches("[a-zA-Z0-9 _.-]+\\.pdf")
                    || safeName.equals(".pdf")
                    || safeName.equals("..pdf")) {

                throw new IOException(
                        "Invalid output PDF filename."
                );
            }

            // Add timestamp to prevent filename collisions.
            safeName = System.currentTimeMillis() + "_" + safeName;

            // ----------------------------------------------------
            // CREATE TEMPORARY OUTPUT FILE
            // ----------------------------------------------------

            outputPath = Files.createTempFile(
                    "bookmarked-",
                    ".pdf"
            );

            // ----------------------------------------------------
            // LOAD PDF AND ADD BOOKMARK
            // ----------------------------------------------------

            try (PDDocument document =
                         Loader.loadPDF(inputFile.toFile())) {

                int totalPages = document.getNumberOfPages();

                if (pageNumber > totalPages) {
                    throw new IllegalArgumentException(
                            "Page number " + pageNumber
                                    + " is invalid. PDF has "
                                    + totalPages + " pages."
                    );
                }

                PDPage targetPage =
                        document.getPage(pageNumber - 1);

                // Get existing bookmark tree.
                PDDocumentOutline outline =
                        document.getDocumentCatalog()
                                .getDocumentOutline();

                // Create bookmark tree if it does not exist.
                if (outline == null) {

                    outline = new PDDocumentOutline();

                    document.getDocumentCatalog()
                            .setDocumentOutline(outline);
                }

                // Create bookmark.
                PDOutlineItem bookmark = new PDOutlineItem();

                bookmark.setTitle(bookmarkTitle.trim());

                bookmark.setDestination(targetPage);

                // Add bookmark.
                outline.addLast(bookmark);

                outline.openNode();

                // Save modified PDF.
                document.save(outputPath.toFile());
            }

            // ----------------------------------------------------
            // VERIFY OUTPUT PDF
            // ----------------------------------------------------

            if (!Files.isRegularFile(outputPath)
                    || Files.size(outputPath) == 0) {

                throw new IOException(
                        "Bookmarked PDF was not created."
                );
            }

            // ----------------------------------------------------
            // UPLOAD TO BACKBLAZE
            // ----------------------------------------------------

            String objectKey = "bookmarked/" + safeName;

            storageService.uploadPath(
                    outputPath,
                    objectKey
            );

            // ----------------------------------------------------
            // SAVE NEW PDF RECORD IN DATABASE
            // ----------------------------------------------------

            PdfFile bookmarkedPdf = new PdfFile();

            bookmarkedPdf.setFileName(safeName);

            bookmarkedPdf.setFilePath(objectKey);

            bookmarkedPdf.setFileSize(
                    Files.size(outputPath)
            );

            // Preserve the original PDF's guest ownership.
            bookmarkedPdf.setGuestId(
                    pdfFile.getGuestId()
            );

            pdfRepository.save(bookmarkedPdf);

            System.out.println(
                    "=== PDF BOOKMARK CREATED SUCCESSFULLY ==="
            );

            System.out.println(
                    "Generated file: " + safeName
            );

            return objectKey;

        } catch (Exception e) {

            System.err.println(
                    "=== PDF BOOKMARK FAILED ==="
            );

            e.printStackTrace();

            throw e;

        } finally {

            // Clean up downloaded temporary original.
            if (temporaryInput && inputFile != null) {
                try {
                    Files.deleteIfExists(inputFile);
                } catch (IOException ignored) {
                    // Best-effort cleanup.
                }
            }

            // Clean up temporary output.
            if (outputPath != null) {
                try {
                    Files.deleteIfExists(outputPath);
                } catch (IOException ignored) {
                    // Best-effort cleanup.
                }
            }
        }
    }
}
