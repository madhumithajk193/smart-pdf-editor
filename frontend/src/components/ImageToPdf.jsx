
import { useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function ImageToPdf({ onConversionSuccess }) {

    const [images, setImages] = useState([]);
    const [outputFileName, setOutputFileName] =
        useState("images_converted.pdf");

    const [loading, setLoading] = useState(false);
    const [downloading, setDownloading] = useState(false);
    const [message, setMessage] = useState("");
    const [error, setError] = useState("");
    const [resultFileName, setResultFileName] = useState("");

    const handleImageChange = (e) => {
        const selectedFiles = Array.from(e.target.files);

        setImages(selectedFiles);
        setMessage("");
        setError("");
        setResultFileName("");
    };

    const convertImagesToPdf = async () => {

        setMessage("");
        setError("");
        setResultFileName("");

        if (images.length === 0) {
            setError("Please select at least one image.");
            return;
        }

        if (!outputFileName.trim()) {
            setError("Please enter an output file name.");
            return;
        }

        setLoading(true);

        try {
            const formData = new FormData();

            images.forEach((image) => {
                formData.append("images", image);
            });

            formData.append(
                "outputFileName",
                outputFileName.trim()
            );

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/images-to-pdf`,
                {
                    method: "POST",
                    credentials: "include",
                    body: formData
                }
            );

            const result = await response.json();

            if (!response.ok) {
                throw new Error(
                    result.message || "Image conversion failed."
                );
            }

            setMessage(
                result.message ||
                "Images converted successfully."
            );

            setResultFileName(result.fileName);

            if (onConversionSuccess) {
                onConversionSuccess();
            }

        } catch (err) {
            console.error("Images to PDF error:", err);

            setError(
                err.message ||
                "Error converting images to PDF."
            );

        } finally {
            setLoading(false);
        }
    };

    const downloadPdf = async () => {

        if (!resultFileName) return;

        setDownloading(true);
        setError("");

        try {
            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/download-file/${encodeURIComponent(resultFileName)}`,
                {
                    method: "GET",
                    credentials: "include"
                }
            );

            if (!response.ok) {
                const errorText = await response.text();

                throw new Error(
                    errorText || "Unable to download PDF."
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
            console.error("PDF download error:", err);

            setError(
                err.message || "Unable to download PDF."
            );

        } finally {
            setDownloading(false);
        }
    };

    return (
        <div className="featureContainer">

            <div className="featureHeader">
                <h1>🖼️ Images to PDF</h1>
                <p>
                    Convert multiple images into a single PDF.
                </p>
            </div>

            <div className="formGroup">
                <label>🖼️ Select Images</label>

                <input
                    type="file"
                    accept="image/png,image/jpeg"
                    multiple
                    onChange={handleImageChange}
                />
            </div>

            {images.length > 0 && (
                <div style={{
                    marginTop: "15px",
                    marginBottom: "15px"
                }}>
                    <strong>Selected Images:</strong>

                    <ul>
                        {images.map((image, index) => (
                            <li key={`${image.name}-${index}`}>
                                {image.name}
                            </li>
                        ))}
                    </ul>
                </div>
            )}

            <div className="formGroup">
                <label>💾 Output File Name</label>

                <input
                    type="text"
                    value={outputFileName}
                    onChange={(e) =>
                        setOutputFileName(e.target.value)
                    }
                    placeholder="images_converted.pdf"
                />
            </div>

            <button
                className="primaryButton"
                onClick={convertImagesToPdf}
                disabled={loading || downloading}
            >
                {loading
                    ? "📄 Creating PDF..."
                    : "📄 Convert Images to PDF"}
            </button>

            {message && (
                <div className="successMessage">
                    ✅ {message}

                    {resultFileName && (
                        <div style={{ marginTop: "15px" }}>
                            <button
                                className="downloadButton"
                                onClick={downloadPdf}
                                disabled={downloading}
                            >
                                {downloading
                                    ? "Preparing download..."
                                    : "⬇️ Download PDF"}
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

export default ImageToPdf;
