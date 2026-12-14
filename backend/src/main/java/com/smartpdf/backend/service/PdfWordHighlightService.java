
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class PdfWordHighlightService {

    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public PdfWordHighlightService(
            PdfRepository pdfRepository,
            BackblazeStorageService storageService) {

        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    // ============================================================
    // MAIN METHOD - B2 + GUEST SUPPORT
    // ============================================================

    public String highlightWord(
            Long pdfId,
            String guestId,
            String word,
            String outputFileName
    ) throws IOException {

        if (pdfId == null) {
            throw new IOException("PDF ID is required.");
        }

        if (guestId == null || guestId.isBlank()) {
            throw new IOException("Guest session not found.");
        }

        if (word == null || word.trim().isEmpty()) {
            throw new IOException("Please enter a word or text to highlight.");
        }

        // --------------------------------------------------------
        // FIND PDF USING GUEST ID
        // --------------------------------------------------------

        PdfFile pdfFile = pdfRepository
                .findByIdAndGuestId(pdfId, guestId)
                .orElseThrow(() ->
                        new IOException("PDF not found or access denied.")
                );

        // --------------------------------------------------------
        // PREPARE OUTPUT FILENAME
        // --------------------------------------------------------

        if (outputFileName == null || outputFileName.trim().isEmpty()) {
            outputFileName = "highlighted.pdf";
        }

        String safeFileName = outputFileName.trim()
                .replaceAll("[\\\\/:*?\"<>|]", "_");

        if (!safeFileName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            safeFileName += ".pdf";
        }

        String baseName = safeFileName.substring(
                0, safeFileName.length() - 4
        );

        String uniqueFileName =
                baseName + "-" + UUID.randomUUID() + ".pdf";

        // --------------------------------------------------------
        // TEMPORARY FILES AND B2 OBJECT KEY
        // --------------------------------------------------------

        Path inputPath = null;
        Path outputPath = null;

        String objectKey =
                "word-highlighted-pdfs/" +
                UUID.randomUUID() + "/" +
                uniqueFileName;

        boolean uploaded = false;

        try {

            // ----------------------------------------------------
            // DOWNLOAD ORIGINAL PDF FROM BACKBLAZE B2
            // ----------------------------------------------------

            inputPath = storageService.downloadFile(
                    pdfFile.getFilePath()
            );

            if (inputPath == null || !Files.exists(inputPath)) {
                throw new IOException(
                        "Unable to download original PDF from storage."
                );
            }

            // ----------------------------------------------------
            // CREATE TEMPORARY OUTPUT FILE
            // ----------------------------------------------------

            outputPath = Files.createTempFile(
                    "word-highlighted-",
                    ".pdf"
            );

            // ----------------------------------------------------
            // NORMALIZE SEARCH WORD
            // ----------------------------------------------------

            String searchWord = normalizeForSearch(word);

            if (searchWord.isEmpty()) {
                throw new IOException("Search word is empty.");
            }

            // ----------------------------------------------------
            // LOAD AND PROCESS PDF
            // ----------------------------------------------------

            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                for (int pageIndex = 0;
                     pageIndex < document.getNumberOfPages();
                     pageIndex++) {

                    PDPage page = document.getPage(pageIndex);

                    PositionExtractor extractor =
                            new PositionExtractor();

                    extractor.setStartPage(pageIndex + 1);
                    extractor.setEndPage(pageIndex + 1);
                    extractor.setSortByPosition(true);

                    extractor.getText(document);

                    List<TextPosition> positions =
                            extractor.getPositions();

                    if (positions.isEmpty()) {
                        continue;
                    }

                    List<TextMatch> matches =
                            findMatches(positions, searchWord);

                    for (TextMatch match : matches) {
                        addUnderline(document, page, match);
                    }
                }

                document.save(outputPath.toFile());
            }

            // ----------------------------------------------------
            // VERIFY OUTPUT
            // ----------------------------------------------------

            if (!Files.exists(outputPath) ||
                    Files.size(outputPath) == 0) {

                throw new IOException(
                        "Highlighted PDF was not created."
                );
            }

            // ----------------------------------------------------
            // UPLOAD RESULT TO BACKBLAZE B2
            // ----------------------------------------------------

            storageService.uploadPath(outputPath, objectKey);
            uploaded = true;

            // ----------------------------------------------------
            // SAVE NEW PDF RECORD
            // ----------------------------------------------------

            PdfFile highlightedPdf = new PdfFile();

            highlightedPdf.setFileName(uniqueFileName);
            highlightedPdf.setFilePath(objectKey);
            highlightedPdf.setFileSize(Files.size(outputPath));
            highlightedPdf.setGuestId(guestId);

            pdfRepository.save(highlightedPdf);

            return uniqueFileName;

        } catch (Exception e) {

            // Remove uploaded object if database save fails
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
                    "Error highlighting word: " + e.getMessage(), e
            );

        } finally {

            // Clean temporary files
            if (inputPath != null) {
                try {
                    Files.deleteIfExists(inputPath);
                } catch (IOException ignored) {
                }
            }

            if (outputPath != null) {
                try {
                    Files.deleteIfExists(outputPath);
                } catch (IOException ignored) {
                }
            }
        }
    }

    // ============================================================
    // FIND MATCHES
    // ============================================================

    private List<TextMatch> findMatches(
            List<TextPosition> positions,
            String searchWord) {

        List<TextMatch> matches = new ArrayList<>();

        StringBuilder searchableText = new StringBuilder();
        List<TextPosition> characterPositions = new ArrayList<>();

        for (TextPosition position : positions) {

            String unicode = position.getUnicode();

            if (unicode == null || unicode.isEmpty()) {
                continue;
            }

            for (int i = 0; i < unicode.length(); i++) {

                char c = unicode.charAt(i);

                if (Character.isWhitespace(c)) {
                    continue;
                }

                searchableText.append(
                        Character.toLowerCase(c)
                );

                characterPositions.add(position);
            }
        }

        String pdfText = searchableText.toString();

        int fromIndex = 0;

        while (fromIndex < pdfText.length()) {

            int foundIndex = pdfText.indexOf(
                    searchWord, fromIndex
            );

            if (foundIndex == -1) {
                break;
            }

            int endIndex = foundIndex + searchWord.length();

            List<TextPosition> matchedPositions = new ArrayList<>();

            for (int i = foundIndex; i < endIndex; i++) {

                if (i < characterPositions.size()) {
                    matchedPositions.add(characterPositions.get(i));
                }
            }

            TextMatch match = createTextMatch(matchedPositions);

            if (match != null) {
                matches.add(match);
            }

            fromIndex = foundIndex +
                    Math.max(searchWord.length(), 1);
        }

        return matches;
    }

    // ============================================================
    // CREATE MATCH
    // ============================================================

    private TextMatch createTextMatch(
            List<TextPosition> positions) {

        if (positions == null || positions.isEmpty()) {
            return null;
        }

        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;

        for (TextPosition position : positions) {

            float x = position.getXDirAdj();
            float y = position.getYDirAdj();
            float width = position.getWidthDirAdj();
            float height = position.getHeightDir();

            minX = Math.min(minX, x);
            minY = Math.min(minY, y);

            maxX = Math.max(maxX, x + width);
            maxY = Math.max(maxY, y + height);
        }

        float width = maxX - minX;
        float height = maxY - minY;

        if (width <= 0 || height <= 0) {
            return null;
        }

        return new TextMatch(minX, minY, width, height);
    }

    // ============================================================
    // DRAW UNDERLINE
    // ============================================================

    private void addUnderline(
            PDDocument document,
            PDPage page,
            TextMatch match) throws IOException {

        float pageHeight = page.getMediaBox().getHeight();

        float textBottom =
                pageHeight - match.y - match.height;

        float underlineY = textBottom + 1.0f;

        float startX = match.x;
        float endX = match.x + match.width;

        try (PDPageContentStream contentStream =
                     new PDPageContentStream(
                             document,
                             page,
                             PDPageContentStream.AppendMode.APPEND,
                             true,
                             true)) {

            contentStream.setStrokingColor(0, 0, 0);
            contentStream.setLineWidth(1.2f);

            contentStream.moveTo(startX, underlineY);
            contentStream.lineTo(endX, underlineY);
            contentStream.stroke();
        }
    }

    // ============================================================
    // SEARCH NORMALIZATION
    // ============================================================

    private String normalizeForSearch(String text) {

        if (text == null) {
            return "";
        }

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {

            char c = text.charAt(i);

            if (Character.isWhitespace(c)) {
                continue;
            }

            result.append(Character.toLowerCase(c));
        }

        return result.toString();
    }

    // ============================================================
    // TEXT POSITION EXTRACTOR
    // ============================================================

    private static class PositionExtractor
            extends PDFTextStripper {

        private final List<TextPosition> positions =
                new ArrayList<>();

        public PositionExtractor() throws IOException {
            super();
            setSortByPosition(true);
        }

        @Override
        protected void writeString(
                String text,
                List<TextPosition> textPositions)
                throws IOException {

            if (textPositions != null) {
                positions.addAll(textPositions);
            }

            super.writeString(text, textPositions);
        }

        public List<TextPosition> getPositions() {
            return positions;
        }
    }

    // ============================================================
    // TEXT MATCH
    // ============================================================

    private static class TextMatch {

        private final float x;
        private final float y;
        private final float width;
        private final float height;

        public TextMatch(
                float x,
                float y,
                float width,
                float height) {

            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }
}
