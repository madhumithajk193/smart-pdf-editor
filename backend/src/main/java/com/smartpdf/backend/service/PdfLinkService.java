
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageContentStream.AppendMode;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.color.PDColor;
import org.apache.pdfbox.pdmodel.graphics.color.PDDeviceRGB;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Service
public class PdfLinkService {

    @Autowired
    private PdfRepository pdfRepository;

    @Autowired
    private BackblazeStorageService storageService;

    // ============================================================
    // ADD LINK TO PDF
    // ============================================================

    public String addLink(
            Long pdfId,
            Integer pageNumber,
            Float x,
            Float y,
            Float width,
            Float height,
            String url,
            String outputFileName,
            String guestId
    ) throws Exception {

        Path inputFile = null;
        Path outputFile = null;
        String uploadedObjectKey = null;

        try {

            // ====================================================
            // VALIDATION
            // ====================================================

            if (pdfId == null) {
                throw new IllegalArgumentException(
                        "PDF ID is required"
                );
            }

            if (guestId == null || guestId.isBlank()) {
                throw new IllegalArgumentException(
                        "Guest identity is missing"
                );
            }

            if (pageNumber == null || pageNumber < 1) {
                throw new IllegalArgumentException(
                        "Page number must be at least 1"
                );
            }

            if (x == null) x = 0f;
            if (y == null) y = 0f;

            if (width == null || width <= 0) {
                throw new IllegalArgumentException(
                        "Width must be greater than 0"
                );
            }

            if (height == null || height <= 0) {
                throw new IllegalArgumentException(
                        "Height must be greater than 0"
                );
            }

            if (url == null || url.isBlank()) {
                throw new IllegalArgumentException(
                        "URL is required"
                );
            }

            if (!url.startsWith("http://")
                    && !url.startsWith("https://")) {
                throw new IllegalArgumentException(
                        "URL must start with http:// or https://"
                );
            }

            // ====================================================
            // FIND ORIGINAL PDF BELONGING TO THIS GUEST
            // ====================================================

            PdfFile originalPdf =
                    pdfRepository.findByIdAndGuestId(
                            pdfId,
                            guestId
                    ).orElseThrow(() ->
                            new IllegalArgumentException(
                                    "PDF not found for this guest"
                            )
                    );

            String originalObjectKey =
                    originalPdf.getFilePath();

            if (originalObjectKey == null
                    || originalObjectKey.isBlank()) {
                throw new IOException(
                        "Original PDF storage key is missing"
                );
            }

            // ====================================================
            // DOWNLOAD ORIGINAL PDF FROM BACKBLAZE
            // ====================================================

            inputFile =
                    storageService.downloadFile(
                            originalObjectKey
                    );

            if (!Files.exists(inputFile)) {
                throw new IOException(
                        "Unable to download original PDF"
                );
            }

            // ====================================================
            // OUTPUT FILE NAME
            // ====================================================

            String finalOutputFileName =
                    outputFileName;

            if (finalOutputFileName == null
                    || finalOutputFileName.isBlank()) {

                finalOutputFileName =
                        "linked-" + originalPdf.getFileName();
            }

            finalOutputFileName =
                    Path.of(finalOutputFileName)
                            .getFileName()
                            .toString();

            if (!finalOutputFileName
                    .toLowerCase()
                    .endsWith(".pdf")) {
                finalOutputFileName += ".pdf";
            }

            // ====================================================
            // CREATE TEMPORARY OUTPUT FILE
            // ====================================================

            outputFile =
                    Files.createTempFile(
                            "smartpdf-linked-",
                            ".pdf"
                    );

            // ====================================================
            // LOAD PDF
            // ====================================================

            try (PDDocument document =
                         Loader.loadPDF(inputFile.toFile())) {

                int totalPages =
                        document.getNumberOfPages();

                if (pageNumber > totalPages) {
                    throw new IllegalArgumentException(
                            "Page number " + pageNumber
                                    + " is invalid. PDF has "
                                    + totalPages + " pages."
                    );
                }

                PDPage page =
                        document.getPage(pageNumber - 1);

                // ================================================
                // CONVERT COORDINATES
                // ================================================

                PDRectangle mediaBox =
                        page.getMediaBox();

                float pageHeight =
                        mediaBox.getHeight();

                float pdfX = x;

                float pdfY =
                        pageHeight - y - height;

                // ================================================
                // CREATE CLICKABLE LINK
                // ================================================

                PDRectangle linkRectangle =
                        new PDRectangle(
                                pdfX,
                                pdfY,
                                width,
                                height
                        );

                PDAnnotationLink link =
                        new PDAnnotationLink();

                link.setRectangle(linkRectangle);

                PDActionURI action =
                        new PDActionURI();

                action.setURI(url.trim());

                link.setAction(action);

                // ================================================
                // LINK BORDER
                // ================================================

                PDBorderStyleDictionary border =
                        new PDBorderStyleDictionary();

                border.setWidth(0);

                link.setBorderStyle(border);

                link.setHighlightMode(
                        PDAnnotationLink.HIGHLIGHT_MODE_INVERT
                );

                List<PDAnnotation> annotations =
                        page.getAnnotations();

                annotations.add(link);

                page.setAnnotations(annotations);

                // ================================================
                // DRAW LINK TEXT
                // ================================================

                drawBlackLinkText(
                        document,
                        page,
                        pdfX,
                        pdfY,
                        width,
                        height,
                        url.trim()
                );

                // ================================================
                // SAVE MODIFIED PDF
                // ================================================

                document.save(outputFile.toFile());
            }

            // ====================================================
            // VERIFY OUTPUT
            // ====================================================

            if (!Files.exists(outputFile)
                    || Files.size(outputFile) == 0) {
                throw new IOException(
                        "Modified PDF was not created"
                );
            }

            // ====================================================
            // UPLOAD MODIFIED PDF TO BACKBLAZE
            // ====================================================

            uploadedObjectKey =
                    "linked/"
                            + System.currentTimeMillis()
                            + "_"
                            + finalOutputFileName;

            storageService.uploadPath(
                    outputFile,
                    uploadedObjectKey
            );

            // ====================================================
            // SAVE NEW PDF RECORD IN MYSQL
            // ====================================================

            PdfFile newPdf = new PdfFile();

            newPdf.setFileName(finalOutputFileName);

            newPdf.setFilePath(uploadedObjectKey);

            newPdf.setFileSize(
                    Files.size(outputFile)
            );

            newPdf.setGuestId(guestId);

            pdfRepository.save(newPdf);

            System.out.println(
                    "PDF LINK SUCCESSFULLY CREATED"
            );

            System.out.println(
                    "Backblaze key: " + uploadedObjectKey
            );

            return uploadedObjectKey;

        } catch (Exception e) {

            // Remove uploaded object if database saving fails
            // or another error occurs after the upload.

            if (uploadedObjectKey != null) {
                try {
                    storageService.deleteFile(
                            uploadedObjectKey
                    );
                } catch (Exception cleanupError) {
                    System.err.println(
                            "Could not clean up uploaded PDF: "
                                    + cleanupError.getMessage()
                    );
                }
            }

            throw e;

        } finally {

            // ====================================================
            // CLEAN TEMPORARY FILES
            // ====================================================

            if (inputFile != null) {
                Files.deleteIfExists(inputFile);
            }

            if (outputFile != null) {
                Files.deleteIfExists(outputFile);
            }
        }
    }

    // ============================================================
    // DRAW BLACK LINK TEXT
    // ============================================================

    private void drawBlackLinkText(
            PDDocument document,
            PDPage page,
            float x,
            float y,
            float width,
            float height,
            String url
    ) throws Exception {

        PDColor blackColor =
                new PDColor(
                        new float[]{0.0f, 0.0f, 0.0f},
                        PDDeviceRGB.INSTANCE
                );

        PDType1Font font =
                new PDType1Font(
                        Standard14Fonts.FontName.HELVETICA
                );

        float fontSize = 10f;

        float textWidth =
                font.getStringWidth(url)
                        / 1000f
                        * fontSize;

        while (textWidth > width - 10
                && fontSize > 5) {

            fontSize -= 0.5f;

            textWidth =
                    font.getStringWidth(url)
                            / 1000f
                            * fontSize;
        }

        try (PDPageContentStream contentStream =
                     new PDPageContentStream(
                             document,
                             page,
                             AppendMode.APPEND,
                             true,
                             true
                     )) {

            float textX = x + 5;

            float textY =
                    y + (height - fontSize) / 2;

            contentStream.beginText();

            contentStream.setNonStrokingColor(
                    blackColor
            );

            contentStream.setFont(
                    font,
                    fontSize
            );

            contentStream.newLineAtOffset(
                    textX,
                    textY
            );

            contentStream.showText(url);

            contentStream.endText();

            // Underline
            contentStream.setStrokingColor(
                    blackColor
            );

            contentStream.setLineWidth(0.8f);

            contentStream.moveTo(
                    textX,
                    textY - 2
            );

            contentStream.lineTo(
                    textX + textWidth,
                    textY - 2
            );

            contentStream.stroke();
        }
    }
}
