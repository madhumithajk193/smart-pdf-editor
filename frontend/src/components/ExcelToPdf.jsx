
import { useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function ExcelToPdf({ onConversionSuccess }) {

    const [file, setFile] = useState(null);
    const [message, setMessage] = useState("");
    const [generatedFileName, setGeneratedFileName] = useState("");

    const [isConverting, setIsConverting] = useState(false);
    const [isDownloading, setIsDownloading] = useState(false);

    const handleFileChange = (event) => {

        const selectedFile = event.target.files[0];

        if (!selectedFile) {
            setFile(null);
            return;
        }

        const fileName = selectedFile.name.toLowerCase();

        if (!fileName.endsWith(".xlsx")) {

            setMessage("❌ Please select an Excel .xlsx file.");
            setFile(null);
            setGeneratedFileName("");

            return;
        }

        setFile(selectedFile);
        setMessage("");
        setGeneratedFileName("");
    };

    const handleConvert = async () => {

        if (!file) {
            setMessage("❌ Please select an Excel file first.");
            return;
        }

        try {

            setIsConverting(true);
            setGeneratedFileName("");
            setMessage("⏳ Converting Excel to PDF...");

            const formData = new FormData();

            formData.append("file", file);

            const outputFileName =
                file.name.replace(/\.[^/.]+$/, "") + ".pdf";

            formData.append("outputFileName", outputFileName);

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/excel-to-pdf`,
                {
                    method: "POST",
                    body: formData,
                    credentials: "include"
                }
            );

            const result = await response.json();

            if (!response.ok) {
                throw new Error(
                    result.error || "Excel conversion failed."
                );
            }

            if (!result.fileName) {
                throw new Error(
                    "Server did not return the generated PDF filename."
                );
            }

            setGeneratedFileName(result.fileName);

            setMessage("✅ Excel converted to PDF successfully!");

            if (onConversionSuccess) {
                onConversionSuccess();
            }

        } catch (error) {

            console.error("Excel to PDF error:", error);

            setMessage(
                "❌ Conversion failed: " + error.message
            );

        } finally {

            setIsConverting(false);
        }
    };

    const handleDownload = async () => {

        if (!generatedFileName) {
            return;
        }

        try {

            setIsDownloading(true);
            setMessage("⏳ Downloading PDF...");

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/download-file/${encodeURIComponent(generatedFileName)}`,
                {
                    method: "GET",
                    credentials: "include"
                }
            );

            if (!response.ok) {

                let errorMessage = "PDF download failed.";

                try {
                    const result = await response.json();
                    errorMessage = result.error || errorMessage;
                } catch {
                    // Keep default error.
                }

                throw new Error(errorMessage);
            }

            const blob = await response.blob();

            const url = window.URL.createObjectURL(blob);

            const link = document.createElement("a");

            link.href = url;
            link.download = generatedFileName;

            document.body.appendChild(link);
            link.click();
            link.remove();

            window.URL.revokeObjectURL(url);

            setMessage("✅ PDF downloaded successfully!");

        } catch (error) {

            console.error("Excel PDF download error:", error);

            setMessage(
                "❌ Download failed: " + error.message
            );

        } finally {

            setIsDownloading(false);
        }
    };

    return (

        <div className="uploadPage">

            <div className="uploadBox">

                <div className="uploadIcon">
                    📊
                </div>

                <h2>Excel to PDF</h2>

                <p className="uploadDescription">
                    Convert your Excel spreadsheet
                    into a PDF document.
                </p>

                <div className="uploadArea">

                    <p>Select an Excel file</p>

                    <input
                        type="file"
                        accept=".xlsx"
                        onChange={handleFileChange}
                    />

                    {file && (
                        <p>
                            Selected file: <b>{file.name}</b>
                        </p>
                    )}

                    <button
                        type="button"
                        className="uploadButton"
                        onClick={handleConvert}
                        disabled={isConverting}
                    >
                        {isConverting
                            ? "⏳ Converting..."
                            : "📄 Convert to PDF"}
                    </button>

                    {message && (
                        <p>{message}</p>
                    )}

                    {generatedFileName && (

                        <div style={{ marginTop: "15px" }}>

                            <p>
                                <b>{generatedFileName}</b> is ready.
                            </p>

                            <button
                                type="button"
                                className="uploadButton"
                                onClick={handleDownload}
                                disabled={isDownloading}
                            >
                                {isDownloading
                                    ? "⏳ Downloading..."
                                    : "⬇️ Download PDF"}
                            </button>

                        </div>
                    )}

                </div>

            </div>

        </div>
    );
}

export default ExcelToPdf;
