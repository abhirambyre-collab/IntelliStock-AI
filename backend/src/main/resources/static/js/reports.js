/** Dataset analysis summary and CSV/Excel downloads for the Reports page. */

let reportSummary = null;
let reportDatasetId = null;

document.addEventListener("DOMContentLoaded", () => {
    document.querySelectorAll(".export-btn").forEach((button) => {
        button.addEventListener("click", () => exportReport(button));
    });
    window.addEventListener("datasetChanged", (event) => loadReportSummary(event.detail?.datasetId));
    const selector = document.getElementById("activeDatasetSelect");
    if (selector?.value) loadReportSummary(selector.value);
});

async function loadReportSummary(datasetId) {
    reportDatasetId = datasetId ? String(datasetId) : null;
    const requestedDatasetId = reportDatasetId;
    reportSummary = null;
    setExportButtons(false);
    const empty = document.getElementById("reportsEmptyState");
    const loading = document.getElementById("summaryLoading");
    const content = document.getElementById("summaryContent");
    const error = document.getElementById("summaryError");
    const label = document.getElementById("summaryDatasetLabel");
    const status = document.getElementById("summaryStatus");
    error.classList.add("d-none");
    content.classList.add("d-none");

    if (!reportDatasetId) {
        empty.classList.remove("d-none");
        loading.classList.add("d-none");
        label.textContent = "Choose a dataset from the top bar to view its analysis.";
        status.textContent = "No dataset";
        return;
    }

    empty.classList.add("d-none");
    loading.classList.remove("d-none");
    loading.textContent = "Loading analysis summary…";
    label.textContent = `Dataset #${reportDatasetId}`;
    status.textContent = "Loading";
    try {
        const data = await apiRequest(`/api/reports/${encodeURIComponent(reportDatasetId)}/summary`);
        if (reportDatasetId !== requestedDatasetId || String(data.datasetId) !== requestedDatasetId) return;
        reportSummary = data;
        renderReportSummary(data);
        loading.classList.add("d-none");
        content.classList.remove("d-none");
        label.textContent = `${data.datasetName || `Dataset #${reportDatasetId}`} · ${data.originalFilename || ""}`;
        status.textContent = data.datasetStatus || "Available";
        setExportAvailability(data);
    } catch (err) {
        if (reportDatasetId !== requestedDatasetId) return;
        loading.classList.add("d-none");
        error.textContent = err.message || "Could not load this dataset’s analysis summary.";
        error.classList.remove("d-none");
        label.textContent = `Dataset #${reportDatasetId}`;
        status.textContent = "Unavailable";
    }
}

function renderReportSummary(data) {
    document.getElementById("summaryRevenue").textContent = formatCurrency(data.totalRevenue);
    document.getElementById("summaryUnits").textContent = formatNumber(data.totalQuantitySold);
    document.getElementById("summaryProductsDays").textContent = `${formatNumber(data.totalProducts)} · ${formatNumber(data.activeDays)}`;
    document.getElementById("summaryDateRange").textContent = data.startDate && data.endDate ? `${data.startDate} – ${data.endDate}` : "No sales dates";

    document.getElementById("summaryForecast").textContent = data.forecastAvailable
        ? `${formatNumber(data.forecastProductCount)} products · 7-day ${formatNumber(data.totalPredictedDemand7d)} units · 30-day ${formatNumber(data.totalPredictedDemand30d)} units · MAE ${formatMetric(data.avgMae)} · RMSE ${formatMetric(data.avgRmse)}`
        : "No forecast results yet. Run Demand Forecasting to include predictions.";
    document.getElementById("summaryRestock").textContent = data.restockAvailable
        ? `${formatNumber(data.criticalCount)} critical · ${formatNumber(data.reorderRequiredCount)} reorder · ${formatNumber(data.lowStockCount)} low stock · ${formatNumber(data.totalUnitsToOrder)} units recommended`
        : "No restocking plan yet. Generate a plan to include recommendations.";
    document.getElementById("summaryAnomalies").textContent = data.anomaliesAvailable
        ? `${formatNumber(data.totalAnomalies)} detected · ${formatNumber(data.spikeCount)} spikes · ${formatNumber(data.dropCount)} drops · ${formatNumber(data.otherAnomalyCount)} other`
        : "Anomaly scan has not been run for this dataset.";

    const categories = Array.isArray(data.categoryBreakdown) ? data.categoryBreakdown : [];
    document.getElementById("categoryRows").innerHTML = categories.length
        ? categories.map((row) => `<tr><td>${escapeHtml(row.category || "Uncategorized")}</td><td class="text-end">${formatNumber(row.totalQuantity)}</td><td class="text-end">${formatCurrency(row.totalRevenue)}</td><td class="text-end">${formatMetric(row.revenueSharePercent)}%</td></tr>`).join("")
        : '<tr><td colspan="4" class="text-secondary">No category sales available.</td></tr>';

    const products = Array.isArray(data.bestSellingProducts) ? data.bestSellingProducts : [];
    document.getElementById("topProductRows").innerHTML = products.length
        ? products.map((row) => `<tr><td>${escapeHtml(row.productName || row.productCode || "Product")}</td><td class="text-end">${formatNumber(row.totalQuantitySold)}</td><td class="text-end">${formatCurrency(row.totalRevenue)}</td></tr>`).join("")
        : '<tr><td colspan="3" class="text-secondary">No product sales available.</td></tr>';
}

function setExportAvailability(data) {
    const processed = Boolean(data.analyticsAvailable);
    document.querySelectorAll(".export-btn").forEach((button) => {
        const type = button.dataset.type;
        const available = type === "forecast" ? data.forecastAvailable
            : type === "restock" ? data.restockAvailable
                : type === "anomalies" ? data.anomaliesAvailable
                    : processed;
        button.disabled = !available;
        button.title = available ? `Download ${type} report` : `Run the ${type === "full" || type === "summary" ? "dataset processing" : type} step before exporting`;
    });
}

function setExportButtons(enabled) {
    document.querySelectorAll(".export-btn").forEach((button) => { button.disabled = !enabled; });
}

async function exportReport(button) {
    if (!reportDatasetId || button.disabled) return;
    const originalHtml = button.innerHTML;
    document.querySelectorAll(".export-btn").forEach((item) => { item.disabled = true; });
    button.innerHTML = '<span class="spinner-border spinner-border-sm me-1" aria-hidden="true"></span>Preparing';
    try {
        const query = new URLSearchParams({ type: button.dataset.type, format: button.dataset.format });
        const response = await fetch(`/api/reports/${encodeURIComponent(reportDatasetId)}/export?${query}`);
        if (!response.ok) {
            const body = await response.json().catch(() => null);
            throw new Error(body?.message || body?.error || `Export failed (${response.status})`);
        }
        const blob = await response.blob();
        const filename = getDownloadFilename(response.headers.get("content-disposition")) || `intellistock_${button.dataset.type}_report.${button.dataset.format}`;
        const link = document.createElement("a");
        link.href = URL.createObjectURL(blob);
        link.download = filename;
        document.body.appendChild(link);
        link.click();
        link.remove();
        const objectUrl = link.href;
        window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        showToast(`${filename} downloaded.`, "success");
    } catch (err) {
        showToast(err.message || "Report export failed.", "error");
    } finally {
        button.innerHTML = originalHtml;
        if (reportSummary) setExportAvailability(reportSummary);
    }
}

function getDownloadFilename(contentDisposition) {
    if (!contentDisposition) return null;
    const utf8 = contentDisposition.match(/filename\*=UTF-8''([^;]+)/i);
    if (utf8) {
        try { return decodeURIComponent(utf8[1].replace(/^"|"$/g, "")); } catch (_) { /* use regular filename */ }
    }
    return contentDisposition.match(/filename="?([^";]+)"?/i)?.[1] || null;
}

function formatMetric(value) {
    return value === null || value === undefined || !Number.isFinite(Number(value)) ? "—" : new Intl.NumberFormat("en-IN", { maximumFractionDigits: 2 }).format(Number(value));
}
