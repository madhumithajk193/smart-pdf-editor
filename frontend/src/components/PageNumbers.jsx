
import { useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function PageNumbers({ pdfList, onPageNumberSuccess }) {

    const [selectedPdf, setSelectedPdf] = useState("");

    const [startingPageNumber, setStartingPageNumber] =
        useState("1");

    const [outputFileName, setOutputFileName] =
        useState("numbered.pdf");

    const [loading, setLoading] = useState(false);
    const [message, setMessage] = useState("");
    const [error, setError] = useState("");
    const [downloadReady, setDownloadReady] = useState(false);
    const [downloadUrl, setDownloadUrl] = useState("");

    // =====================================================
    // ADD PAGE NUMBERS
    // =====================================================

    const handlePageNumbers = async () => {

        setMessage("");
        setError("");
        setDownloadReady(false);
        setDownloadUrl("");

        if (!selectedPdf) {
            setError("Please select a PDF.");
            return;
        }

        if (
            !startingPageNumber ||
            !Number.isInteger(Number(startingPageNumber)) ||
            Number(startingPageNumber) < 1
        ) {
            setError("Starting page number must be 1 or greater.");
            return;
        }

        if (!outputFileName.trim()) {
            setError("Please enter an output file name.");
            return;
        }

        setLoading(true);

        try {

            const params = new URLSearchParams();

            params.append(
                "startingPageNumber",
                startingPageNumber
            );

            params.append(
                "outputFileName",
                outputFileName
            );

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/add-page-numbers/${selectedPdf}`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type":
                            "application/x-www-form-urlencoded"
                    },
                    credentials: "include",
                    body: params.toString()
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
                    "Failed to add page numbers."
                );
            }

            if (!result.fileName) {
                throw new Error(
                    "The server did not return the generated PDF filename."
                );
            }

            setMessage(
                result.message ||
                "Page numbers added successfully!"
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

            if (onPageNumberSuccess) {
                onPageNumberSuccess();
            }

        } catch (err) {

            console.error("Page numbering error:", err);

            setError(
                err.message || "Failed to add page numbers."
            );

        } finally {
            setLoading(false);
        }
    };

    // =====================================================
    // DOWNLOAD NUMBERED PDF
    // =====================================================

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
                    errorText || "Unable to download numbered PDF."
                );
            }

            const blob = await response.blob();

            const blobUrl = window.URL.createObjectURL(blob);

            const link = document.createElement("a");

            link.href = blobUrl;
            link.download = "numbered.pdf";

            document.body.appendChild(link);
            link.click();
            link.remove();

            window.URL.revokeObjectURL(blobUrl);

        } catch (err) {

            console.error("PDF download error:", err);

            setError(
                err.message || "Failed to download numbered PDF."
            );
        }
    };

    // =====================================================
    // RENDER
    // =====================================================

    return (

        <div className="featureContainer">

            <h2>
                🔢 Add Page Numbers
            </h2>

            <p>
                Add page numbers to your PDF document.
            </p>

            {/* SELECT PDF */}

            <div className="formGroup">

                <label>
                    📄 Select PDF
                </label>

                <select
                    value={selectedPdf}
                    onChange={(e) =>
                        setSelectedPdf(e.target.value)
                    }
                >

                    <option value="">
                        -- Select PDF --
                    </option>

                    {pdfList &&
                        pdfList.map((pdf) => (

                            <option
                                key={pdf.id}
                                value={pdf.id}
                            >
                                {pdf.fileName}
                            </option>

                        ))
                    }

                </select>

            </div>

            {/* STARTING PAGE NUMBER */}

            <div className="formGroup">

                <label>
                    🔢 Starting Number
                </label>

                <input
                    type="number"
                    min="1"
                    step="1"
                    value={startingPageNumber}
                    onChange={(e) =>
                        setStartingPageNumber(e.target.value)
                    }
                />

            </div>

            {/* OUTPUT FILE NAME */}

            <div className="formGroup">

                <label>
                    💾 Output File Name
                </label>

                <input
                    type="text"
                    value={outputFileName}
                    onChange={(e) =>
                        setOutputFileName(e.target.value)
                    }
                    placeholder="numbered.pdf"
                />

            </div>

            {/* ADD BUTTON */}

            <button
                className="actionButton"
                onClick={handlePageNumbers}
                disabled={loading}
            >

                {loading
                    ? "⏳ Adding..."
                    : "🔢 Add Page Numbers"
                }

            </button>

            {/* ERROR */}

            {error && (

                <div className="errorMessage">
                    ❌ {error}
                </div>

            )}

            {/* SUCCESS + DOWNLOAD */}

            {message && (

                <div className="successMessage">

                    ✅ {message}

                    {downloadReady && (

                        <div style={{ marginTop: "15px" }}>

                            <button
                                type="button"
                                onClick={handleDownload}
                                className="downloadButton"
                            >
                                ⬇️ Download Numbered PDF
                            </button>

                        </div>

                    )}

                </div>

            )}

        </div>
    );
}

export default PageNumbers;
