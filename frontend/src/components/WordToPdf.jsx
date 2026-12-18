
import { useEffect, useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smartpdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function WordToPdf({ pdfList = [] }) {
    const [selectedWord, setSelectedWord] = useState("");
    const [outputFileName, setOutputFileName] = useState("converted.pdf");
    const [message, setMessage] = useState("");
    const [downloadReady, setDownloadReady] = useState(false);
    const [loading, setLoading] = useState(false);

    const wordFiles = Array.isArray(pdfList)
        ? pdfList.filter(file =>
            (file.fileName || file.file_name || "")
                .toLowerCase()
                .endsWith(".docx")
        )
        : [];

    useEffect(() => {
        if (wordFiles.length > 0 && !selectedWord) {
            setSelectedWord(String(wordFiles[0].id));
        }
    }, [wordFiles.length, selectedWord]);

    const handleConvert = async () => {
        if (!selectedWord) {
            setMessage("❌ Please select a Word file.");
            return;
        }

        if (!outputFileName.trim()) {
            setMessage("❌ Please enter an output PDF name.");
            return;
        }

        let finalName = outputFileName.trim();

        if (!finalName.toLowerCase().endsWith(".pdf")) {
            finalName += ".pdf";
        }

        try {
            setLoading(true);
            setDownloadReady(false);
            setMessage("⏳ Converting Word to PDF...");

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/word-to-pdf/${encodeURIComponent(selectedWord)}?outputFileName=${encodeURIComponent(finalName)}`,
                {
                    method: "POST",
                    credentials: "include"
                }
            );

            if (!response.ok) {
                const errorText = await response.text();
                throw new Error(
                    errorText || `Server error: ${response.status}`
                );
            }

            await response.text();

            setOutputFileName(finalName);
            setDownloadReady(true);
            setMessage("✅ Word converted successfully!");
        } catch (error) {
            console.error("Word to PDF error:", error);
            setMessage("❌ Conversion failed: " + error.message);
        } finally {
            setLoading(false);
        }
    };

    const handleDownload = async () => {
        try {
            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/download-pdf/${encodeURIComponent(outputFileName.trim())}`,
                {
                    credentials: "include"
                }
            );

            if (!response.ok) {
                throw new Error("PDF download failed: " + response.status);
            }

            const blob = await response.blob();
            const url = window.URL.createObjectURL(blob);

            const link = document.createElement("a");
            link.href = url;
            link.download = outputFileName.trim();
            document.body.appendChild(link);
            link.click();
            link.remove();

            window.URL.revokeObjectURL(url);
        } catch (error) {
            console.error("PDF download error:", error);
            setMessage("❌ Download failed: " + error.message);
        }
    };

    return (
        <div className="featureContainer">
            <h2>📝 Word to PDF</h2>

            <p>Convert your Word document into a PDF document.</p>

            <div className="formGroup">
                <label>📝 Select Word File</label>

                <select
                    value={selectedWord}
                    onChange={e => {
                        setSelectedWord(e.target.value);
                        setDownloadReady(false);
                        setMessage("");
                    }}
                >
                    <option value="">-- Select Word File --</option>

                    {wordFiles.map(file => (
                        <option key={file.id} value={file.id}>
                            {file.fileName || file.file_name}
                        </option>
                    ))}
                </select>

                {wordFiles.length === 0 && (
                    <p style={{ color: "#777", marginTop: "8px" }}>
                        ⚠️ No Word files uploaded yet.
                    </p>
                )}
            </div>

            <div className="formGroup">
                <label>📄 Output PDF Name</label>

                <input
                    type="text"
                    value={outputFileName}
                    onChange={e => {
                        setOutputFileName(e.target.value);
                        setDownloadReady(false);
                    }}
                    placeholder="converted.pdf"
                />
            </div>

            <button
                type="button"
                className="primaryButton"
                onClick={handleConvert}
                disabled={loading}
            >
                {loading ? "⏳ Converting..." : "📝 Convert to PDF"}
            </button>

            {message && (
                <div className="successMessage">
                    {message}

                    {downloadReady && (
                        <div style={{ marginTop: "15px" }}>
                            <button
                                type="button"
                                className="downloadButton"
                                onClick={handleDownload}
                            >
                                ⬇️ Download PDF
                            </button>
                        </div>
                    )}
                </div>
            )}
        </div>
    );
}

export default WordToPdf;
