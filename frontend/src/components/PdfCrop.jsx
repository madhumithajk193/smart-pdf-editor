
import React, { useEffect, useRef, useState } from "react";

import { Document, Page, pdfjs } from "react-pdf";

// ============================================================
// PDF.JS WORKER
// ============================================================

pdfjs.GlobalWorkerOptions.workerSrc =
    `https://unpkg.com/pdfjs-dist@${pdfjs.version}/build/pdf.worker.min.mjs`;

// ============================================================
// API CONFIGURATION
// ============================================================

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smart-pdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

// ============================================================
// COMPONENT
// ============================================================

function PdfCrop({
    pdfList = [],
    onSuccess,
    onBackHome
}) {

    // ========================================================
    // STATE
    // ========================================================

    const [selectedPdf, setSelectedPdf] = useState("");
    const [numPages, setNumPages] = useState(0);
    const [pageNumber, setPageNumber] = useState(1);
    const [pdfUrl, setPdfUrl] = useState("");

    const [cropping, setCropping] = useState(false);
    const [loadingPdf, setLoadingPdf] = useState(false);

    const [message, setMessage] = useState("");
    const [error, setError] = useState("");
    const [resultFileName, setResultFileName] = useState("");

    const [pageSize, setPageSize] = useState({
        width: 0,
        height: 0
    });

    // Crop box uses displayed page coordinates.
    const [cropBox, setCropBox] = useState(null);

    // Interaction modes: draw, move, resize.
    const [interactionMode, setInteractionMode] = useState(null);
    const [resizing, setResizing] = useState(null);

    const [dragStart, setDragStart] = useState(null);
    const [initialCropBox, setInitialCropBox] = useState(null);

    const pageContainerRef = useRef(null);

    // ========================================================
    // PDF DISPLAY SIZE
    // ========================================================

    const displayPageWidth = Math.min(
        850,
        pageSize.width || 850
    );

    const displayPageHeight =
        pageSize.width > 0
            ? (pageSize.height / pageSize.width) * displayPageWidth
            : 1100;

    // ========================================================
    // LOAD SELECTED PDF
    // ========================================================

    useEffect(() => {

        if (!selectedPdf) {
            setPdfUrl("");
            setNumPages(0);
            setPageNumber(1);
            setCropBox(null);
            setPageSize({ width: 0, height: 0 });
            return;
        }

        const url =
            `${API_BASE_URL}/api/pdfs/download/${encodeURIComponent(selectedPdf)}`;

        console.log("Loading PDF:", url);

        setPdfUrl(url);
        setPageNumber(1);
        setNumPages(0);
        setCropBox(null);
        setPageSize({ width: 0, height: 0 });

        setMessage("");
        setError("");
        setResultFileName("");

    }, [selectedPdf]);

    // ========================================================
    // PDF LOAD SUCCESS
    // ========================================================

    const handleDocumentLoadSuccess = ({ numPages }) => {
        setNumPages(numPages);
        setPageNumber(1);
        setLoadingPdf(false);
        setError("");
    };

    // ========================================================
    // PDF LOAD ERROR
    // ========================================================

    const handleDocumentLoadError = (err) => {
        console.error("PDF loading error:", err);

        setLoadingPdf(false);

        setError(
            "Unable to load PDF. Check your backend connection and guest session."
        );
    };

    // ========================================================
    // PAGE LOAD SUCCESS
    // ========================================================

    const handlePageLoadSuccess = (page) => {

        const viewport = page.getViewport({
            scale: 1
        });

        setPageSize({
            width: viewport.width,
            height: viewport.height
        });
    };

    // ========================================================
    // GET MOUSE POSITION
    // ========================================================

    const getRelativePosition = (event) => {

        if (!pageContainerRef.current) {
            return null;
        }

        const rect =
            pageContainerRef.current.getBoundingClientRect();

        const x = Math.max(
            0,
            Math.min(event.clientX - rect.left, rect.width)
        );

        const y = Math.max(
            0,
            Math.min(event.clientY - rect.top, rect.height)
        );

        return {
            x,
            y,
            width: rect.width,
            height: rect.height
        };
    };

    // ========================================================
    // START DRAWING A NEW CROP BOX
    // ========================================================

    const handlePageMouseDown = (event) => {

        if (event.button !== 0) return;

        if (event.target.closest(".cropSelection")) {
            return;
        }

        const position = getRelativePosition(event);

        if (!position) return;

        setCropBox({
            left: position.x,
            top: position.y,
            width: 0,
            height: 0
        });

        setDragStart({
            x: position.x,
            y: position.y
        });

        setInitialCropBox(null);
        setInteractionMode("draw");
        setResizing(null);

        setMessage("");
        setError("");
    };

    // ========================================================
    // START MOVING THE EXISTING CROP BOX
    // ========================================================

    const handleCropMouseDown = (event) => {

        event.stopPropagation();

        if (event.button !== 0 || !cropBox) return;

        const position = getRelativePosition(event);

        if (!position) return;

        setDragStart({
            x: position.x,
            y: position.y
        });

        setInitialCropBox({ ...cropBox });
        setInteractionMode("move");
        setResizing(null);
    };

    // ========================================================
    // START RESIZING
    // ========================================================

    const handleResizeStart = (event, direction) => {

        event.stopPropagation();

        if (event.button !== 0 || !cropBox) return;

        const position = getRelativePosition(event);

        if (!position) return;

        setDragStart({
            x: position.x,
            y: position.y
        });

        setInitialCropBox({ ...cropBox });
        setInteractionMode("resize");
        setResizing(direction);
    };

    // ========================================================
    // RESIZE CROP BOX
    // ========================================================

    const resizeCropBox = (mouseX, mouseY) => {

        if (!initialCropBox || !pageContainerRef.current) {
            return;
        }

        const container =
            pageContainerRef.current.getBoundingClientRect();

        let left = initialCropBox.left;
        let top = initialCropBox.top;

        let right =
            initialCropBox.left + initialCropBox.width;

        let bottom =
            initialCropBox.top + initialCropBox.height;

        const minSize = 20;

        if (resizing === "top-left") {
            left = Math.max(0, Math.min(mouseX, right - minSize));
            top = Math.max(0, Math.min(mouseY, bottom - minSize));
        }

        else if (resizing === "top-right") {
            right = Math.min(
                container.width,
                Math.max(mouseX, left + minSize)
            );

            top = Math.max(0, Math.min(mouseY, bottom - minSize));
        }

        else if (resizing === "bottom-left") {
            left = Math.max(0, Math.min(mouseX, right - minSize));

            bottom = Math.min(
                container.height,
                Math.max(mouseY, top + minSize)
            );
        }

        else if (resizing === "bottom-right") {
            right = Math.min(
                container.width,
                Math.max(mouseX, left + minSize)
            );

            bottom = Math.min(
                container.height,
                Math.max(mouseY, top + minSize)
            );
        }

        setCropBox({
            left,
            top,
            width: right - left,
            height: bottom - top
        });
    };

    // ========================================================
    // MOUSE MOVE
    // ========================================================

    const handleMouseMove = (event) => {

        if (!interactionMode || !dragStart) {
            return;
        }

        const position = getRelativePosition(event);

        if (!position) return;

        const dx = position.x - dragStart.x;
        const dy = position.y - dragStart.y;

        // ----------------------------------------------------
        // DRAW NEW CROP BOX
        // ----------------------------------------------------

        if (interactionMode === "draw") {

            const left = Math.min(dragStart.x, position.x);
            const top = Math.min(dragStart.y, position.y);

            setCropBox({
                left,
                top,
                width: Math.abs(dx),
                height: Math.abs(dy)
            });

            return;
        }

        // ----------------------------------------------------
        // MOVE EXISTING CROP BOX
        // ----------------------------------------------------

        if (interactionMode === "move" && initialCropBox) {

            const newLeft = Math.max(
                0,
                Math.min(
                    initialCropBox.left + dx,
                    position.width - initialCropBox.width
                )
            );

            const newTop = Math.max(
                0,
                Math.min(
                    initialCropBox.top + dy,
                    position.height - initialCropBox.height
                )
            );

            setCropBox({
                ...initialCropBox,
                left: newLeft,
                top: newTop
            });

            return;
        }

        // ----------------------------------------------------
        // RESIZE EXISTING CROP BOX
        // ----------------------------------------------------

        if (interactionMode === "resize") {
            resizeCropBox(position.x, position.y);
        }
    };

    // ========================================================
    // STOP MOUSE INTERACTION
    // ========================================================

    const handleMouseUp = () => {

        setInteractionMode(null);
        setResizing(null);
        setDragStart(null);
        setInitialCropBox(null);
    };

    // ========================================================
    // CLEAR CROP
    // ========================================================

    const handleClearCrop = () => {

        setCropBox(null);

        setMessage("");
        setError("");

        handleMouseUp();
    };

    // ========================================================
    // CROP PDF
    // ========================================================

    const handleCropPdf = async () => {

        setMessage("");
        setError("");
        setResultFileName("");

        if (!selectedPdf) {
            setError("Please select a PDF.");
            return;
        }

        if (!cropBox) {
            setError("Please select an area to crop.");
            return;
        }

        if (cropBox.width < 10 || cropBox.height < 10) {
            setError("Please select a larger area.");
            return;
        }

        if (!pageSize.width || !pageSize.height) {
            setError("PDF page size could not be detected.");
            return;
        }

        if (!pageContainerRef.current) {
            setError("PDF page is not ready.");
            return;
        }

        setCropping(true);

        try {

            // ------------------------------------------------
            // GET ACTUAL DISPLAYED PAGE SIZE
            // ------------------------------------------------

            const rect =
                pageContainerRef.current.getBoundingClientRect();

            if (!rect.width || !rect.height) {
                throw new Error("PDF page dimensions are invalid.");
            }

            // ------------------------------------------------
            // DISPLAY COORDINATES TO PDF COORDINATES
            // ------------------------------------------------

            const scaleX = pageSize.width / rect.width;
            const scaleY = pageSize.height / rect.height;

            const pdfX = cropBox.left * scaleX;

            const pdfYFromTop = cropBox.top * scaleY;

            const pdfWidth = cropBox.width * scaleX;
            const pdfHeight = cropBox.height * scaleY;

            // PDFBox uses bottom-left origin.
            const pdfY =
                pageSize.height - pdfYFromTop - pdfHeight;

            if (
                pdfX < 0 ||
                pdfY < 0 ||
                pdfWidth <= 0 ||
                pdfHeight <= 0
            ) {
                throw new Error("Invalid crop dimensions.");
            }

            // ------------------------------------------------
            // UNIQUE OUTPUT FILENAME
            // ------------------------------------------------

            const outputFileName =
                `cropped-page-${pageNumber}-${Date.now()}.pdf`;

            // ------------------------------------------------
            // REQUEST PARAMETERS
            // ------------------------------------------------

            const params = new URLSearchParams();

            params.append("pageNumber", String(pageNumber));
            params.append("x", pdfX.toFixed(2));
            params.append("y", pdfY.toFixed(2));
            params.append("width", pdfWidth.toFixed(2));
            params.append("height", pdfHeight.toFixed(2));
            params.append("outputFileName", outputFileName);

            const url =
                `${API_BASE_URL}/api/pdfs/crop/${encodeURIComponent(selectedPdf)}?${params.toString()}`;

            console.log("Crop request:", {
                url,
                pageNumber,
                x: pdfX,
                y: pdfY,
                width: pdfWidth,
                height: pdfHeight
            });

            // ------------------------------------------------
            // SEND REQUEST WITH GUEST COOKIE
            // ------------------------------------------------

            const response = await fetch(url, {
                method: "POST",
                credentials: "include"
            });

            const responseText = await response.text();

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
                    `Crop failed with status ${response.status}`
                );
            }

            // ------------------------------------------------
            // GET GENERATED FILENAME
            // ------------------------------------------------

            const generatedFileName =
                result?.fileName ||
                outputFileName;

            setResultFileName(generatedFileName);

            setMessage(
                result?.message || "PDF cropped successfully!"
            );

            if (onSuccess) {
                onSuccess();
            }

        } catch (err) {

            console.error("Crop PDF error:", err);

            setError(
                err.message || "PDF cropping failed."
            );

        } finally {

            setCropping(false);
        }
    };

    // ========================================================
    // DOWNLOAD CROPPED PDF
    // ========================================================

    const handleDownload = async () => {

        if (!resultFileName) return;

        try {

            const downloadUrl =
                `${API_BASE_URL}/api/pdfs/download-file/${encodeURIComponent(resultFileName)}`;

            const response = await fetch(downloadUrl, {
                method: "GET",
                credentials: "include"
            });

            if (!response.ok) {
                throw new Error(
                    `Download failed. HTTP ${response.status}`
                );
            }

            const blob = await response.blob();

            const blobUrl = URL.createObjectURL(blob);

            const link = document.createElement("a");

            link.href = blobUrl;
            link.download = resultFileName;

            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);

            URL.revokeObjectURL(blobUrl);

        } catch (err) {

            console.error("Download error:", err);

            setError(
                err.message || "Unable to download cropped PDF."
            );
        }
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
    // PAGE NAVIGATION
    // ========================================================

    const changePage = (newPage) => {

        setPageNumber(newPage);
        setCropBox(null);
        setPageSize({ width: 0, height: 0 });

        setMessage("");
        setError("");
    };

    // ========================================================
    // RENDER
    // ========================================================

    return (

        <div
            className="featurePage"
            onMouseMove={handleMouseMove}
            onMouseUp={handleMouseUp}
            onMouseLeave={handleMouseUp}
        >

            {/* HEADER */}

            <div className="featureHeader">

                <h1>✂️ Crop PDF</h1>

                <p>
                    Select the area you want to keep.
                    Drag and resize the crop box.
                </p>

            </div>

            <div className="featureCard">

                {/* PDF SELECT */}

                <div className="formGroup">

                    <label>Select PDF</label>

                    <select
                        value={selectedPdf}
                        onChange={(e) => setSelectedPdf(e.target.value)}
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

                {/* PAGE CONTROLS */}

                {pdfUrl && (

                    <div
                        style={{
                            display: "flex",
                            alignItems: "center",
                            justifyContent: "space-between",
                            gap: "15px",
                            marginBottom: "20px",
                            flexWrap: "wrap"
                        }}
                    >

                        <div>
                            <strong>Page:</strong>{" "}
                            {pageNumber} / {numPages || "..."}
                        </div>

                        <div style={{ display: "flex", gap: "10px" }}>

                            <button
                                type="button"
                                className="primaryButton"
                                disabled={pageNumber <= 1 || !numPages}
                                onClick={() => changePage(pageNumber - 1)}
                            >
                                ← Previous
                            </button>

                            <button
                                type="button"
                                className="primaryButton"
                                disabled={pageNumber >= numPages || !numPages}
                                onClick={() => changePage(pageNumber + 1)}
                            >
                                Next →
                            </button>

                        </div>

                    </div>

                )}

                {/* INSTRUCTIONS */}

                {pdfUrl && (

                    <div
                        style={{
                            padding: "12px 16px",
                            marginBottom: "18px",
                            borderRadius: "10px",
                            background: "rgba(59,130,246,0.08)"
                        }}
                    >
                        🖱️ <strong>Drag</strong> on the PDF to select an area.
                        <br />
                        ↔️ Drag the selected box to move it.
                        <br />
                        ⤢ Drag the corners to resize it.
                    </div>

                )}

                {/* PDF VIEWER */}

                {pdfUrl && (

                    <div
                        style={{
                            width: "100%",
                            overflowX: "auto",
                            padding: "20px 0"
                        }}
                    >

                        <div
                            style={{
                                display: "flex",
                                justifyContent: "center",
                                minWidth: `${displayPageWidth}px`
                            }}
                        >

                            <div
                                ref={pageContainerRef}
                                onMouseDown={handlePageMouseDown}
                                style={{
                                    position: "relative",
                                    width: `${displayPageWidth}px`,
                                    height: `${displayPageHeight}px`,
                                    cursor: cropBox ? "default" : "crosshair",
                                    userSelect: "none",
                                    background: "#ffffff",
                                    flexShrink: 0
                                }}
                            >

                                <Document
                                    file={{
                                        url: pdfUrl,
                                        withCredentials: true
                                    }}
                                    onLoadSuccess={handleDocumentLoadSuccess}
                                    onLoadError={handleDocumentLoadError}
                                    loading={
                                        <div
                                            style={{
                                                padding: "50px",
                                                textAlign: "center"
                                            }}
                                        >
                                            ⏳ Loading PDF...
                                        </div>
                                    }
                                    error={
                                        <div className="errorMessage">
                                            ❌ Unable to load PDF.
                                        </div>
                                    }
                                >

                                    <Page
                                        pageNumber={pageNumber}
                                        width={displayPageWidth}
                                        renderTextLayer={false}
                                        renderAnnotationLayer={false}
                                        onLoadSuccess={handlePageLoadSuccess}
                                        onRenderError={(err) => {
                                            console.error("Page render error:", err);
                                            setError("Unable to render this PDF page.");
                                        }}
                                    />

                                </Document>

                                {/* DARK OVERLAY AROUND CROP BOX */}

                                {cropBox && (

                                    <div
                                        style={{
                                            position: "absolute",
                                            inset: 0,
                                            pointerEvents: "none",
                                            zIndex: 2
                                        }}
                                    >

                                        {/* TOP */}

                                        <div
                                            style={{
                                                position: "absolute",
                                                top: 0,
                                                left: 0,
                                                right: 0,
                                                height: `${cropBox.top}px`,
                                                background: "rgba(0,0,0,0.45)"
                                            }}
                                        />

                                        {/* BOTTOM */}

                                        <div
                                            style={{
                                                position: "absolute",
                                                top: `${cropBox.top + cropBox.height}px`,
                                                left: 0,
                                                right: 0,
                                                bottom: 0,
                                                background: "rgba(0,0,0,0.45)"
                                            }}
                                        />

                                        {/* LEFT */}

                                        <div
                                            style={{
                                                position: "absolute",
                                                top: `${cropBox.top}px`,
                                                left: 0,
                                                width: `${cropBox.left}px`,
                                                height: `${cropBox.height}px`,
                                                background: "rgba(0,0,0,0.45)"
                                            }}
                                        />

                                        {/* RIGHT */}

                                        <div
                                            style={{
                                                position: "absolute",
                                                top: `${cropBox.top}px`,
                                                left: `${cropBox.left + cropBox.width}px`,
                                                right: 0,
                                                height: `${cropBox.height}px`,
                                                background: "rgba(0,0,0,0.45)"
                                            }}
                                        />

                                    </div>

                                )}

                                {/* CROP SELECTION */}

                                {cropBox && (

                                    <div
                                        className="cropSelection"
                                        onMouseDown={handleCropMouseDown}
                                        style={{
                                            position: "absolute",
                                            left: `${cropBox.left}px`,
                                            top: `${cropBox.top}px`,
                                            width: `${cropBox.width}px`,
                                            height: `${cropBox.height}px`,
                                            border: "2px solid #2563eb",
                                            boxSizing: "border-box",
                                            cursor: "move",
                                            background: "transparent",
                                            zIndex: 3
                                        }}
                                    >

                                        {/* TOP LEFT */}

                                        <span
                                            onMouseDown={(e) =>
                                                handleResizeStart(e, "top-left")
                                            }
                                            style={handleStyle("nwse-resize", "-7px", "-7px")}
                                        />

                                        {/* TOP RIGHT */}

                                        <span
                                            onMouseDown={(e) =>
                                                handleResizeStart(e, "top-right")
                                            }
                                            style={handleStyle("nesw-resize", "-7px", undefined, "-7px")}
                                        />

                                        {/* BOTTOM LEFT */}

                                        <span
                                            onMouseDown={(e) =>
                                                handleResizeStart(e, "bottom-left")
                                            }
                                            style={handleStyle("nesw-resize", undefined, "-7px", "-7px")}
                                        />

                                        {/* BOTTOM RIGHT */}

                                        <span
                                            onMouseDown={(e) =>
                                                handleResizeStart(e, "bottom-right")
                                            }
                                            style={handleStyle("nwse-resize", undefined, undefined, "-7px")}
                                        />

                                    </div>

                                )}

                            </div>

                        </div>

                    </div>

                )}

                {/* LOADING STATUS */}

                {loadingPdf && (
                    <p>Loading PDF...</p>
                )}

                {/* ERROR */}

                {error && (
                    <div className="errorMessage">
                        ❌ {error}
                    </div>
                )}

                {/* SUCCESS */}

                {message && (
                    <div className="successMessage">
                        ✅ {message}
                    </div>
                )}

                {/* ACTION BUTTONS */}

                {pdfUrl && (

                    <div
                        style={{
                            display: "flex",
                            gap: "12px",
                            marginTop: "20px",
                            flexWrap: "wrap"
                        }}
                    >

                        <button
                            type="button"
                            className="primaryButton"
                            onClick={handleCropPdf}
                            disabled={
                                cropping ||
                                !cropBox ||
                                !numPages
                            }
                        >
                            {cropping
                                ? "⏳ Cropping..."
                                : "✂️ Crop PDF"}
                        </button>

                        <button
                            type="button"
                            className="primaryButton"
                            onClick={handleClearCrop}
                            disabled={cropping || !cropBox}
                        >
                            🔄 Clear Selection
                        </button>

                    </div>

                )}

                {/* DOWNLOAD */}

                {resultFileName && (

                    <div
                        className="resultActions"
                        style={{ marginTop: "20px" }}
                    >

                        <button
                            type="button"
                            className="downloadButton"
                            onClick={handleDownload}
                        >
                            ⬇️ Download Cropped PDF
                        </button>

                        <p className="resultFileName">
                            📄 {resultFileName}
                        </p>

                    </div>

                )}

                {/* BACK BUTTON */}

                {onBackHome && (
                    <div style={{ marginTop: "20px" }}>
                        <button
                            type="button"
                            className="primaryButton"
                            onClick={handleBackHome}
                        >
                            ← Back Home
                        </button>
                    </div>
                )}

            </div>

        </div>
    );
}

// ============================================================
// CROP HANDLE STYLE
// ============================================================

function handleStyle(cursor, top, left, right) {

    return {
        position: "absolute",
        width: "14px",
        height: "14px",
        top,
        left,
        right,
        bottom: top === undefined ? "-7px" : undefined,
        background: "#ffffff",
        border: "2px solid #2563eb",
        borderRadius: "50%",
        cursor,
        boxSizing: "border-box"
    };
}

export default PdfCrop;
