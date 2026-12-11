
import { useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function Metadata({ pdfList = [], onMetadataSuccess }) {

    const [selectedPdf, setSelectedPdf] = useState("");
    const [title, setTitle] = useState("");
    const [author, setAuthor] = useState("");
    const [subject, setSubject] = useState("");
    const [keywords, setKeywords] = useState("");

    const [outputFileName, setOutputFileName] =
        useState("metadata_updated.pdf");

    const [loading, setLoading] = useState(false);
    const [message, setMessage] = useState("");
    const [error, setError] = useState("");
    const [downloadFile, setDownloadFile] = useState("");

    const editMetadata = async () => {

        setMessage("");
        setError("");
        setDownloadFile("");

        if (!selectedPdf) {
            setError("Please select a PDF.");
            return;
        }

        if (!outputFileName.trim()) {
            setError("Please enter an output file name.");
            return;
        }

        setLoading(true);

        try {

            const formData = new URLSearchParams();

            formData.append("title", title);
            formData.append("author", author);
            formData.append("subject", subject);
            formData.append("keywords", keywords);
            formData.append("outputFileName", outputFileName);

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/metadata/${selectedPdf}`,
                {
                    method: "POST",
                    credentials: "include",
                    headers: {
                        "Content-Type":
                            "application/x-www-form-urlencoded"
                    },
                    body: formData
                }
            );

            const result = await response.text();

            if (!response.ok) {
                throw new Error(
                    result || `Server error: ${response.status}`
                );
            }

            // Backend returns the saved filename.
            const savedFileName = result.trim();

            setDownloadFile(savedFileName);
            setMessage("PDF metadata updated successfully!");

            if (onMetadataSuccess) {
                onMetadataSuccess();
            }

        } catch (err) {

            console.error("Metadata error:", err);

            setError(
                err.message || "Error editing PDF metadata."
            );

        } finally {

            setLoading(false);

        }
    };

    const downloadUrl = downloadFile
        ? `${API_BASE_URL}/api/pdfs/download-merged/${encodeURIComponent(downloadFile)}`
        : "";

    return (

        <div className="featureContainer">

            <div className="featureHeader">

                <h1>📝 Edit PDF Metadata</h1>

                <p>
                    Update the title, author, subject and
                    keywords of your PDF.
                </p>

            </div>

            {/* PDF Selection */}

            <div className="formGroup">

                <label>📄 Select PDF</label>

                <select
                    value={selectedPdf}
                    onChange={(e) => setSelectedPdf(e.target.value)}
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

            {/* Title */}

            <div className="formGroup">

                <label>📌 Title</label>

                <input
                    type="text"
                    value={title}
                    onChange={(e) => setTitle(e.target.value)}
                    placeholder="Enter PDF title"
                    disabled={loading}
                />

            </div>

            {/* Author */}

            <div className="formGroup">

                <label>👤 Author</label>

                <input
                    type="text"
                    value={author}
                    onChange={(e) => setAuthor(e.target.value)}
                    placeholder="Enter author name"
                    disabled={loading}
                />

            </div>

            {/* Subject */}

            <div className="formGroup">

                <label>📚 Subject</label>

                <input
                    type="text"
                    value={subject}
                    onChange={(e) => setSubject(e.target.value)}
                    placeholder="Enter PDF subject"
                    disabled={loading}
                />

            </div>

            {/* Keywords */}

            <div className="formGroup">

                <label>🔑 Keywords</label>

                <input
                    type="text"
                    value={keywords}
                    onChange={(e) => setKeywords(e.target.value)}
                    placeholder="Example: PDF, document, project"
                    disabled={loading}
                />

            </div>

            {/* Output Filename */}

            <div className="formGroup">

                <label>💾 Output File Name</label>

                <input
                    type="text"
                    value={outputFileName}
                    onChange={(e) => setOutputFileName(e.target.value)}
                    placeholder="metadata_updated.pdf"
                    disabled={loading}
                />

            </div>

            {/* Update Button */}

            <button
                className="primaryButton"
                onClick={editMetadata}
                disabled={loading}
            >

                {loading
                    ? "📝 Updating Metadata..."
                    : "📝 Update PDF Metadata"
                }

            </button>

            {/* Success */}

            {message && (

                <div className="successMessage">

                    ✅ {message}

                    {downloadFile && (

                        <div style={{ marginTop: "15px" }}>

                            <a
                                href={downloadUrl}
                                className="downloadButton"
                            >
                                ⬇️ Download Updated PDF
                            </a>

                        </div>

                    )}

                </div>

            )}

            {/* Error */}

            {error && (

                <div className="errorMessage">
                    ❌ {error}
                </div>

            )}

        </div>
    );
}

export default Metadata;
