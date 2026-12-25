
import { useState } from "react";

const API_BASE_URL =
    "https://smart-pdf-editor-backend.onrender.com/api/pdfs";

function OcrPdf({ pdfList = [] }) {

    const [selectedPdf, setSelectedPdf] = useState("");
    const [language, setLanguage] = useState("eng");
    const [results, setResults] = useState([]);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");
    const [completed, setCompleted] = useState(false);

    // =====================================================
    // OCR PDF
    // =====================================================

    const handleOcr = async () => {

        setError("");
        setResults([]);
        setCompleted(false);

        if (!selectedPdf) {
            setError("Please select a PDF first.");
            return;
        }

        setLoading(true);

        try {

            const response = await fetch(
                `${API_BASE_URL}/ocr/${selectedPdf}?language=${encodeURIComponent(language)}`,
                {
                    method: "POST",
                    credentials: "include"
                }
            );

            const responseText = await response.text();

            let data;

            try {
                data = JSON.parse(responseText);
            } catch {
                data = responseText;
            }

            if (!response.ok) {
                throw new Error(
                    typeof data === "string"
                        ? data
                        : data.message || "OCR failed"
                );
            }

            if (!Array.isArray(data)) {
                throw new Error(
                    "The server returned an invalid OCR response."
                );
            }

            setResults(data);
            setCompleted(true);

        } catch (err) {

            console.error("OCR Error:", err);

            setError(
                err.message || "OCR failed. Please try again."
            );

        } finally {

            setLoading(false);

        }
    };

    // =====================================================
    // GET COMPLETE TEXT
    // =====================================================

    const getFullText = () => {

        return results
            .map(page =>
                `===== PAGE ${page.page} =====\n\n${page.text || ""}`
            )
            .join("\n\n");
    };

    // =====================================================
    // COPY TEXT
    // =====================================================

    const copyText = async () => {

        const text = getFullText();

        if (!text) return;

        try {

            await navigator.clipboard.writeText(text);

            alert("OCR text copied successfully.");

        } catch (err) {

            console.error("Copy failed:", err);

            setError("Unable to copy text. Please try again.");

        }
    };

    // =====================================================
    // DOWNLOAD TEXT
    // =====================================================

    const downloadText = () => {

        const text = getFullText();

        if (!text) return;

        const blob = new Blob(
            [text],
            { type: "text/plain;charset=utf-8" }
        );

        const url = URL.createObjectURL(blob);

        const link = document.createElement("a");

        link.href = url;
        link.download = "ocr-result.txt";

        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);

        URL.revokeObjectURL(url);
    };

    // =====================================================
    // UI
    // =====================================================

    return (

        <div className="toolContainer">

            <div className="toolHeader">

                <div>

                    <h2>🔍 OCR PDF</h2>

                    <p>
                        Extract text from scanned and
                        image-based PDF documents.
                    </p>

                </div>

            </div>

            <div className="toolCard">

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
                                value={pdf.id}
                            >
                                {pdf.fileName}
                            </option>

                        ))}

                    </select>

                </div>

                <div className="formGroup">

                    <label>OCR Language</label>

                    <select
                        value={language}
                        onChange={(e) =>
                            setLanguage(e.target.value)
                        }
                        disabled={loading}
                    >

                        <option value="eng">
                            English
                        </option>

                    </select>

                </div>

                <button
                    className="primaryButton"
                    onClick={handleOcr}
                    disabled={loading || !selectedPdf}
                >

                    {loading
                        ? "🔄 Processing OCR..."
                        : "🔍 Extract Text"}

                </button>

            </div>

            {/* ERROR */}

            {error && (

                <div className="errorMessage">

                    ❌ {error}

                </div>

            )}

            {/* SUCCESS */}

            {completed && (

                <div className="successMessage">

                    ✅ OCR completed successfully.

                    <br />

                    {results.length} page(s) processed.

                </div>

            )}

            {/* RESULT ACTIONS */}

            {results.length > 0 && (

                <div className="ocrActions">

                    <button
                        className="secondaryButton"
                        onClick={copyText}
                    >
                        📋 Copy All Text
                    </button>

                    <button
                        className="secondaryButton"
                        onClick={downloadText}
                    >
                        ⬇️ Download TXT
                    </button>

                </div>

            )}

            {/* OCR RESULTS */}

            {results.length > 0 && (

                <div className="ocrResults">

                    <h3>📄 OCR Results</h3>

                    {results.map((page) => (

                        <div
                            className="ocrPage"
                            key={page.page}
                        >

                            <div className="ocrPageHeader">

                                <strong>
                                    Page {page.page}
                                </strong>

                                <span>
                                    {page.characterCount ??
                                        (page.text || "").length}
                                    {" "}characters
                                </span>

                            </div>

                            <textarea
                                className="ocrText"
                                value={page.text || ""}
                                readOnly
                            />

                        </div>

                    ))}

                </div>

            )}

        </div>

    );
}

export default OcrPdf;
