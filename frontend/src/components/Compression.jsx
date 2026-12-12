
import { useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function Compression({ pdfList = [], onCompressionSuccess }) {

    const [selectedPdf, setSelectedPdf] = useState("");
    const [outputFileName, setOutputFileName] =
        useState("compressed.pdf");

    const [loading, setLoading] = useState(false);
    const [message, setMessage] = useState("");
    const [error, setError] = useState("");
    const [resultFileName, setResultFileName] = useState("");

    // ========================================================
    // COMPRESS PDF
    // ========================================================

    const compressPdf = async () => {

        setMessage("");
        setError("");
        setResultFileName("");

        if (!selectedPdf) {
            setError("Please select a PDF.");
            return;
        }

        let fileName = outputFileName.trim();

        if (!fileName) {
            setError("Please enter an output file name.");
            return;
        }

        if (!fileName.toLowerCase().endsWith(".pdf")) {
            fileName += ".pdf";
        }

        setLoading(true);

        try {

            const params = new URLSearchParams();

            params.append("outputFileName", fileName);

            const url =
                `${API_BASE_URL}/api/pdfs/compress/${encodeURIComponent(selectedPdf)}`;

            console.log("Compression request:", url);

            const response = await fetch(url, {
                method: "POST",
                credentials: "include",
                headers: {
                    "Content-Type": "application/x-www-form-urlencoded"
                },
                body: params.toString()
            });

            const responseText = await response.text();

            let result = null;

            try {
                result = JSON.parse(responseText);
            } catch {
                result = null;
            }

            if (!response.ok) {
                throw new Error(
                    result?.message ||
                    result?.error ||
                    responseText ||
                    `Compression failed. HTTP ${response.status}`
                );
            }

            const generatedFileName =
                result?.fileName || fileName;

            setResultFileName(generatedFileName);

            setMessage(
                result?.message || "PDF compressed successfully!"
            );

            if (onCompressionSuccess) {
                onCompressionSuccess();
            }

        } catch (err) {

            console.error("Compression error:", err);

            setError(
                err.message || "Error compressing PDF."
            );

        } finally {

            setLoading(false);
        }
    };

    // ========================================================
    // DOWNLOAD COMPRESSED PDF
    // ========================================================

    const downloadCompressedPdf = async () => {

        if (!resultFileName) return;

        try {

            setError("");

            const downloadUrl =
                `${API_BASE_URL}/api/pdfs/download-file/${encodeURIComponent(resultFileName)}`;

            const response = await fetch(downloadUrl, {
                method: "GET",
                credentials: "include"
            });

            if (!response.ok) {
                throw new Error(
                    `Download failed. HTTP ${response.status}`
                );
            }

            const blob = await response.blob();

            const blobUrl = URL.createObjectURL(blob);

            const link = document.createElement("a");

            link.href = blobUrl;
            link.download = resultFileName;

            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);

            URL.revokeObjectURL(blobUrl);

        } catch (err) {

            console.error("Compression download error:", err);

            setError(
                err.message || "Unable to download compressed PDF."
            );
        }
    };

    // ========================================================
    // RENDER
    // ========================================================

    return (

        <div className="featureContainer">

            <div className="featureHeader">

                <h1>🗜️ Compress PDF</h1>

                <p>
                    Reduce the size of your PDF document.
                </p>

            </div>

            {/* SELECT PDF */}

            <div className="formGroup">

                <label>📄 Select PDF</label>

                <select
                    value={selectedPdf}
                    onChange={(e) => {
                        setSelectedPdf(e.target.value);
                        setMessage("");
                        setError("");
                        setResultFileName("");
                    }}
                    disabled={loading}
                >

                    <option value="">
                        -- Select a PDF --
                    </option>

                    {pdfList.map((pdf) => (

                        <option
                            key={pdf.id}
                            value={pdf.id}
                        >
                            {pdf.fileName}
                        </option>

                    ))}

                </select>

            </div>

            {/* OUTPUT FILE NAME */}

            <div className="formGroup">

                <label>💾 Output File Name</label>

                <input
                    type="text"
                    value={outputFileName}
                    onChange={(e) =>
                        setOutputFileName(e.target.value)
                    }
                    placeholder="compressed.pdf"
                    disabled={loading}
                />

            </div>

            {/* COMPRESS BUTTON */}

            <button
                type="button"
                className="primaryButton"
                onClick={compressPdf}
                disabled={loading || !selectedPdf}
            >

                {loading
                    ? "⏳ Compressing..."
                    : "🗜️ Compress PDF"
                }

            </button>

            {/* SUCCESS */}

            {message && (

                <div
                    className="successMessage"
                    style={{ marginTop: "15px" }}
                >

                    ✅ {message}

                    {resultFileName && (

                        <div style={{ marginTop: "15px" }}>

                            <button
                                type="button"
                                className="downloadButton"
                                onClick={downloadCompressedPdf}
                            >
                                ⬇️ Download Compressed PDF
                            </button>

                            <p className="resultFileName">
                                📄 {resultFileName}
                            </p>

                        </div>

                    )}

                </div>

            )}

            {/* ERROR */}

            {error && (

                <div
                    className="errorMessage"
                    style={{ marginTop: "15px" }}
                >
                    ❌ {error}
                </div>

            )}

        </div>
    );
}

export default Compression;
