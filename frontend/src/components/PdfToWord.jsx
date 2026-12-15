
import { useState, useEffect } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function PdfToWord({ pdfList = [] }) {

    const [selectedPdf, setSelectedPdf] = useState("");
    const [outputFileName, setOutputFileName] =
        useState("converted.docx");

    const [message, setMessage] = useState("");
    const [downloadReady, setDownloadReady] = useState(false);
    const [generatedFileName, setGeneratedFileName] = useState("");

    useEffect(() => {

        if (pdfList.length > 0 && !selectedPdf) {
            setSelectedPdf(String(pdfList[0].id));
        }

    }, [pdfList, selectedPdf]);

    const handleConvert = async () => {

        if (!selectedPdf) {
            setMessage("❌ Please select a PDF.");
            return;
        }

        if (!outputFileName.trim()) {
            setMessage("❌ Please enter an output file name.");
            return;
        }

        try {

            setMessage("⏳ Converting PDF to Word...");
            setDownloadReady(false);
            setGeneratedFileName("");

            const params = new URLSearchParams();

            params.append(
                "outputFileName",
                outputFileName.trim()
            );

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/pdf-to-word/${selectedPdf}?${params.toString()}`,
                {
                    method: "POST",
                    credentials: "include"
                }
            );

            const result = await response.json();

            if (!response.ok) {
                throw new Error(
                    result.error || "Conversion failed."
                );
            }

            if (!result.fileName) {
                throw new Error(
                    "The server did not return the Word filename."
                );
            }

            setGeneratedFileName(result.fileName);
            setDownloadReady(true);

            setMessage(
                "✅ PDF converted to Word successfully!"
            );

        } catch (error) {

            console.error("PDF to Word error:", error);

            setMessage(
                "❌ Conversion failed: " + error.message
            );

            setDownloadReady(false);
        }
    };

    const handleDownload = async () => {

        if (!generatedFileName) {
            setMessage("❌ No converted Word file is available.");
            return;
        }

        try {

            setMessage("⏳ Downloading Word document...");

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/download-word/${encodeURIComponent(generatedFileName)}`,
                {
                    method: "GET",
                    credentials: "include"
                }
            );

            if (!response.ok) {

                let errorMessage = "Word download failed.";

                try {
                    const result = await response.json();
                    errorMessage = result.error || errorMessage;
                } catch {
                    // Keep the default error message.
                }

                throw new Error(errorMessage);
            }

            const blob = await response.blob();

            const downloadUrl = window.URL.createObjectURL(blob);

            const link = document.createElement("a");

            link.href = downloadUrl;
            link.download = generatedFileName;

            document.body.appendChild(link);
            link.click();
            link.remove();

            window.URL.revokeObjectURL(downloadUrl);

            setMessage("✅ Word document downloaded successfully!");

        } catch (error) {

            console.error("Word download error:", error);

            setMessage(
                "❌ Download failed: " + error.message
            );
        }
    };

    return (
        <div className="featureContainer">

            <h2>📄 PDF to Word</h2>

            <p>
                Convert your PDF document into an editable
                Word document.
            </p>

            <div className="formGroup">

                <label>📄 Select PDF</label>

                <select
                    value={selectedPdf}
                    onChange={(e) => setSelectedPdf(e.target.value)}
                >

                    <option value="">
                        -- Select PDF --
                    </option>

                    {Array.isArray(pdfList) &&
                        pdfList.map((pdf) => (

                            <option
                                key={pdf.id}
                                value={pdf.id}
                            >
                                {pdf.fileName || pdf.file_name}
                            </option>

                        ))
                    }

                </select>

            </div>

            <div className="formGroup">

                <label>📝 Output File Name</label>

                <input
                    type="text"
                    value={outputFileName}
                    onChange={(e) => setOutputFileName(e.target.value)}
                    placeholder="converted.docx"
                />

            </div>

            <button
                type="button"
                className="primaryButton"
                onClick={handleConvert}
            >
                📄 Convert to Word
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
                                ⬇️ Download Word
                            </button>

                        </div>

                    )}

                </div>

            )}

        </div>
    );
}

export default PdfToWord;
