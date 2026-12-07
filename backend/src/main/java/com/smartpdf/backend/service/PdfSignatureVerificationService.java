
package com.smartpdf.backend.service;

import com.smartpdf.backend.entity.PdfFile;
import com.smartpdf.backend.repository.PdfRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PdfSignatureVerificationService {

    @Autowired
    private PdfRepository pdfRepository;

    @Autowired
    private BackblazeStorageService storageService;

    // ============================================================
    // VERIFY PDF DIGITAL SIGNATURE
    // ============================================================

    public Map<String, Object> verifySignature(Long pdfId)
            throws Exception {

        Path tempFile = null;

        try {

            // FIND PDF IN DATABASE

            PdfFile pdfFile = pdfRepository.findById(pdfId)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "PDF not found with ID: " + pdfId
                            )
                    );

            String objectKey = pdfFile.getFilePath();

            if (objectKey == null || objectKey.isBlank()) {
                throw new IOException(
                        "PDF storage path is missing."
                );
            }

            System.out.println("========== SIGNATURE VERIFICATION START ==========");
            System.out.println("PDF ID: " + pdfId);
            System.out.println("File name: " + pdfFile.getFileName());
            System.out.println("Backblaze object key: " + objectKey);

            // DOWNLOAD PDF FROM BACKBLAZE

            tempFile = storageService.downloadFile(objectKey);

            if (tempFile == null || !Files.exists(tempFile)) {
                throw new IOException(
                        "Unable to download PDF from Backblaze."
                );
            }

            System.out.println(
                    "PDF DOWNLOADED SUCCESSFULLY: " + tempFile
            );

            // PREPARE RESULT

            Map<String, Object> result = new HashMap<>();

            result.put("success", true);
            result.put("pdfId", pdfId);
            result.put("fileName", pdfFile.getFileName());

            // LOAD PDF USING PDFBOX

            try (PDDocument document = Loader.loadPDF(tempFile.toFile())) {

                List<PDSignature> signatures =
                        document.getSignatureDictionaries();

                // NO SIGNATURE FOUND

                if (signatures == null || signatures.isEmpty()) {

                    result.put("signed", false);
                    result.put("signatureCount", 0);

                    result.put(
                            "message",
                            "No digital signature found in this PDF."
                    );

                    result.put("signatures", new ArrayList<>());

                    result.put(
                            "verificationNote",
                            "This PDF does not contain a detectable digital signature."
                    );

                    System.out.println(
                            "SIGNATURE VERIFICATION COMPLETE: NO SIGNATURE"
                    );

                    return result;
                }

                // SIGNATURE FOUND

                result.put("signed", true);
                result.put("signatureCount", signatures.size());

                result.put(
                        "message",
                        "Digital signature found."
                );

                List<Map<String, Object>> signatureList =
                        new ArrayList<>();

                // PROCESS EACH SIGNATURE

                for (PDSignature signature : signatures) {

                    Map<String, Object> signatureInfo =
                            new HashMap<>();

                    signatureInfo.put(
                            "name",
                            getValue(signature.getName())
                    );

                    signatureInfo.put(
                            "location",
                            getValue(signature.getLocation())
                    );

                    signatureInfo.put(
                            "reason",
                            getValue(signature.getReason())
                    );

                    signatureInfo.put(
                            "contactInfo",
                            getValue(signature.getContactInfo())
                    );

                    signatureInfo.put(
                            "subFilter",
                            getValue(signature.getSubFilter())
                    );

                    // SIGNATURE DATE

                    if (signature.getSignDate() != null) {

                        SimpleDateFormat dateFormat =
                                new SimpleDateFormat(
                                        "yyyy-MM-dd HH:mm:ss"
                                );

                        signatureInfo.put(
                                "signDate",
                                dateFormat.format(
                                        signature.getSignDate().getTime()
                                )
                        );

                    } else {

                        signatureInfo.put(
                                "signDate",
                                "Not provided"
                        );
                    }

                    signatureInfo.put(
                            "status",
                            "Signature present"
                    );

                    signatureInfo.put(
                            "cryptographicVerification",
                            "Not verified"
                    );

                    signatureList.add(signatureInfo);
                }

                result.put("signatures", signatureList);

                result.put(
                        "verificationNote",
                        "A digital signature was detected. "
                                + "Cryptographic certificate validation "
                                + "has not yet been performed."
                );
            }

            System.out.println(
                    "SIGNATURE VERIFICATION COMPLETED SUCCESSFULLY"
            );

            return result;

        } catch (Exception e) {

            System.err.println(
                    "SIGNATURE VERIFICATION FAILED"
            );

            e.printStackTrace();

            throw e;

        } finally {

            // DELETE TEMPORARY DOWNLOADED PDF

            if (tempFile != null) {

                try {

                    Files.deleteIfExists(tempFile);

                    System.out.println(
                            "Temporary PDF deleted."
                    );

                } catch (IOException e) {

                    System.err.println(
                            "Could not delete temporary PDF: "
                                    + e.getMessage()
                    );
                }
            }
        }
    }

    // ============================================================
    // HANDLE EMPTY SIGNATURE INFORMATION
    // ============================================================

    private String getValue(String value) {

        if (value == null || value.trim().isEmpty()) {
            return "Not provided";
        }

        return value;
    }
}
