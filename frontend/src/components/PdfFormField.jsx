
import React, { useState } from "react";

const API_BASE_URL = (
    import.meta.env.VITE_API_URL ||
    "https://smartpdf-editor-backend.onrender.com"
).replace(/\/+$/, "");

export default function PdfFormField({ onConversionSuccess }) {

    const [selectedPdf, setSelectedPdf] = useState("");
    const [fieldName, setFieldName] = useState("");
    const [fieldType, setFieldType] = useState("TEXT");

    const [pageNumber, setPageNumber] = useState(1);
    const [x, setX] = useState(50);
    const [y, setY] = useState(100);
    const [width, setWidth] = useState(150);
    const [height, setHeight] = useState(25);

    const [fieldValue, setFieldValue] = useState("");
    const [outputFileName, setOutputFileName] =
        useState("filled-form.pdf");

    const [signatureImage, setSignatureImage] = useState("");
    const [signatureFileName, setSignatureFileName] = useState("");

    const [createdField, setCreatedField] = useState(null);
    const [resultFileName, setResultFileName] = useState("");

    const [loading, setLoading] = useState(false);
    const [message, setMessage] = useState("");
    const [error, setError] = useState("");

    // =====================================================
    // API RESPONSE
    // =====================================================

    const getResponseData = async (response) => {

        const data = await response.json().catch(() => ({}));

        if (!response.ok) {
            throw new Error(
                data.message || `Request failed (${response.status})`
            );
        }

        return data;
    };

    // =====================================================
    // RESET FORM
    // =====================================================

    const resetField = () => {
        setCreatedField(null);
        setFieldValue("");
        setResultFileName("");
    };

    // =====================================================
    // SIGNATURE UPLOAD
    // =====================================================

    const handleSignatureUpload = (event) => {

        const file = event.target.files?.[0];

        if (!file) return;

        if (!["image/png", "image/jpeg"].includes(file.type)) {
            setError("Please select a PNG or JPEG signature image.");
            event.target.value = "";
            return;
        }

        if (file.size > 5 * 1024 * 1024) {
            setError("Signature image must be smaller than 5 MB.");
            event.target.value = "";
            return;
        }

        const reader = new FileReader();

        reader.onload = () => {

            if (typeof reader.result !== "string") {
                setError("Unable to read signature image.");
                return;
            }

            setSignatureImage(reader.result);
            setSignatureFileName(file.name);
            setError("");
            setMessage("Signature uploaded successfully.");
        };

        reader.onerror = () => {
            setError("Unable to read signature image.");
        };

        reader.readAsDataURL(file);
    };

    const removeSignature = () => {
        setSignatureImage("");
        setSignatureFileName("");
    };

    // =====================================================
    // CREATE FORM FIELD
    // =====================================================

    const handleCreateField = async (event) => {

        event.preventDefault();

        setError("");
        setMessage("");
        resetField();

        if (!selectedPdf || Number(selectedPdf) <= 0) {
            setError("Please enter a valid PDF ID.");
            return;
        }

        if (!fieldName.trim()) {
            setError("Please enter a field name.");
            return;
        }

        if (
            !Number.isInteger(Number(pageNumber)) ||
            Number(pageNumber) < 1
        ) {
            setError("Please enter a valid page number.");
            return;
        }

        if (
            !Number.isFinite(Number(x)) ||
            !Number.isFinite(Number(y)) ||
            !Number.isFinite(Number(width)) ||
            !Number.isFinite(Number(height)) ||
            Number(x) < 0 ||
            Number(y) < 0 ||
            Number(width) <= 0 ||
            Number(height) <= 0
        ) {
            setError("Please enter valid field coordinates and dimensions.");
            return;
        }

        const params = new URLSearchParams({
            fieldName: fieldName.trim(),
            fieldType,
            pageNumber: String(pageNumber),
            x: String(x),
            y: String(y),
            width: String(width),
            height: String(height)
        });

        setLoading(true);

        try {

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/form-fields/${selectedPdf}?${params}`,
                {
                    method: "POST",
                    credentials: "include"
                }
            );

            const data = await getResponseData(response);

            setCreatedField(data);
            setMessage("Form field created successfully.");

        } catch (err) {

            setError(err.message || "Unable to create form field.");

        } finally {

            setLoading(false);
        }
    };

    // =====================================================
    // FILL PDF
    // =====================================================

    const handleFillPdf = async (event) => {

        event.preventDefault();

        setError("");
        setMessage("");
        setResultFileName("");

        if (!selectedPdf || Number(selectedPdf) <= 0) {
            setError("Please enter a valid PDF ID.");
            return;
        }

        if (!createdField && !signatureImage) {
            setError("Create a form field or upload a signature first.");
            return;
        }

        if (createdField && !signatureImage && !fieldValue.trim()) {
            setError("Please enter a value for your form field.");
            return;
        }

        const requestData = {
            fields: createdField
                ? [{
                    id: createdField.id,
                    fieldName: createdField.fieldName,
                    fieldType: createdField.fieldType,
                    fieldValue: fieldValue,
                    pageNumber: createdField.pageNumber,
                    x: createdField.x,
                    y: createdField.y,
                    width: createdField.width,
                    height: createdField.height
                }]
                : [],
            signatureImage: signatureImage || null,
            outputFileName: outputFileName.trim() || "filled-form.pdf"
        };

        setLoading(true);

        try {

            const response = await fetch(
                `${API_BASE_URL}/api/pdfs/form-fields/fill/${selectedPdf}`,
                {
                    method: "POST",
                    credentials: "include",
                    headers: {
                        "Content-Type": "application/json"
                    },
                    body: JSON.stringify(requestData)
                }
            );

            const data = await getResponseData(response);

            if (!data.fileName) {
                throw new Error("Backend did not return the generated PDF filename.");
            }

            setResultFileName(data.fileName);

            setMessage(
                data.message || "PDF filled successfully."
            );

            if (onConversionSuccess) {
                onConversionSuccess();
            }

        } catch (err) {

            setError(err.message || "Unable to fill PDF.");

        } finally {

            setLoading(false);
        }
    };

    // =====================================================
    // DOWNLOAD GENERATED PDF
    // =====================================================

    const handleDownload = async () => {

        if (!resultFileName) {
            setError("No generated PDF is available.");
            return;
        }

        setLoading(true);
        setError("");

        try {

            const downloadUrl =
                `${API_BASE_URL}/api/pdfs/download-file/` +
                encodeURIComponent(resultFileName);

            const response = await fetch(downloadUrl, {
                method: "GET",
                credentials: "include"
            });

            if (!response.ok) {
                throw new Error(
                    "Unable to download PDF. Please try again."
                );
            }

            const blob = await response.blob();

            const url = window.URL.createObjectURL(blob);
            const link = document.createElement("a");

            link.href = url;
            link.download = resultFileName;

            document.body.appendChild(link);
            link.click();
            link.remove();

            window.URL.revokeObjectURL(url);

            setMessage("PDF downloaded successfully.");

        } catch (err) {

            setError(err.message || "Download failed.");

        } finally {

            setLoading(false);
        }
    };

    // =====================================================
    // USER INTERFACE
    // =====================================================

    return (

        <div className="max-w-3xl mx-auto p-6 bg-white rounded-xl shadow-lg">

            <h2 className="text-2xl font-bold mb-2">
                PDF Form Filler
            </h2>

            <p className="text-gray-600 mb-6">
                Create custom PDF fields, enter information,
                and add your signature.
            </p>

            {message && (
                <div className="mb-4 p-3 rounded bg-green-100 text-green-800">
                    {message}
                </div>
            )}

            {error && (
                <div className="mb-4 p-3 rounded bg-red-100 text-red-700">
                    {error}
                </div>
            )}

            {/* PDF ID */}

            <div className="mb-5">

                <label className="block font-semibold mb-2">
                    PDF ID
                </label>

                <input
                    type="number"
                    min="1"
                    value={selectedPdf}
                    onChange={(e) => {
                        setSelectedPdf(e.target.value);
                        resetField();
                    }}
                    placeholder="Enter uploaded PDF ID"
                    className="w-full border rounded-lg p-3"
                />

            </div>

            {/* CREATE FIELD */}

            <form onSubmit={handleCreateField}>

                <h3 className="text-lg font-bold mb-4">
                    Create Custom Form Field
                </h3>

                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">

                    <div>

                        <label className="block mb-1 font-medium">
                            Field Name / PDF Label
                        </label>

                        <input
                            value={fieldName}
                            onChange={(e) => setFieldName(e.target.value)}
                            placeholder="Employee Name"
                            className="w-full border rounded-lg p-3"
                            required
                        />

                    </div>

                    <div>

                        <label className="block mb-1 font-medium">
                            Field Type
                        </label>

                        <select
                            value={fieldType}
                            onChange={(e) => {
                                setFieldType(e.target.value);
                                setFieldValue("");
                            }}
                            className="w-full border rounded-lg p-3"
                        >
                            <option value="TEXT">Text</option>
                            <option value="CHECKBOX">Checkbox</option>
                        </select>

                    </div>

                    <div>

                        <label className="block mb-1 font-medium">
                            Page Number
                        </label>

                        <input
                            type="number"
                            min="1"
                            value={pageNumber}
                            onChange={(e) => setPageNumber(Number(e.target.value))}
                            className="w-full border rounded-lg p-3"
                            required
                        />

                    </div>

                    <div>

                        <label className="block mb-1 font-medium">
                            X Position (PDF points)
                        </label>

                        <input
                            type="number"
                            min="0"
                            value={x}
                            onChange={(e) => setX(Number(e.target.value))}
                            className="w-full border rounded-lg p-3"
                            required
                        />

                    </div>

                    <div>

                        <label className="block mb-1 font-medium">
                            Y Position (PDF points from top)
                        </label>

                        <input
                            type="number"
                            min="0"
                            value={y}
                            onChange={(e) => setY(Number(e.target.value))}
                            className="w-full border rounded-lg p-3"
                            required
                        />

                    </div>

                    <div>

                        <label className="block mb-1 font-medium">
                            Width (PDF points)
                        </label>

                        <input
                            type="number"
                            min="1"
                            value={width}
                            onChange={(e) => setWidth(Number(e.target.value))}
                            className="w-full border rounded-lg p-3"
                            required
                        />

                    </div>

                    <div>

                        <label className="block mb-1 font-medium">
                            Height (PDF points)
                        </label>

                        <input
                            type="number"
                            min="1"
                            value={height}
                            onChange={(e) => setHeight(Number(e.target.value))}
                            className="w-full border rounded-lg p-3"
                            required
                        />

                    </div>

                </div>

                <button
                    type="submit"
                    disabled={loading}
                    className="mt-5 w-full bg-blue-600 hover:bg-blue-700 text-white p-3 rounded-lg disabled:opacity-50"
                >
                    {loading ? "Creating..." : "Create Form Field"}
                </button>

            </form>

            {/* FIELD VALUE */}

            {createdField && (

                <div className="mt-6 p-4 border rounded-lg bg-gray-50">

                    <h3 className="font-bold mb-3">
                        Enter Field Value
                    </h3>

                    <p className="text-sm text-gray-600 mb-3">
                        Created field: {createdField.fieldName}
                    </p>

                    {fieldType === "CHECKBOX" ? (

                        <label className="flex items-center gap-2">

                            <input
                                type="checkbox"
                                checked={fieldValue === "true"}
                                onChange={(e) =>
                                    setFieldValue(
                                        e.target.checked ? "true" : "false"
                                    )
                                }
                            />

                            Checked

                        </label>

                    ) : (

                        <input
                            type="text"
                            value={fieldValue}
                            onChange={(e) => setFieldValue(e.target.value)}
                            placeholder="Enter field value"
                            className="w-full border rounded-lg p-3"
                        />

                    )}

                </div>

            )}

            {/* SIGNATURE */}

            <div className="mt-6">

                <h3 className="font-bold mb-3">
                    Employee Signature
                </h3>

                <input
                    type="file"
                    accept="image/png,image/jpeg"
                    onChange={handleSignatureUpload}
                    className="w-full border rounded-lg p-3"
                />

                {signatureFileName && (

                    <div className="mt-3">

                        <p className="text-sm text-gray-600">
                            {signatureFileName}
                        </p>

                        <img
                            src={signatureImage}
                            alt="Signature preview"
                            className="mt-2 max-h-24 border rounded p-2"
                        />

                        <button
                            type="button"
                            onClick={removeSignature}
                            className="mt-2 text-red-600 underline"
                        >
                            Remove Signature
                        </button>

                    </div>

                )}

            </div>

            {/* OUTPUT FILE NAME */}

            <div className="mt-6">

                <label className="block font-medium mb-2">
                    Output PDF Name
                </label>

                <input
                    type="text"
                    value={outputFileName}
                    onChange={(e) => setOutputFileName(e.target.value)}
                    className="w-full border rounded-lg p-3"
                />

            </div>

            {/* FILL PDF */}

            <button
                type="button"
                onClick={handleFillPdf}
                disabled={loading}
                className="mt-6 w-full bg-green-600 hover:bg-green-700 text-white p-3 rounded-lg disabled:opacity-50"
            >
                {loading ? "Processing PDF..." : "Fill PDF"}
            </button>

            {/* DOWNLOAD */}

            {resultFileName && (

                <button
                    type="button"
                    onClick={handleDownload}
                    disabled={loading}
                    className="mt-4 w-full bg-purple-600 hover:bg-purple-700 text-white p-3 rounded-lg disabled:opacity-50"
                >
                    Download Filled PDF
                </button>

            )}

        </div>
    );
}
