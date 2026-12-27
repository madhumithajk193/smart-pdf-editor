
import React, { useState } from "react";

const API_BASE =
  "https://smart-pdf-editor-backend.onrender.com";

function PdfPrint({ pdfList = [] }) {

  const [selectedPdfId, setSelectedPdfId] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const getPdfName = (pdf) =>
    pdf.fileName ||
    pdf.filename ||
    pdf.name ||
    `PDF ${pdf.id}`;

  const printPdf = async () => {

    if (!selectedPdfId) {
      setError("Please select a PDF.");
      return;
    }

    setError("");
    setLoading(true);

    try {

      // Open a blank tab immediately to avoid popup blocking.
      const printWindow = window.open("", "_blank");

      if (!printWindow) {
        throw new Error(
          "Popup blocked. Please allow popups for this website."
        );
      }

      const response = await fetch(
        `${API_BASE}/api/pdf-print/${selectedPdfId}`,
        {
          method: "GET",
          credentials: "include"
        }
      );

      if (!response.ok) {
        printWindow.close();

        throw new Error(
          response.status === 404
            ? "PDF not found or access denied."
            : `Unable to load PDF. Error: ${response.status}`
        );
      }

      const pdfBlob = await response.blob();

      const pdfUrl = URL.createObjectURL(pdfBlob);

      printWindow.location.href = pdfUrl;

      printWindow.onload = () => {
        printWindow.focus();
        printWindow.print();
      };

      // Keep the object URL available while the PDF tab is open.
      printWindow.addEventListener("beforeunload", () => {
        URL.revokeObjectURL(pdfUrl);
      });

    } catch (err) {

      console.error("PDF Print Error:", err);

      setError(
        err.message || "Unable to print PDF."
      );

    } finally {

      setLoading(false);

    }
  };

  return (
    <div className="pdf-print-container">

      <h2>Print PDF</h2>

      <p>Select a PDF document to print.</p>

      <select
        value={selectedPdfId}
        onChange={(e) => {
          setSelectedPdfId(e.target.value);
          setError("");
        }}
      >
        <option value="">
          Select PDF
        </option>

        {pdfList.map((pdf) => (
          <option
            key={pdf.id}
            value={pdf.id}
          >
            {getPdfName(pdf)}
          </option>
        ))}
      </select>

      <button
        type="button"
        onClick={printPdf}
        disabled={loading || !selectedPdfId}
      >
        {loading ? "Loading PDF..." : "Print PDF"}
      </button>

      {error && (
        <p style={{ color: "red" }}>
          {error}
        </p>
      )}

    </div>
  );
}

export default PdfPrint;
