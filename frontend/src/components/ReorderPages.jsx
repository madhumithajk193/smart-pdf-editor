
import { useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function ReorderPages({ pdfList, onReorderSuccess }) {

    const [selectedPdf, setSelectedPdf] = useState("");
    const [pageOrder, setPageOrder] = useState("");
    const [outputFileName, setOutputFileName] =
        useState("reordered.pdf");

    const [message, setMessage] = useState("");
    const [error, setError] = useState("");
    const [loading, setLoading] = useState(false);
    const [downloadReady, setDownloadReady] = useState(false);
    const [downloadUrl, setDownloadUrl] = useState("");

    const handleReorder = async () => {

        setMessage("");
        setError("");
        setDownloadReady(false);
        setDownloadUrl("");

        if (!selectedPdf) {
            setError("Please select a PDF.");
            return;
        }

        if (!pageOrder.trim()) {
            setError("Please enter the page order.");
            return;
        }

        if (!outputFileName.trim()) {
            setError("Please enter an output file name.");
            return;
        }

        setLoading(true);

        try {

            const params = new URLSearchParams();

            params.append("pageOrder", pageOrder);
            params.append("outputFileName", outputFileName);

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/reorder/${selectedPdf}`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type":
                            "application/x-www-form-urlencoded"
                    },
                    credentials: "include",
                    body: params
                }
            );

            const responseText = await response.text();

            let result;

            try {
                result = JSON.parse(responseText);
            } catch {
                result = { error: responseText };
            }

            if (!response.ok) {
                throw new Error(
                    result.error ||
                    result.message ||
                    "Failed to reorder PDF pages."
                );
            }

            if (!result.fileName) {
                throw new Error(
                    "Reorder completed, but the server did not return a filename."
                );
            }

            setMessage(
                result.message || "PDF pages reordered successfully!"
            );

            const finalDownloadUrl =
                result.downloadUrl ||
                `/api/pdfs/download-file/${encodeURIComponent(result.fileName)}`;

            setDownloadUrl(
                finalDownloadUrl.startsWith("http")
                    ? finalDownloadUrl
                    : `${API_BASE_URL}${finalDownloadUrl}`
            );

            setDownloadReady(true);

            if (onReorderSuccess) {
                onReorderSuccess();
            }

        } catch (err) {

            console.error("Reorder PDF error:", err);

            setError(
                err.message || "Error reordering PDF pages."
            );

        } finally {

            setLoading(false);
        }
    };

    const handleDownload = async () => {

        if (!downloadUrl) {
            setError("Download URL is unavailable.");
            return;
        }

        try {

            setError("");

            const response = await fetch(downloadUrl, {
                method: "GET",
                credentials: "include"
            });

            if (!response.ok) {
                const errorText = await response.text();

                throw new Error(
                    errorText || "Unable to download reordered PDF."
                );
            }

            const blob = await response.blob();

            const blobUrl = window.URL.createObjectURL(blob);

            const link = document.createElement("a");

            link.href = blobUrl;
            link.download = "reordered.pdf";

            document.body.appendChild(link);
            link.click();
            link.remove();

            window.URL.revokeObjectURL(blobUrl);

        } catch (err) {

            console.error("Download error:", err);

            setError(
                err.message || "Unable to download reordered PDF."
            );
        }
    };

    return (

        <div className="featureContainer">

            <div className="featureHeader">

                <h1>🔢 Reorder PDF Pages</h1>

                <p>
                    Change the order of pages in your PDF.
                </p>

            </div>

            <div className="formGroup">

                <label>📄 Select PDF</label>

                <select
                    value={selectedPdf}
                    onChange={(e) => setSelectedPdf(e.target.value)}
                >

                    <option value="">
                        -- Select PDF --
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

                <label>🔢 Page Order</label>

                <input
                    type="text"
                    value={pageOrder}
                    onChange={(e) => setPageOrder(e.target.value)}
                    placeholder="Example: 3,1,2,5,4"
                />

                <small>
                    Enter the page numbers in the order
                    you want them to appear.
                </small>

            </div>

            <div className="formGroup">

                <label>💾 Output File Name</label>

                <input
                    type="text"
                    value={outputFileName}
                    onChange={(e) => setOutputFileName(e.target.value)}
                    placeholder="reordered.pdf"
                />

            </div>

            <button
                className="primaryButton"
                onClick={handleReorder}
                disabled={loading}
            >

                {loading
                    ? "🔄 Reordering Pages..."
                    : "🔄 Reorder Pages"
                }

            </button>

            {message && (

                <div className="successMessage">

                    ✅ {message}

                    {downloadReady && (

                        <div style={{ marginTop: "15px" }}>

                            <button
                                type="button"
                                className="downloadButton"
                                onClick={handleDownload}
                            >
                                ⬇️ Download Reordered PDF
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

export default ReorderPages;
