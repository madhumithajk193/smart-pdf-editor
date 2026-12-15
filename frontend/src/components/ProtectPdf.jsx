
import { useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

function ProtectPdf({ pdfList = [], onProtectSuccess }) {

    const [selectedPdf, setSelectedPdf] = useState("");
    const [password, setPassword] = useState("");
    const [outputFileName, setOutputFileName] =
        useState("protected.pdf");

    const [message, setMessage] = useState("");
    const [protectedFileName, setProtectedFileName] =
        useState("");

    const [isProtecting, setIsProtecting] = useState(false);
    const [isDownloading, setIsDownloading] = useState(false);

    const handleProtect = async () => {

        if (!selectedPdf) {
            setMessage("❌ Please select a PDF.");
            return;
        }

        if (!password.trim()) {
            setMessage("❌ Please enter a password.");
            return;
        }

        let fileName = outputFileName.trim();

        if (!fileName) {
            fileName = "protected.pdf";
        }

        if (!fileName.toLowerCase().endsWith(".pdf")) {
            fileName += ".pdf";
        }

        try {

            setIsProtecting(true);
            setProtectedFileName("");
            setMessage("⏳ Protecting PDF...");

            const formData = new FormData();

            formData.append("password", password);
            formData.append("outputFileName", fileName);

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/protect/${selectedPdf}`,
                {
                    method: "POST",
                    body: formData,
                    credentials: "include"
                }
            );

            const result = await response.json();

            if (!response.ok) {
                throw new Error(
                    result.error || "PDF protection failed."
                );
            }

            if (!result.fileName) {
                throw new Error(
                    "Server did not return the protected filename."
                );
            }

            setProtectedFileName(result.fileName);

            setMessage("✅ PDF protected successfully!");

            if (onProtectSuccess) {
                onProtectSuccess();
            }

        } catch (error) {

            console.error("Protect PDF error:", error);

            setMessage(
                "❌ Error protecting PDF: " + error.message
            );

            setProtectedFileName("");

        } finally {

            setIsProtecting(false);
        }
    };

    const handleDownload = async () => {

        if (!protectedFileName) {
            return;
        }

        try {

            setIsDownloading(true);
            setMessage("⏳ Downloading protected PDF...");

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/download-file/${encodeURIComponent(protectedFileName)}`,
                {
                    method: "GET",
                    credentials: "include"
                }
            );

            if (!response.ok) {

                let errorMessage = "Download failed.";

                try {
                    const result = await response.json();
                    errorMessage = result.error || errorMessage;
                } catch {
                    // Keep default error.
                }

                throw new Error(errorMessage);
            }

            const blob = await response.blob();

            const downloadUrl = window.URL.createObjectURL(blob);

            const link = document.createElement("a");

            link.href = downloadUrl;
            link.download = protectedFileName;

            document.body.appendChild(link);
            link.click();
            link.remove();

            window.URL.revokeObjectURL(downloadUrl);

            setMessage("✅ Protected PDF downloaded successfully!");

        } catch (error) {

            console.error("Download error:", error);

            setMessage(
                "❌ Download failed: " + error.message
            );

        } finally {

            setIsDownloading(false);
        }
    };

    return (

        <div className="protectContainer">

            <div className="protectHeader">

                <h2>🔐 Protect PDF</h2>

                <p>
                    Add a password to protect your PDF.
                </p>

            </div>

            <select
                value={selectedPdf}
                onChange={(e) => setSelectedPdf(e.target.value)}
            >

                <option value="">
                    Select PDF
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

            <br />
            <br />

            <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Enter password"
            />

            <br />
            <br />

            <input
                type="text"
                value={outputFileName}
                onChange={(e) => setOutputFileName(e.target.value)}
                placeholder="Output file name"
            />

            <br />
            <br />

            <button
                type="button"
                onClick={handleProtect}
                disabled={isProtecting}
            >
                {isProtecting
                    ? "⏳ Protecting..."
                    : "🔐 Protect PDF"}
            </button>

            {message && (
                <p>{message}</p>
            )}

            {protectedFileName && (

                <div>

                    <p>
                        <b>{protectedFileName}</b> is ready.
                    </p>

                    <button
                        type="button"
                        onClick={handleDownload}
                        disabled={isDownloading}
                    >
                        {isDownloading
                            ? "⏳ Downloading..."
                            : "⬇ Download Protected PDF"}
                    </button>

                </div>

            )}

        </div>
    );
}

export default ProtectPdf;
