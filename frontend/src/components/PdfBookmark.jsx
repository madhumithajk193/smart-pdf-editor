
import React, { useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function PdfBookmark({
    pdfList = [],
    onSuccess,
    onBackHome
}) {
    const [selectedPdf, setSelectedPdf] = useState("");
    const [bookmarkTitle, setBookmarkTitle] =
        useState("Employee Information");
    const [pageNumber, setPageNumber] = useState(1);
    const [outputFileName, setOutputFileName] =
        useState("bookmarked-result.pdf");

    const [loading, setLoading] = useState(false);
    const [message, setMessage] = useState("");
    const [error, setError] = useState("");
    const [resultFileName, setResultFileName] =
        useState("");

    // =====================================================
    // ADD BOOKMARK
    // =====================================================

    const handleAddBookmark = async () => {
        setMessage("");
        setError("");
        setResultFileName("");

        // Validation
        if (!selectedPdf) {
            setError("Please select a PDF.");
            return;
        }

        if (!bookmarkTitle.trim()) {
            setError("Please enter a bookmark title.");
            return;
        }

        if (!Number.isInteger(Number(pageNumber)) ||
            Number(pageNumber) < 1) {
            setError("Page number must be at least 1.");
            return;
        }

        if (!outputFileName.trim()) {
            setError("Please enter an output file name.");
            return;
        }

        let finalOutputFileName = outputFileName.trim();

        if (!finalOutputFileName.toLowerCase().endsWith(".pdf")) {
            finalOutputFileName += ".pdf";
        }

        setLoading(true);

        try {
            // Create request parameters
            const params = new URLSearchParams();

            params.append("bookmarkTitle", bookmarkTitle.trim());
            params.append("pageNumber", String(pageNumber));
            params.append("outputFileName", finalOutputFileName);

            // Correct deployed API endpoint
            const url =
                `${API_BASE_URL}/api/pdfs/bookmarks/` +
                `${encodeURIComponent(selectedPdf)}?${params.toString()}`;

            console.log("Add Bookmark URL:", url);

            // Send request with guest cookie
            const response = await fetch(url, {
                method: "POST",
                credentials: "include"
            });

            const responseText = await response.text();

            console.log("Bookmark response:", responseText);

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
                    `Failed to add bookmark (${response.status}).`
                );
            }

            // Get generated filename
            const generatedFileName =
                result?.fileName || finalOutputFileName;

            setResultFileName(generatedFileName);

            setMessage(
                result?.message ||
                "Bookmark added successfully!"
            );

            console.log(
                "Generated bookmarked PDF:",
                generatedFileName
            );

            if (onSuccess) {
                onSuccess();
            }

        } catch (err) {
            console.error("Bookmark error:", err);

            setError(
                err.message || "Failed to add bookmark."
            );

        } finally {
            setLoading(false);
        }
    };

    // =====================================================
    // DOWNLOAD BOOKMARKED PDF
    // =====================================================

    const handleDownload = () => {
        if (!resultFileName) {
            return;
        }

        const downloadUrl =
            `${API_BASE_URL}/api/pdfs/download-file/` +
            encodeURIComponent(resultFileName);

        console.log("Downloading:", downloadUrl);

        const link = document.createElement("a");

        link.href = downloadUrl;
        link.download = resultFileName;

        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
    };

    // =====================================================
    // BACK HOME
    // =====================================================

    const handleBackHome = () => {
        if (onBackHome) {
            onBackHome();
        }
    };

    // =====================================================
    // UI
    // =====================================================

    return (
        <div className="featurePage">

            <div className="featureHeader">
                <h1>🔖 PDF Bookmarks</h1>

                <p>
                    Add a bookmark to a specific page
                    of your PDF document.
                </p>
            </div>

            <div className="featureCard">

                <h2>Add PDF Bookmark</h2>

                <p>
                    Select a PDF, enter a bookmark name
                    and choose the page where the bookmark
                    should open.
                </p>

                {/* SELECT PDF */}
                <div className="formGroup">

                    <label>Select PDF</label>

                    <select
                        value={selectedPdf}
                        onChange={(e) =>
                            setSelectedPdf(e.target.value)
                        }
                        disabled={loading}
                    >
                        <option value="">
                            -- Select PDF --
                        </option>

                        {pdfList.map((pdf) => (
                            <option
                                key={pdf.id}
                                value={String(pdf.id)}
                            >
                                {pdf.fileName}
                            </option>
                        ))}
                    </select>

                </div>

                {/* BOOKMARK TITLE */}
                <div className="formGroup">

                    <label>Bookmark Title</label>

                    <input
                        type="text"
                        value={bookmarkTitle}
                        onChange={(e) =>
                            setBookmarkTitle(e.target.value)
                        }
                        placeholder="Employee Information"
                        disabled={loading}
                    />

                </div>

                {/* PAGE NUMBER */}
                <div className="formGroup">

                    <label>Page Number</label>

                    <input
                        type="number"
                        min="1"
                        step="1"
                        value={pageNumber}
                        onChange={(e) =>
                            setPageNumber(
                                e.target.value === ""
                                    ? ""
                                    : Number(e.target.value)
                            )
                        }
                        disabled={loading}
                    />

                </div>

                {/* OUTPUT FILE NAME */}
                <div className="formGroup">

                    <label>Output File Name</label>

                    <input
                        type="text"
                        value={outputFileName}
                        onChange={(e) =>
                            setOutputFileName(e.target.value)
                        }
                        placeholder="bookmarked-result.pdf"
                        disabled={loading}
                    />

                </div>

                {/* ERROR MESSAGE */}
                {error && (
                    <div className="errorMessage" role="alert">
                        ❌ {error}
                    </div>
                )}

                {/* SUCCESS MESSAGE */}
                {message && (
                    <div
                        className="successMessage"
                        role="status"
                        aria-live="polite"
                    >
                        ✅ {message}
                    </div>
                )}

                {/* ADD BOOKMARK BUTTON */}
                <button
                    className="primaryButton"
                    onClick={handleAddBookmark}
                    disabled={loading}
                >
                    {loading
                        ? "⏳ Adding Bookmark..."
                        : "🔖 Add Bookmark"}
                </button>

                {/* DOWNLOAD */}
                {resultFileName && (
                    <div className="resultActions">

                        <button
                            className="downloadButton"
                            onClick={handleDownload}
                        >
                            ⬇️ Download Bookmarked PDF
                        </button>

                        <p className="resultFileName">
                            📄 {resultFileName}
                        </p>

                    </div>
                )}

                {/* BACK HOME */}
                {onBackHome && (
                    <button
                        type="button"
                        onClick={handleBackHome}
                    >
                        Back to Home
                    </button>
                )}

            </div>
        </div>
    );
}

export default PdfBookmark;
