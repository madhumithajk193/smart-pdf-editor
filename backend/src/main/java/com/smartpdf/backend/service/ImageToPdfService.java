
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class ImageToPdfService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public ImageToPdfService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {
        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String convertImagesToPdf(
            MultipartFile[] images,
            String guestId,
            String outputFileName) throws IOException {

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest identity is missing.");
        }

        if (images == null || images.length == 0) {
            throw new IOException("Please select at least one image.");
        }

        String safeName = outputFileName == null
                ? ""
                : outputFileName.trim()
                    .replace("/", "_")
                    .replace("\\", "_")
                    .replaceAll("[^a-zA-Z0-9._-]", "_");

        if (safeName.isBlank()) {
            throw new IOException("Output filename is required.");
        }

        if (!safeName.toLowerCase().endsWith(".pdf")) {
            safeName += ".pdf";
        }

        if (safeName.equalsIgnoreCase(".pdf")) {
            throw new IOException("Invalid output filename.");
        }

        // Add a unique suffix to prevent filename collisions.
        int dotIndex = safeName.lastIndexOf(".");
        String uniqueFileName =
                safeName.substring(0, dotIndex) + "_"
                + UUID.randomUUID().toString().substring(0, 8)
                + ".pdf";

        String objectKey = "images-to-pdf/"
                + UUID.randomUUID() + "/" + uniqueFileName;

        Path outputPath = null;
        boolean uploaded = false;

        try {
            outputPath = Files.createTempFile(
                    "images-to-pdf-", ".pdf");

            try (PDDocument document = new PDDocument()) {

                for (MultipartFile image : images) {

                    if (image == null || image.isEmpty()) {
                        throw new IOException(
                                "One of the selected images is empty.");
                    }

                    String contentType = image.getContentType();

                    if (contentType == null ||
                            !(contentType.equalsIgnoreCase("image/png")
                            || contentType.equalsIgnoreCase("image/jpeg"))) {
                        throw new IOException(
                                "Only PNG and JPEG images are supported.");
                    }

                    PDPage page = new PDPage(PDRectangle.A4);
                    document.addPage(page);

                    PDImageXObject pdImage =
                            PDImageXObject.createFromByteArray(
                                    document,
                                    image.getBytes(),
                                    image.getOriginalFilename() != null
                                            ? image.getOriginalFilename()
                                            : "image");

                    float pageWidth =
                            page.getMediaBox().getWidth();

                    float pageHeight =
                            page.getMediaBox().getHeight();

                    float margin = 36f;
                    float availableWidth =
                            pageWidth - (2 * margin);

                    float availableHeight =
                            pageHeight - (2 * margin);

                    float imageWidth = pdImage.getWidth();
                    float imageHeight = pdImage.getHeight();

                    float scale = Math.min(
                            availableWidth / imageWidth,
                            availableHeight / imageHeight);

                    float drawWidth = imageWidth * scale;
                    float drawHeight = imageHeight * scale;

                    float x = (pageWidth - drawWidth) / 2;
                    float y = (pageHeight - drawHeight) / 2;

                    try (PDPageContentStream contentStream =
                                 new PDPageContentStream(
                                         document, page)) {

                        contentStream.drawImage(
                                pdImage,
                                x,
                                y,
                                drawWidth,
                                drawHeight);
                    }
                }

                document.save(outputPath.toFile());
            }

            long fileSize = Files.size(outputPath);

            if (fileSize <= 0) {
                throw new IOException("Generated PDF is empty.");
            }

            // Upload generated PDF to Backblaze B2.
            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // Save PDF record with guest ownership.
            PdfFile pdfFile = new PdfFile();
            pdfFile.setFileName(uniqueFileName);
            pdfFile.setFilePath(objectKey);
            pdfFile.setFileSize(fileSize);
            pdfFile.setGuestId(guestId);

            pdfRepository.save(pdfFile);

            return uniqueFileName;

        } catch (Exception e) {

            if (uploaded) {
                try {
                    storageService.deleteFile(objectKey);
                } catch (Exception cleanupError) {
                    e.addSuppressed(cleanupError);
                }
            }

            if (e instanceof IOException) {
                throw (IOException) e;
            }

            throw new IOException(
                    "Unable to convert images to PDF: "
                            + e.getMessage(), e);

        } finally {

            if (outputPath != null) {
                try {
                    Files.deleteIfExists(outputPath);
                } catch (IOException ignored) {
                }
            }
        }
    }
}
