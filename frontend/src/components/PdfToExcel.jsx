
import React, { useEffect, useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "") + "/api/pdfs";

export default function PdfToExcel() {

    const [pdfs, setPdfs] = useState([]);
    const [selectedPdfId, setSelectedPdfId] = useState("");
    const [selectedFileName, setSelectedFileName] = useState("");
    const [loading, setLoading] = useState(false);
    const [loadingPdfs, setLoadingPdfs] = useState(true);
    const [message, setMessage] = useState("");

    useEffect(() => {
        loadPdfs();
    }, []);

    const loadPdfs = async () => {

        setLoadingPdfs(true);
        setMessage("");

        try {

            const response = await fetch(API_BASE_URL, {
                method: "GET",
                credentials: "include"
            });

            if (!response.ok) {
                throw new Error("Failed to load PDF files.");
            }

            const data = await response.json();

            if (!Array.isArray(data)) {
                throw new Error("Invalid PDF list received from server.");
            }

            setPdfs(data);

            if (data.length > 0) {

                setSelectedPdfId(String(data[0].id));
                setSelectedFileName(data[0].fileName);

            } else {

                setSelectedPdfId("");
                setSelectedFileName("");
            }

        } catch (error) {

            console.error("Error loading PDFs:", error);
            setMessage(error.message || "Failed to load PDF files.");

        } finally {

            setLoadingPdfs(false);
        }
    };

    const handlePdfChange = (event) => {

        const id = event.target.value;

        setSelectedPdfId(id);

        const selectedPdf = pdfs.find(
            (pdf) => String(pdf.id) === String(id)
        );

        if (selectedPdf) {
            setSelectedFileName(selectedPdf.fileName);
        } else {
            setSelectedFileName("");
        }
    };

    const handleConvert = async () => {

        if (!selectedPdfId) {
            setMessage("Please select a PDF file.");
            return;
        }

        setLoading(true);
        setMessage("");

        try {

            const baseName = selectedFileName
                .replace(/\.pdf$/i, "");

            const outputFileName = baseName + ".xlsx";

            // 1. Request PDF-to-Excel conversion.
            const response = await fetch(
                `${API_BASE_URL}/pdf-to-excel/${selectedPdfId}?outputFileName=${encodeURIComponent(outputFileName)}`,
                {
                    method: "POST",
                    credentials: "include"
                }
            );

            if (!response.ok) {

                const errorText = await response.text();

                throw new Error(
                    errorText || "PDF to Excel conversion failed."
                );
            }

            // 2. Read the JSON response.
            const result = await response.json();

            if (!result.fileName) {
                throw new Error("The server did not return an Excel filename.");
            }

            // 3. Download the generated Excel file from B2 through the backend.
            const downloadResponse = await fetch(
                `${API_BASE_URL}/download-file/${encodeURIComponent(result.fileName)}`,
                {
                    method: "GET",
                    credentials: "include"
                }
            );

            if (!downloadResponse.ok) {

                const errorText = await downloadResponse.text();

                throw new Error(
                    errorText || "Excel file download failed."
                );
            }

            const blob = await downloadResponse.blob();

            if (!blob || blob.size === 0) {
                throw new Error("The generated Excel file is empty.");
            }

            // 4. Trigger the browser download.
            const downloadUrl = window.URL.createObjectURL(blob);

            const link = document.createElement("a");

            link.href = downloadUrl;
            link.download = result.fileName;

            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);

            window.setTimeout(() => {
                window.URL.revokeObjectURL(downloadUrl);
            }, 1000);

            setMessage(
                `Excel file downloaded successfully: ${result.fileName}`
            );

        } catch (error) {

            console.error("PDF TO EXCEL ERROR:", error);

            setMessage(
                error.message || "PDF to Excel conversion failed."
            );

        } finally {

            setLoading(false);
        }
    };

    return (
        <div
            style={{
                width: "100%",
                maxWidth: "460px",
                margin: "0 auto",
                padding: "20px",
                borderRadius: "20px",
                border: "1px solid rgba(255,255,255,0.15)",
                background: "#111a30",
                color: "white",
            }}
        >

            <div
                style={{
                    textAlign: "center",
                    fontSize: "48px",
                    marginBottom: "5px",
                }}
            >
                📊
            </div>

            <h2 style={{ textAlign: "center", margin: "0" }}>
                PDF to Excel
            </h2>

            <p
                style={{
                    textAlign: "center",
                    color: "#d0d7e8",
                    marginBottom: "30px",
                }}
            >
                Convert PDF tables into an Excel spreadsheet.
            </p>

            <label
                style={{
                    display: "block",
                    fontWeight: "600",
                    marginBottom: "10px",
                }}
            >
                Select a PDF file
            </label>

            <select
                value={selectedPdfId}
                onChange={handlePdfChange}
                disabled={loading || loadingPdfs || pdfs.length === 0}
                style={{
                    width: "100%",
                    padding: "14px",
                    borderRadius: "10px",
                    border: "1px solid #52617a",
                    background: "#18243b",
                    color: "white",
                    fontSize: "15px",
                    marginBottom: "20px",
                }}
            >
                {loadingPdfs ? (
                    <option value="">Loading PDF files...</option>
                ) : pdfs.length === 0 ? (
                    <option value="">No PDF files available</option>
                ) : (
                    pdfs.map((pdf) => (
                        <option key={pdf.id} value={pdf.id}>
                            {pdf.fileName}
                        </option>
                    ))
                )}
            </select>

            {selectedFileName && (
                <div
                    style={{
                        background: "#172a4f",
                        padding: "14px",
                        borderRadius: "10px",
                        marginBottom: "20px",
                    }}
                >
                    Selected file: <strong>{selectedFileName}</strong>
                </div>
            )}

            <button
                onClick={handleConvert}
                disabled={loading || loadingPdfs || !selectedPdfId}
                style={{
                    width: "100%",
                    padding: "14px",
                    border: "none",
                    borderRadius: "10px",
                    background: loading ? "#52617a" : "#2864e8",
                    color: "white",
                    fontSize: "16px",
                    fontWeight: "600",
                    cursor:
                        loading || loadingPdfs || !selectedPdfId
                            ? "not-allowed"
                            : "pointer",
                }}
            >
                {loading
                    ? "⏳ Converting..."
                    : "📊 Convert to Excel"}
            </button>

            {message && (
                <div
                    style={{
                        marginTop: "20px",
                        padding: "14px",
                        borderRadius: "10px",
                        background:
                            message.toLowerCase().includes("successfully")
                                ? "#123c2b"
                                : "#431c32",
                        color: "white",
                        overflowWrap: "anywhere",
                    }}
                >
                    {message}
                </div>
            )}

        </div>
    );
}
