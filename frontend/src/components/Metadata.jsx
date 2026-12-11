
import React, { useState } from "react";

// ============================================================
// BACKEND API URL
// ============================================================

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");


// ============================================================
// METADATA COMPONENT
// ============================================================

function Metadata({
    pdfList = [],
    onSuccess,
    onBackHome
}) {

    // ========================================================
    // STATE
    // ========================================================

    const [selectedPdf, setSelectedPdf] = useState("");

    const [title, setTitle] = useState("");
    const [author, setAuthor] = useState("");
    const [subject, setSubject] = useState("");
    const [keywords, setKeywords] = useState("");

    const [outputFileName, setOutputFileName] = useState("");

    const [loading, setLoading] = useState(false);

    const [message, setMessage] = useState("");
    const [error, setError] = useState("");

    const [resultFileName, setResultFileName] = useState("");


    // ========================================================
    // SELECT PDF
    // ========================================================

    const handlePdfChange = (e) => {

        setSelectedPdf(e.target.value);

        setMessage("");
        setError("");
        setResultFileName("");

    };


    // ========================================================
    // EDIT PDF METADATA
    // ========================================================

    const handleEditMetadata = async (e) => {

        e.preventDefault();

        setMessage("");
        setError("");
        setResultFileName("");

        // ----------------------------------------------------
        // VALIDATION
        // ----------------------------------------------------

        if (!selectedPdf) {

            setError("Please select a PDF.");

            return;
        }

        if (
            !title.trim() &&
            !author.trim() &&
            !subject.trim() &&
            !keywords.trim()
        ) {

            setError(
                "Please enter at least one metadata field."
            );

            return;
        }

        let finalFileName = outputFileName.trim();

        if (!finalFileName) {

            finalFileName = `metadata-edited-${Date.now()}.pdf`;

        } else {

            finalFileName = finalFileName
                .split(/[\\/]/)
                .pop();

            if (!finalFileName.toLowerCase().endsWith(".pdf")) {
                finalFileName += ".pdf";
            }

        }

        setLoading(true);

        try {

            // ------------------------------------------------
            // CREATE REQUEST PARAMETERS
            // ------------------------------------------------

            const params = new URLSearchParams();

            params.append("title", title.trim());
            params.append("author", author.trim());
            params.append("subject", subject.trim());
            params.append("keywords", keywords.trim());
            params.append("outputFileName", finalFileName);


            // ------------------------------------------------
            // SEND REQUEST TO BACKEND
            // ------------------------------------------------

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/metadata/${selectedPdf}`,
                {
                    method: "POST",
                    credentials: "include",
                    headers: {
                        "Content-Type":
                            "application/x-www-form-urlencoded"
                    },
                    body: params.toString()
                }
            );


            const responseText = await response.text();

            if (!response.ok) {

                let errorMessage = responseText;

                try {

                    const errorData = JSON.parse(responseText);

                    errorMessage =
                        errorData.message ||
                        errorData.error ||
                        responseText;

                } catch {
                    // Keep the original response text.
                }

                throw new Error(
                    errorMessage ||
                    "Unable to edit PDF metadata."
                );
            }


            // ------------------------------------------------
            // GET GENERATED FILE NAME
            // ------------------------------------------------

            let generatedFileName = responseText.trim();

            try {

                const result = JSON.parse(responseText);

                generatedFileName =
                    result.fileName ||
                    result.fileName ||
                    result.message ||
                    generatedFileName;

            } catch {
                // Backend may return the filename as plain text.
            }

            // Remove surrounding quotes if the response is a
            // JSON string rather than a JSON object.
            if (
                generatedFileName.startsWith('"') &&
                generatedFileName.endsWith('"')
            ) {
                generatedFileName = JSON.parse(generatedFileName);
            }

            if (!generatedFileName) {

                throw new Error(
                    "The backend did not return the generated PDF filename."
                );

            }


            // ------------------------------------------------
            // SUCCESS
            // ------------------------------------------------

            setResultFileName(generatedFileName);

            setMessage(
                "PDF metadata updated successfully!"
            );

            if (onSuccess) {
                onSuccess();
            }

        } catch (err) {

            console.error(
                "Metadata editing error:",
                err
            );

            setError(
                err.message ||
                "Failed to edit PDF metadata."
            );

        } finally {

            setLoading(false);

        }
    };


    // ========================================================
    // DOWNLOAD EDITED PDF
    // ========================================================

    const handleDownload = () => {

        if (!resultFileName) {
            return;
        }

        const downloadUrl =
            `${API_BASE_URL}/api/pdfs/download-merged/${encodeURIComponent(
                resultFileName
            )}`;

        const link = document.createElement("a");

        link.href = downloadUrl;
        link.download = resultFileName;

        document.body.appendChild(link);

        link.click();

        document.body.removeChild(link);

    };


    // ========================================================
    // BACK HOME
    // ========================================================

    const handleBackHome = () => {

        if (onBackHome) {
            onBackHome();
        }

    };


    // ========================================================
    // RENDER
    // ========================================================

    return (

        <div className="featurePage">

            {/* =================================================
                HEADER
            ================================================= */}

            <div className="featureHeader">

                <h1>
                    📝 Edit PDF Metadata
                </h1>

                <p>
                    Update the title, author, subject and
                    keywords of your PDF document.
                </p>

            </div>


            {/* =================================================
                MAIN CARD
            ================================================= */}

            <div className="featureCard">

                <form onSubmit={handleEditMetadata}>

                    {/* =========================================
                        SELECT PDF
                    ========================================= */}

                    <div className="formGroup">

                        <label>
                            Select PDF
                        </label>

                        <select
                            value={selectedPdf}
                            onChange={handlePdfChange}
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


                    {/* =========================================
                        TITLE
                    ========================================= */}

                    <div className="formGroup">

                        <label>
                            PDF Title
                        </label>

                        <input
                            type="text"
                            placeholder="Enter PDF title"
                            value={title}
                            onChange={(e) =>
                                setTitle(e.target.value)
                            }
                        />

                    </div>


                    {/* =========================================
                        AUTHOR
                    ========================================= */}

                    <div className="formGroup">

                        <label>
                            Author
                        </label>

                        <input
                            type="text"
                            placeholder="Enter author name"
                            value={author}
                            onChange={(e) =>
                                setAuthor(e.target.value)
                            }
                        />

                    </div>


                    {/* =========================================
                        SUBJECT
                    ========================================= */}

                    <div className="formGroup">

                        <label>
                            Subject
                        </label>

                        <input
                            type="text"
                            placeholder="Enter PDF subject"
                            value={subject}
                            onChange={(e) =>
                                setSubject(e.target.value)
                            }
                        />

                    </div>


                    {/* =========================================
                        KEYWORDS
                    ========================================= */}

                    <div className="formGroup">

                        <label>
                            Keywords
                        </label>

                        <input
                            type="text"
                            placeholder="Enter keywords separated by commas"
                            value={keywords}
                            onChange={(e) =>
                                setKeywords(e.target.value)
                            }
                        />

                    </div>


                    {/* =========================================
                        OUTPUT FILE NAME
                    ========================================= */}

                    <div className="formGroup">

                        <label>
                            Output PDF File Name
                        </label>

                        <input
                            type="text"
                            placeholder="metadata-edited.pdf"
                            value={outputFileName}
                            onChange={(e) =>
                                setOutputFileName(e.target.value)
                            }
                        />

                        <small>
                            Leave empty to generate a filename automatically.
                        </small>

                    </div>


                    {/* =========================================
                        ERROR MESSAGE
                    ========================================= */}

                    {error && (

                        <div className="errorMessage">
                            ❌ {error}
                        </div>

                    )}


                    {/* =========================================
                        SUCCESS MESSAGE
                    ========================================= */}

                    {message && (

                        <div className="successMessage">
                            ✅ {message}
                        </div>

                    )}


                    {/* =========================================
                        ACTION BUTTONS
                    ========================================= */}

                    <div
                        style={{
                            display: "flex",
                            gap: "12px",
                            flexWrap: "wrap",
                            marginTop: "20px"
                        }}
                    >

                        <button
                            type="submit"
                            className="primaryButton"
                            disabled={loading}
                        >

                            {loading
                                ? "⏳ Updating Metadata..."
                                : "📝 Update Metadata"
                            }

                        </button>


                        <button
                            type="button"
                            className="primaryButton"
                            onClick={handleBackHome}
                        >
                            ← Back Home
                        </button>

                    </div>

                </form>


                {/* =============================================
                    DOWNLOAD RESULT
                ============================================= */}

                {resultFileName && (

                    <div
                        className="resultActions"
                        style={{
                            marginTop: "25px"
                        }}
                    >

                        <button
                            type="button"
                            className="downloadButton"
                            onClick={handleDownload}
                        >

                            ⬇️ Download Edited PDF

                        </button>

                        <p className="resultFileName">

                            📄 {resultFileName}

                        </p>

                    </div>

                )}

            </div>

        </div>

    );

}

export default Metadata;
