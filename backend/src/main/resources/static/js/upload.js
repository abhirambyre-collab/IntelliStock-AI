/**
 * Handles Phase 4 dataset upload/validation/preview AND Phase 5 dataset processing,
 * processing summary/status/history, and viewing stored products & sales records.
 */

document.addEventListener("DOMContentLoaded", () => {
    const dropzone = document.getElementById("uploadDropzone");
    const fileInput = document.getElementById("datasetFileInput");
    const browseBtn = document.getElementById("browseFileBtn");
    const datasetNameInput = document.getElementById("datasetNameInput");
    const selectedCard = document.getElementById("selectedFileCard");
    const selectedName = document.getElementById("selectedFileName");
    const selectedMeta = document.getElementById("selectedFileMeta");
    const clearBtn = document.getElementById("clearFileBtn");
    const uploadBtn = document.getElementById("uploadValidateBtn");
    const processBtn = document.getElementById("processDatasetBtn");
    const processingStatusBadge = document.getElementById("processingStatusBadge");
    const statusAlert = document.getElementById("uploadStatusAlert");

    const progressWrapper = document.getElementById("uploadProgressWrapper");
    const progressLabel = document.getElementById("uploadProgressLabel");
    const progressPercent = document.getElementById("uploadProgressPercent");
    const progressBar = document.getElementById("uploadProgressBar");
    const refreshDatasetsBtn = document.getElementById("refreshDatasetsBtn");

    const salesPrevBtn = document.getElementById("salesPrevBtn");
    const salesNextBtn = document.getElementById("salesNextBtn");

    let chosenFile = null;
    let currentDatasetId = getActiveDatasetId();
    let currentSalesPage = 0;
    const salesPageSize = 25;

    function setFile(file) {
        hideAlert();
        if (!file) {
            chosenFile = null;
            selectedCard.classList.add("d-none");
            selectedCard.classList.remove("d-flex");
            uploadBtn.disabled = true;
            return;
        }
        const ext = file.name.split(".").pop().toLowerCase();
        if (!["csv", "xlsx", "xls"].includes(ext)) {
            showAlert("Unsupported file format. Please choose a .csv, .xlsx, or .xls file.", "danger");
            showToast("Unsupported file format.", "error");
            return;
        }
        const maxBytes = 200 * 1024 * 1024;
        if (file.size > maxBytes) {
            showAlert("File exceeds the 200 MB upload limit. Please upload a smaller dataset.", "danger");
            showToast("File exceeds 200 MB limit.", "error");
            return;
        }
        chosenFile = file;
        selectedName.textContent = file.name;
        selectedMeta.textContent = `${(file.size / 1024).toFixed(1)} KB • ${ext.toUpperCase()}`;
        selectedCard.classList.remove("d-none");
        selectedCard.classList.add("d-flex");
        uploadBtn.disabled = false;
    }

    function showAlert(message, type) {
        statusAlert.className = `alert alert-${type} mb-3`;
        statusAlert.textContent = message;
    }

    function hideAlert() {
        statusAlert.className = "alert d-none mb-3";
        statusAlert.textContent = "";
    }

    function updateProgress(percent, labelText) {
        progressWrapper.classList.remove("d-none");
        progressBar.style.width = `${percent}%`;
        progressPercent.textContent = `${percent}%`;
        if (labelText) progressLabel.textContent = labelText;
    }

    function resetProgress() {
        progressWrapper.classList.add("d-none");
        progressBar.style.width = "0%";
        progressPercent.textContent = "0%";
    }

    browseBtn.addEventListener("click", () => fileInput.click());
    fileInput.addEventListener("change", (e) => setFile(e.target.files[0]));
    clearBtn.addEventListener("click", () => {
        fileInput.value = "";
        setFile(null);
    });

    dropzone.addEventListener("dragover", (e) => {
        e.preventDefault();
        dropzone.classList.add("drag-over");
    });
    dropzone.addEventListener("dragleave", () => dropzone.classList.remove("drag-over"));
    dropzone.addEventListener("drop", (e) => {
        e.preventDefault();
        dropzone.classList.remove("drag-over");
        if (e.dataTransfer.files.length > 0) {
            setFile(e.dataTransfer.files[0]);
        }
    });

    uploadBtn.addEventListener("click", async () => {
        if (!chosenFile) return;

        hideAlert();
        uploadBtn.disabled = true;
        updateProgress(0, "Uploading file to server...");

        const formData = new FormData();
        formData.append("file", chosenFile);
        const customName = datasetNameInput.value.trim();
        if (customName) {
            formData.append("datasetName", customName);
        }

        try {
            const result = await uploadFormDataWithProgress("/api/datasets/upload", formData, (pct) => {
                const label = pct < 100 ? "Uploading file..." : "Validating columns and rows...";
                updateProgress(pct, label);
            });

            currentDatasetId = result.dataset.id;
            setActiveDatasetId(currentDatasetId);
            updateProcessButtonState(result.dataset.status);

            showAlert(
                `Dataset "${result.dataset.datasetName}" uploaded and validated (${result.dataset.validRows} valid rows). Click "Process Dataset" to store cleaned records in MySQL.`,
                "success"
            );
            showToast("Dataset uploaded and validated!", "success");

            renderPreview(result);
            resetProcessingView();
            await loadDatasetsTable();
            if (window.refreshDatasetSelector) {
                await window.refreshDatasetSelector(currentDatasetId);
            }
        } catch (err) {
            showAlert(err.message || "Dataset upload failed.", "danger");
            showToast(err.message || "Upload failed.", "error");
        } finally {
            uploadBtn.disabled = !chosenFile;
            setTimeout(resetProgress, 1200);
        }
    });

    processBtn.addEventListener("click", async () => {
        if (!currentDatasetId) {
            showToast("Please upload or select a dataset first.", "warning");
            return;
        }
        await runDatasetProcessing(currentDatasetId);
    });

    salesPrevBtn.addEventListener("click", () => {
        if (currentSalesPage > 0 && currentDatasetId) {
            loadStoredSales(currentDatasetId, currentSalesPage - 1);
        }
    });

    salesNextBtn.addEventListener("click", () => {
        if (currentDatasetId) {
            loadStoredSales(currentDatasetId, currentSalesPage + 1);
        }
    });

    refreshDatasetsBtn.addEventListener("click", loadDatasetsTable);

    window.addEventListener("datasetChanged", (e) => {
        const selectedId = e.detail?.datasetId;
        if (selectedId && String(selectedId) !== String(currentDatasetId)) {
            loadPreviewAndProcessingState(selectedId);
        }
    });

    async function runDatasetProcessing(datasetId) {
        const summarySection = document.getElementById("processingSummarySection");
        const progressBox = document.getElementById("processingProgressBox");
        const msgAlert = document.getElementById("processingMessageAlert");

        summarySection.classList.remove("d-none");
        progressBox.classList.remove("d-none");
        msgAlert.className = "alert d-none mb-3";
        processBtn.disabled = true;
        updateProcessingStatusBadge("PROCESSING");

        try {
            const summary = await apiRequest(`/api/datasets/${datasetId}/process`, { method: "POST" });
            renderProcessingSummary(summary);
            await loadStoredDataTabs(datasetId);
            await loadDatasetsTable();
            showToast("Dataset cleaned and stored in MySQL!", "success");
        } catch (err) {
            msgAlert.className = "alert alert-danger mb-3";
            msgAlert.textContent = err.message || "Dataset processing failed.";
            updateProcessingStatusBadge("FAILED");
            showToast(err.message || "Dataset processing failed.", "error");
            await loadProcessingStatusAndData(datasetId);
        } finally {
            progressBox.classList.add("d-none");
        }
    }

    async function loadDatasetsTable() {
        const emptyState = document.getElementById("datasetsEmptyState");
        const wrapper = document.getElementById("datasetsTableWrapper");
        const tbody = document.getElementById("datasetsTableBody");

        try {
            const datasets = await apiRequest("/api/datasets");
            if (!Array.isArray(datasets) || datasets.length === 0) {
                emptyState.classList.remove("d-none");
                wrapper.classList.add("d-none");
                processBtn.disabled = true;
                processingStatusBadge.classList.add("d-none");
                return;
            }

            emptyState.classList.add("d-none");
            wrapper.classList.remove("d-none");

            tbody.innerHTML = datasets.map((ds) => {
                const statusBadge = getStatusBadge(ds.status);
                const uploadedStr = ds.uploadedAt ? new Date(ds.uploadedAt).toLocaleString() : "—";
                const canProcess = ds.status === "UPLOADED" || ds.status === "FAILED";
                return `
                    <tr>
                        <td class="fw-semibold">#${ds.id}</td>
                        <td>${escapeHtml(ds.datasetName)}</td>
                        <td class="text-muted small">${escapeHtml(ds.originalFilename)}</td>
                        <td><span class="badge badge-soft-info">${escapeHtml(ds.fileType)}</span></td>
                        <td class="text-end">${formatNumber(ds.validRows)} / ${formatNumber(ds.totalRows)}</td>
                        <td>${statusBadge}</td>
                        <td class="small text-muted">${escapeHtml(uploadedStr)}</td>
                        <td class="text-end text-nowrap">
                            <button type="button" class="btn btn-outline-primary btn-sm me-1 preview-ds-btn" data-id="${ds.id}">
                                <i class="bi bi-eye"></i> Preview
                            </button>
                            ${canProcess ? `
                            <button type="button" class="btn btn-outline-success btn-sm me-1 process-ds-btn" data-id="${ds.id}">
                                <i class="bi bi-database-gear"></i> Process
                            </button>` : ""}
                            <button type="button" class="btn btn-outline-danger btn-sm delete-ds-btn" data-id="${ds.id}">
                                <i class="bi bi-trash"></i>
                            </button>
                        </td>
                    </tr>
                `;
            }).join("");

            tbody.querySelectorAll(".preview-ds-btn").forEach((btn) => {
                btn.addEventListener("click", () => loadPreviewAndProcessingState(btn.dataset.id));
            });

            tbody.querySelectorAll(".process-ds-btn").forEach((btn) => {
                btn.addEventListener("click", async () => {
                    await loadPreviewAndProcessingState(btn.dataset.id);
                    await runDatasetProcessing(btn.dataset.id);
                });
            });

            tbody.querySelectorAll(".delete-ds-btn").forEach((btn) => {
                btn.addEventListener("click", () => deleteDatasetById(btn.dataset.id));
            });

            const activeDs = datasets.find((d) => String(d.id) === String(currentDatasetId));
            if (activeDs) {
                updateProcessButtonState(activeDs.status);
            }
        } catch (err) {
            showToast(err.message || "Failed to load uploaded datasets.", "error");
        }
    }

    async function loadPreviewAndProcessingState(id) {
        setGlobalLoading(true, `Loading dataset #${id}...`);
        try {
            const preview = await apiRequest(`/api/datasets/${id}/preview`);
            currentDatasetId = id;
            setActiveDatasetId(id);
            renderPreview(preview);
            updateProcessButtonState(preview.dataset.status);
            await loadProcessingStatusAndData(id);
            if (window.refreshDatasetSelector) {
                await window.refreshDatasetSelector(id);
            }
        } catch (err) {
            showToast(err.message || "Unable to load dataset preview.", "error");
        } finally {
            setGlobalLoading(false);
        }
    }

    async function loadProcessingStatusAndData(datasetId) {
        try {
            const summary = await apiRequest(`/api/datasets/${datasetId}/processing-summary`);
            if (summary.processingStatus !== "NOT_STARTED") {
                renderProcessingSummary(summary);
                if (summary.datasetStatus === "PROCESSED" || summary.datasetStatus === "ANALYZED") {
                    await loadStoredDataTabs(datasetId);
                } else {
                    document.getElementById("storedRecordsSection").classList.add("d-none");
                }
            } else {
                resetProcessingView();
            }
        } catch (_) {
            resetProcessingView();
        }
    }

    async function loadStoredDataTabs(datasetId) {
        document.getElementById("storedRecordsSection").classList.remove("d-none");
        currentSalesPage = 0;
        await Promise.all([
            loadStoredProducts(datasetId),
            loadStoredSales(datasetId, 0),
            loadProcessingHistory(datasetId)
        ]);
    }

    async function loadStoredProducts(datasetId) {
        const products = await apiRequest(`/api/datasets/${datasetId}/products`);
        document.getElementById("storedProductsCount").textContent = formatNumber(products.length);
        const tbody = document.getElementById("storedProductsBody");
        tbody.innerHTML = products.map((p) => `
            <tr>
                <td><code>${escapeHtml(p.productCode)}</code></td>
                <td class="fw-medium">${escapeHtml(p.productName)}</td>
                <td><span class="badge text-bg-light border">${escapeHtml(p.category)}</span></td>
                <td class="text-end">${formatCurrency(p.unitPrice)}</td>
                <td class="text-end">${formatNumber(p.currentStock)}</td>
                <td class="text-end">${formatNumber(p.supplierLeadTime)}</td>
            </tr>
        `).join("");
    }

    async function loadStoredSales(datasetId, page) {
        const paged = await apiRequest(`/api/datasets/${datasetId}/sales?page=${page}&size=${salesPageSize}`);
        currentSalesPage = paged.page;
        document.getElementById("storedSalesCount").textContent = formatNumber(paged.totalElements);

        const tbody = document.getElementById("storedSalesBody");
        tbody.innerHTML = (paged.records || []).map((r) => `
            <tr>
                <td>${escapeHtml(r.saleDate)}</td>
                <td><code>${escapeHtml(r.productCode)}</code></td>
                <td>${escapeHtml(r.productName)}</td>
                <td>${escapeHtml(r.category)}</td>
                <td class="text-end">${formatNumber(r.quantitySold)}</td>
                <td class="text-end">${formatCurrency(r.unitPrice)}</td>
                <td class="text-end fw-medium">${formatCurrency(r.revenue)}</td>
                <td class="text-end">${r.stockSnapshot !== null ? formatNumber(r.stockSnapshot) : "—"}</td>
            </tr>
        `).join("");

        const totalPages = Math.max(1, paged.totalPages);
        document.getElementById("salesPaginationInfo").textContent =
            `Page ${paged.page + 1} of ${totalPages} (${formatNumber(paged.totalElements)} total records)`;
        salesPrevBtn.disabled = paged.page <= 0;
        salesNextBtn.disabled = paged.page + 1 >= totalPages;
    }

    async function loadProcessingHistory(datasetId) {
        const historyList = await apiRequest(`/api/datasets/${datasetId}/processing-history`);
        const tbody = document.getElementById("processingHistoryBody");
        tbody.innerHTML = historyList.map((h) => {
            const started = h.startedAt ? new Date(h.startedAt).toLocaleString() : "—";
            return `
                <tr>
                    <td class="small text-muted">${escapeHtml(started)}</td>
                    <td>${getStatusBadge(h.status)}</td>
                    <td class="text-end">${formatNumber(h.totalRecordsProcessed)}</td>
                    <td class="text-end">${formatNumber(h.storedRecordsCount)}</td>
                    <td class="text-end">${formatNumber(h.duplicateRecordsCount)}</td>
                    <td class="text-end">${formatNumber(h.rejectedRecordsCount)}</td>
                    <td class="small">${escapeHtml(h.message)}</td>
                </tr>
            `;
        }).join("");
    }

    function renderProcessingSummary(summary) {
        document.getElementById("processingSummarySection").classList.remove("d-none");
        document.getElementById("processingMetricsRow").classList.remove("d-none");

        const badge = document.getElementById("procSummaryBadge");
        badge.textContent = summary.processingStatus;
        badge.className = summary.processingStatus === "COMPLETED" ? "badge badge-soft-success" : "badge badge-soft-danger";

        const msgAlert = document.getElementById("processingMessageAlert");
        msgAlert.className = summary.processingStatus === "COMPLETED"
            ? "alert alert-success mb-3"
            : "alert alert-danger mb-3";
        msgAlert.textContent = summary.message || "";

        document.getElementById("procTotalRows").textContent = formatNumber(summary.totalRecordsProcessed);
        document.getElementById("procStoredRows").textContent = formatNumber(summary.storedSalesRecords);
        document.getElementById("procEntitySub").textContent =
            `${formatNumber(summary.productsStored)} products • ${formatNumber(summary.categoriesStored)} categories`;
        document.getElementById("procDuplicateRows").textContent = formatNumber(summary.duplicateRecords);
        document.getElementById("procRejectedRows").textContent = formatNumber(summary.rejectedRecords);

        updateProcessButtonState(summary.datasetStatus);
    }

    function resetProcessingView() {
        document.getElementById("processingSummarySection").classList.add("d-none");
        document.getElementById("storedRecordsSection").classList.add("d-none");
    }

    function updateProcessButtonState(datasetStatus) {
        updateProcessingStatusBadge(datasetStatus);
        processBtn.disabled = !currentDatasetId || datasetStatus === "PROCESSED" || datasetStatus === "ANALYZED";
        if (datasetStatus === "PROCESSED" || datasetStatus === "ANALYZED") {
            processBtn.innerHTML = `<i class="bi bi-check-circle me-1"></i> Already Processed`;
        } else {
            processBtn.innerHTML = `<i class="bi bi-database-fill-gear me-1"></i> Process Dataset`;
        }
    }

    function updateProcessingStatusBadge(status) {
        if (!status) {
            processingStatusBadge.classList.add("d-none");
            return;
        }
        processingStatusBadge.classList.remove("d-none");
        processingStatusBadge.textContent = status;
        const map = {
            UPLOADED: "badge-soft-info",
            PROCESSING: "badge-soft-warning",
            PROCESSED: "badge-soft-success",
            ANALYZED: "badge-soft-success",
            COMPLETED: "badge-soft-success",
            FAILED: "badge-soft-danger"
        };
        processingStatusBadge.className = `badge ${map[status] || "badge-soft-info"} ms-auto`;
    }

    async function deleteDatasetById(id) {
        if (!confirm(`Delete dataset #${id} and all stored records?`)) return;
        setGlobalLoading(true, `Deleting dataset #${id}...`);
        try {
            await apiRequest(`/api/datasets/${id}`, { method: "DELETE" });
            showToast(`Dataset #${id} deleted.`, "success");
            if (String(currentDatasetId) === String(id)) {
                currentDatasetId = null;
                setActiveDatasetId("");
                clearPreview();
                resetProcessingView();
            }
            await loadDatasetsTable();
            if (window.refreshDatasetSelector) {
                await window.refreshDatasetSelector();
            }
        } catch (err) {
            showToast(err.message || "Failed to delete dataset.", "error");
        } finally {
            setGlobalLoading(false);
        }
    }

    function renderPreview(preview) {
        const ds = preview.dataset;
        document.getElementById("validationSummaryBar").classList.remove("d-none");
        document.getElementById("previewBadge").classList.remove("d-none");
        document.getElementById("previewEmptyState").classList.add("d-none");
        document.getElementById("previewTableWrapper").classList.remove("d-none");

        document.getElementById("valTotalRows").textContent = formatNumber(ds.totalRows);
        document.getElementById("valValidRows").textContent = formatNumber(ds.validRows);
        document.getElementById("valDupRows").textContent = formatNumber(ds.duplicateRowsSkipped);
        document.getElementById("valInvalidRows").textContent = formatNumber(ds.invalidRowsSkipped);

        const mappingDiv = document.getElementById("columnMappingContainer");
        const mappingEntries = Object.entries(preview.columnMapping || {});
        mappingDiv.innerHTML = `<div class="small fw-semibold mb-1">Detected Column Mapping:</div>` +
            mappingEntries.map(([target, source]) =>
                `<span class="badge text-bg-light border me-1 mb-1"><strong>${escapeHtml(target)}</strong> &larr; ${escapeHtml(source)}</span>`
            ).join("");

        const warningsBox = document.getElementById("validationWarningsBox");
        if (preview.validationWarnings && preview.validationWarnings.length > 0) {
            warningsBox.classList.remove("d-none");
            warningsBox.innerHTML = `<div class="fw-semibold mb-1"><i class="bi bi-exclamation-triangle me-1"></i> Validation Notes (${preview.validationWarnings.length}):</div>` +
                `<ul class="mb-0 ps-3">${preview.validationWarnings.map((w) => `<li>${escapeHtml(w)}</li>`).join("")}</ul>`;
        } else {
            warningsBox.classList.add("d-none");
            warningsBox.innerHTML = "";
        }

        const tbody = document.getElementById("previewTableBody");
        tbody.innerHTML = (preview.previewRows || []).map((row, idx) => `
            <tr>
                <td class="text-muted">${idx + 1}</td>
                <td>${escapeHtml(row.date)}</td>
                <td><code>${escapeHtml(row.productId)}</code></td>
                <td>${escapeHtml(row.productName)}</td>
                <td>${escapeHtml(row.category)}</td>
                <td class="text-end">${formatNumber(row.quantitySold)}</td>
                <td class="text-end">${formatCurrency(row.unitPrice)}</td>
                <td class="text-end">${formatCurrency(row.revenue)}</td>
                <td class="text-end">${formatNumber(row.currentStock)}</td>
                <td class="text-end">${formatNumber(row.supplierLeadTime)}</td>
            </tr>
        `).join("");
    }

    function clearPreview() {
        document.getElementById("validationSummaryBar").classList.add("d-none");
        document.getElementById("previewBadge").classList.add("d-none");
        document.getElementById("previewTableWrapper").classList.add("d-none");
        document.getElementById("previewEmptyState").classList.remove("d-none");
        processingStatusBadge.classList.add("d-none");
        processBtn.disabled = true;
    }

    function getStatusBadge(status) {
        const map = {
            UPLOADED: "badge-soft-info",
            PROCESSING: "badge-soft-warning",
            PROCESSED: "badge-soft-success",
            ANALYZED: "badge-soft-success",
            COMPLETED: "badge-soft-success",
            FAILED: "badge-soft-danger"
        };
        const cls = map[status] || "badge-soft-info";
        return `<span class="badge ${cls}">${escapeHtml(status)}</span>`;
    }

    // Initial load of datasets history (and preview/processing state if one is active)
    loadDatasetsTable();
    if (currentDatasetId) {
        loadPreviewAndProcessingState(currentDatasetId);
    }
});
