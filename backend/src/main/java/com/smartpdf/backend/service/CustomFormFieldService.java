
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.CustomFormField;
import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.CustomFormFieldRepository;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

@Service
public class CustomFormFieldService {

    private final CustomFormFieldRepository fieldRepository;
    private final PdfRepository pdfRepository;
    private final BackblazeStorageService storageService;

    public CustomFormFieldService(
            CustomFormFieldRepository fieldRepository,
            PdfRepository pdfRepository,
            BackblazeStorageService storageService
    ) {
        this.fieldRepository = fieldRepository;
        this.pdfRepository = pdfRepository;
        this.storageService = storageService;
    }

    // =========================================================
    // FIND PDF BELONGING TO GUEST
    // =========================================================

    private PdfFile getGuestPdf(Long pdfId, String guestId) {

        if (pdfId == null) {
            throw new IllegalArgumentException("PDF ID is required");
        }

        if (guestId == null || guestId.isBlank()) {
            throw new IllegalArgumentException("Guest ID is required");
        }

        return pdfRepository.findByIdAndGuestId(pdfId, guestId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "PDF not found or access denied"
                        )
                );
    }

    // =========================================================
    // VERIFY FORM FIELD OWNERSHIP
    // =========================================================

    private CustomFormField getGuestField(
            Long fieldId,
            String guestId
    ) {

        if (fieldId == null) {
            throw new IllegalArgumentException(
                    "Form field ID is required"
            );
        }

        if (guestId == null || guestId.isBlank()) {
            throw new IllegalArgumentException(
                    "Guest ID is required"
            );
        }

        CustomFormField field = fieldRepository.findById(fieldId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Form field not found: " + fieldId
                        )
                );

        PdfFile pdfFile = field.getPdfFile();

        if (pdfFile == null ||
                !Objects.equals(pdfFile.getGuestId(), guestId)) {

            throw new IllegalArgumentException(
                    "Form field not found or access denied"
            );
        }

        return field;
    }

    // =========================================================
    // CREATE FORM FIELD
    // =========================================================

    public CustomFormField createField(
            Long pdfId,
            String guestId,
            String fieldName,
            String fieldType,
            Integer pageNumber,
            Float x,
            Float y,
            Float width,
            Float height
    ) throws IOException {

        PdfFile pdfFile = getGuestPdf(pdfId, guestId);

        if (fieldName == null || fieldName.isBlank()) {
            throw new IllegalArgumentException(
                    "Field name cannot be empty"
            );
        }

        if (fieldType == null || fieldType.isBlank()) {
            throw new IllegalArgumentException(
                    "Field type cannot be empty"
            );
        }

        fieldType = fieldType.trim().toUpperCase();

        if (!fieldType.equals("TEXT") &&
                !fieldType.equals("CHECKBOX")) {

            throw new IllegalArgumentException(
                    "Field type must be TEXT or CHECKBOX"
            );
        }

        if (pageNumber == null || pageNumber < 1) {
            throw new IllegalArgumentException(
                    "Page number must be greater than 0"
            );
        }

        if (x == null || y == null ||
                width == null || height == null) {

            throw new IllegalArgumentException(
                    "Field position and size are required"
            );
        }

        if (x < 0 || y < 0 || width <= 0 || height <= 0) {
            throw new IllegalArgumentException(
                    "Invalid field position or dimensions"
            );
        }

        // Download original PDF from Backblaze B2.
        Path inputPath = null;

        try {
            inputPath = storageService.downloadFile(
                    pdfFile.getFilePath()
            );

            // Verify the PDF and requested page number.
            try (PDDocument document =
                         Loader.loadPDF(inputPath.toFile())) {

                if (pageNumber > document.getNumberOfPages()) {
                    throw new IllegalArgumentException(
                            "Page number exceeds the PDF page count"
                    );
                }
            }

        } finally {
            if (inputPath != null) {
                Files.deleteIfExists(inputPath);
            }
        }

        // Create and save form field.
        CustomFormField field = new CustomFormField();

        field.setPdfFile(pdfFile);
        field.setFieldName(fieldName.trim());
        field.setFieldType(fieldType);
        field.setPageNumber(pageNumber);
        field.setX(x);
        field.setY(y);
        field.setWidth(width);
        field.setHeight(height);

        if (fieldType.equals("CHECKBOX")) {
            field.setFieldValue("false");
        } else {
            field.setFieldValue("");
        }

        return fieldRepository.save(field);
    }

    // =========================================================
    // GET ALL FIELDS FOR PDF
    // =========================================================

    public List<CustomFormField> getFields(
            Long pdfId,
            String guestId
    ) {

        getGuestPdf(pdfId, guestId);

        return fieldRepository.findByPdfFileId(pdfId);
    }

    // =========================================================
    // GET FIELD BY ID
    // =========================================================

    public CustomFormField getField(
            Long fieldId,
            String guestId
    ) {

        return getGuestField(fieldId, guestId);
    }

    // =========================================================
    // DELETE FIELD
    // =========================================================

    public void deleteField(
            Long fieldId,
            String guestId
    ) {

        CustomFormField field = getGuestField(fieldId, guestId);

        fieldRepository.delete(field);
    }

    // =========================================================
    // DELETE ALL FIELDS FOR PDF
    // =========================================================

    public void deleteFieldsForPdf(
            Long pdfId,
            String guestId
    ) {

        getGuestPdf(pdfId, guestId);

        fieldRepository.deleteByPdfFileId(pdfId);
    }
}
