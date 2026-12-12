
import { useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function PdfToImage({
    pdfList = [],
    onConversionSuccess
}) {
    const [selectedPdf, setSelectedPdf] = useState("");
    const [outputFolder, setOutputFolder] =
        useState("pdf_images");

    const [loading, setLoading] = useState(false);
    const [downloading, setDownloading] = useState(false);
    const [message, setMessage] = useState("");
    const [error, setError] = useState("");
    const [resultFileName, setResultFileName] =
        useState("");

    const convertPdfToImages = async () => {
        setMessage("");
        setError("");
        setResultFileName("");

        if (!selectedPdf) {
            setError("Please select a PDF.");
            return;
        }

        if (!outputFolder.trim()) {
            setError("Please enter an output folder name.");
            return;
        }

        setLoading(true);

        try {
            const formData = new URLSearchParams();
            formData.append("outputFolder", outputFolder.trim());

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/pdf-to-images/${selectedPdf}`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type":
                            "application/x-www-form-urlencoded"
                    },
                    credentials: "include",
                    body: formData
                }
            );

            const result = await response.json();

            if (!response.ok) {
                throw new Error(
                    result.message || "Conversion failed."
                );
            }

            setMessage(
                result.message || "Conversion completed successfully."
            );

            setResultFileName(result.fileName);

            if (onConversionSuccess) {
                onConversionSuccess();
            }

        } catch (err) {
            console.error("PDF to image error:", err);
            setError(
                err.message || "Error converting PDF to images."
            );
        } finally {
            setLoading(false);
        }
    };

    const downloadImages = async () => {
        if (!resultFileName) return;

        setDownloading(true);
        setError("");

        try {
            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/download-images/${encodeURIComponent(resultFileName)}`,
                {
                    method: "GET",
                    credentials: "include"
                }
            );

            if (!response.ok) {
                const errorText = await response.text();
                throw new Error(
                    errorText || "Unable to download ZIP file."
                );
            }

            const blob = await response.blob();
            const downloadUrl = window.URL.createObjectURL(blob);

            const link = document.createElement("a");
            link.href = downloadUrl;
            link.download = resultFileName;

            document.body.appendChild(link);
            link.click();
            link.remove();

            window.URL.revokeObjectURL(downloadUrl);

        } catch (err) {
            console.error("ZIP download error:", err);
            setError(
                err.message || "Unable to download images."
            );
        } finally {
            setDownloading(false);
        }
    };

    return (
        <div className="featureContainer">

            <div className="featureHeader">
                <h1>🖼️ PDF to Images</h1>
                <p>Convert PDF pages into PNG images.</p>
            </div>

            <div className="formGroup">
                <label>📄 Select PDF</label>

                <select
                    value={selectedPdf}
                    onChange={(e) =>
                        setSelectedPdf(e.target.value)
                    }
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

            <div className="formGroup">
                <label>📁 Output Folder Name</label>

                <input
                    type="text"
                    value={outputFolder}
                    onChange={(e) =>
                        setOutputFolder(e.target.value)
                    }
                    placeholder="pdf_images"
                />
            </div>

            <button
                className="primaryButton"
                onClick={convertPdfToImages}
                disabled={loading || downloading}
            >
                {loading
                    ? "🖼️ Converting..."
                    : "🖼️ Convert PDF to Images"}
            </button>

            {message && (
                <div className="successMessage">
                    ✅ {message}

                    {resultFileName && (
                        <div style={{ marginTop: "15px" }}>
                            <button
                                className="downloadButton"
                                onClick={downloadImages}
                                disabled={downloading}
                            >
                                {downloading
                                    ? "Preparing download..."
                                    : "⬇️ Download Images ZIP"}
                            </button>
                        </div>
                    )}
                </div>
            )}

            {error && (
                <div className="errorMessage">
                    ❌ {error}
                </div>
            )}

        </div>
    );
}

export default PdfToImage;
