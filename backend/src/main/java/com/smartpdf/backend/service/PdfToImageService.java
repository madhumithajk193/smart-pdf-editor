
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;

import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class PdfToImageService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfToImageService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {
        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    public String convertPdfToImages(
            Long id,
            String guestId,
            String outputFolder) throws IOException {

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest identity is missing.");
        }

        PdfFile originalPdf = pdfRepository
                .findByIdAndGuestId(id, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found or access denied."));

        String folderName = outputFolder == null
                ? "pdf_images"
                : outputFolder.trim()
                    .replace("/", "_")
                    .replace("\\", "_")
                    .replaceAll("[^a-zA-Z0-9_-]", "_");

        if (folderName.isBlank()) {
            folderName = "pdf_images";
        }

        String zipFileName = folderName + "_" +
                UUID.randomUUID() + ".zip";

        String objectKey = "pdf-images/" +
                UUID.randomUUID() + "/" + zipFileName;

        Path inputPath = null;
        Path imageDirectory = null;
        Path zipPath = null;
        boolean uploaded = false;

        try {
            // Download the original PDF from Backblaze B2.
            inputPath = storageService.downloadFile(
                    originalPdf.getFilePath());

            if (inputPath == null || !Files.exists(inputPath)) {
                throw new IOException(
                        "Unable to download the source PDF.");
            }

            imageDirectory = Files.createTempDirectory(
                    "pdf-images-");

            zipPath = Files.createTempFile(
                    "pdf-images-", ".zip");

            // Convert each PDF page into a PNG.
            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                PDFRenderer renderer = new PDFRenderer(document);

                for (int i = 0;
                     i < document.getNumberOfPages();
                     i++) {

                    BufferedImage image =
                            renderer.renderImageWithDPI(i, 300);

                    Path imagePath = imageDirectory.resolve(
                            "page_" + (i + 1) + ".png");

                    ImageIO.write(
                            image,
                            "PNG",
                            imagePath.toFile());
                }
            }

            // Package the PNG files into a ZIP archive.
            try (ZipOutputStream zipOutput =
                         new ZipOutputStream(
                                 Files.newOutputStream(zipPath))) {

                try (var files = Files.list(imageDirectory)) {
                    for (Path imagePath :
                            files.filter(Files::isRegularFile)
                                    .toList()) {

                        ZipEntry entry = new ZipEntry(
                                imagePath.getFileName().toString());

                        zipOutput.putNextEntry(entry);
                        Files.copy(imagePath, zipOutput);
                        zipOutput.closeEntry();
                    }
                }
            }

            long zipSize = Files.size(zipPath);

            if (zipSize <= 0) {
                throw new IOException(
                        "Generated ZIP file is empty.");
            }

            // Upload the ZIP to Backblaze B2.
            storageService.uploadPath(zipPath, objectKey);
            uploaded = true;

            // Save guest ownership for secure downloading.
            PdfFile zipRecord = new PdfFile();
            zipRecord.setFileName(zipFileName);
            zipRecord.setFilePath(objectKey);
            zipRecord.setFileSize(zipSize);
            zipRecord.setGuestId(guestId);

            pdfRepository.save(zipRecord);

            return zipFileName;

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
                    "PDF to image conversion failed: "
                            + e.getMessage(), e);

        } finally {

            if (inputPath != null) {
                try {
                    Files.deleteIfExists(inputPath);
                } catch (IOException ignored) {
                }
            }

            if (zipPath != null) {
                try {
                    Files.deleteIfExists(zipPath);
                } catch (IOException ignored) {
                }
            }

            if (imageDirectory != null) {
                try (var files = Files.list(imageDirectory)) {
                    files.forEach(file -> {
                        try {
                            Files.deleteIfExists(file);
                        } catch (IOException ignored) {
                        }
                    });
                } catch (IOException ignored) {
                }

                try {
                    Files.deleteIfExists(imageDirectory);
                } catch (IOException ignored) {
                }
            }
        }
    }
}
