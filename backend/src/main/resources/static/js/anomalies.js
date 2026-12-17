/**
 * Connects anomalies.html to Spring Boot Anomaly Detection APIs and renders
 * summary KPIs, type/search filters, and anomaly alert details.
 */

let cachedAnomaliesData = null;

document.addEventListener("DOMContentLoaded", () => {
    const typeFilter = document.getElementById("anomalyTypeFilter");
    const searchInput = document.getElementById("anomalySearchInput");
    const detectBtn = document.getElementById("detectAnomaliesBtn");

    typeFilter?.addEventListener("change", applyAnomalyFilters);
    searchInput?.addEventListener("input", applyAnomalyFilters);

    detectBtn?.addEventListener("click", async () => {
        const datasetId = getActiveDatasetId();
        if (!datasetId) {
            showToast("Please select a dataset first.", "warning");
            return;
        }
        await runAnomalyScan(datasetId);
    });

    window.addEventListener("datasetChanged", (e) => {
        loadAnomalies(e.detail?.datasetId);
    });

    const activeId = getActiveDatasetId();
    if (activeId) {
        loadAnomalies(activeId);
    }
});

async function runAnomalyScan(datasetId) {
    setGlobalLoading(true, "Running Z-Score and Isolation Forest anomaly detection...");
    try {
        const data = await apiRequest(`/api/anomalies/${datasetId}/detect`, { method: "POST" });
        cachedAnomaliesData = data;
        renderAnomaliesView(data);
        showToast(`Anomaly scan complete: ${data.totalAnomalies} alert(s) found.`, "success");
    } catch (err) {
        showToast(err.message || "Failed to run anomaly detection.", "error");
    } finally {
        setGlobalLoading(false);
    }
}

async function loadAnomalies(datasetId) {
    const detectBtn = document.getElementById("detectAnomaliesBtn");
    if (!datasetId) {
        if (detectBtn) detectBtn.disabled = true;
        resetAnomaliesView();
        return;
    }
    if (detectBtn) detectBtn.disabled = false;

    try {
        const data = await apiRequest(`/api/anomalies/${datasetId}`);
        cachedAnomaliesData = data;
        if (!data.scanned) {
            resetAnomaliesView(`Dataset #${datasetId} has not been scanned yet. Click "Scan Anomalies" above to detect spikes and drops.`);
            return;
        }
        renderAnomaliesView(data);
    } catch (err) {
        resetAnomaliesView();
        showToast(err.message || "Failed to load anomalies.", "error");
    }
}

function renderAnomaliesView(data) {
    document.getElementById("anomalyTotalCount").textContent = formatNumber(data.totalAnomalies);
    document.getElementById("anomalySpikeCount").textContent = formatNumber(data.spikeCount);
    document.getElementById("anomalyDropCount").textContent = formatNumber(data.dropCount);
    applyAnomalyFilters();
}

function applyAnomalyFilters() {
    if (!cachedAnomaliesData || !cachedAnomaliesData.scanned) return;

    const type = document.getElementById("anomalyTypeFilter")?.value || "";
    const query = (document.getElementById("anomalySearchInput")?.value || "").trim().toLowerCase();

    const filtered = (cachedAnomaliesData.anomalies || []).filter((item) => {
        const matchesType = !type || item.anomalyType === type;
        const matchesQuery = !query ||
            item.productName.toLowerCase().includes(query) ||
            item.productCode.toLowerCase().includes(query) ||
            item.category.toLowerCase().includes(query) ||
            item.reason.toLowerCase().includes(query);
        return matchesType && matchesQuery;
    });

    const emptyEl = document.getElementById("anomaliesEmptyState");
    const wrapEl = document.getElementById("anomaliesTableWrap");
    const tbody = document.getElementById("anomaliesTableBody");

    if (filtered.length === 0) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
        emptyEl.querySelector(".empty-state-title").textContent =
            cachedAnomaliesData.totalAnomalies === 0 ? "No Anomalies Detected" : "No Matching Anomalies";
        emptyEl.querySelector(".empty-state-desc").textContent =
            cachedAnomaliesData.totalAnomalies === 0
                ? "Sales patterns across this dataset stayed within normal statistical bounds."
                : "Adjust the anomaly type filter or search query.";
        return;
    }

    emptyEl.classList.add("d-none");
    wrapEl.classList.remove("d-none");

    tbody.innerHTML = filtered.map((a) => {
        const typeBadge = a.anomalyType === "SPIKE"
            ? `<span class="badge badge-soft-info"><i class="bi bi-arrow-up-right me-1"></i>SPIKE</span>`
            : `<span class="badge badge-soft-danger"><i class="bi bi-arrow-down-right me-1"></i>DROP</span>`;
        const zStr = (a.deviationScore >= 0 ? "+" : "") + a.deviationScore.toFixed(2);
        return `
            <tr>
                <td class="text-nowrap">${escapeHtml(a.anomalyDate)}</td>
                <td>
                    <div class="fw-semibold">${escapeHtml(a.productName)}</div>
                    <div class="text-muted" style="font-size: 0.75rem;">
                        <code>${escapeHtml(a.productCode)}</code> &bull; ${escapeHtml(a.category)}
                    </div>
                </td>
                <td class="text-end fw-semibold">${formatNumber(a.actualQuantity)}</td>
                <td class="text-end">${a.expectedQuantity.toFixed(1)}</td>
                <td class="text-end"><code>${zStr}</code></td>
                <td>${typeBadge}</td>
                <td class="small text-muted">${escapeHtml(a.detectionMethod)}</td>
                <td class="small text-secondary" style="min-width: 260px;">${escapeHtml(a.reason)}</td>
            </tr>
        `;
    }).join("");
}

function resetAnomaliesView(customMsg = null) {
    document.getElementById("anomalyTotalCount").textContent = "—";
    document.getElementById("anomalySpikeCount").textContent = "—";
    document.getElementById("anomalyDropCount").textContent = "—";

    const emptyEl = document.getElementById("anomaliesEmptyState");
    emptyEl.classList.remove("d-none");
    if (customMsg) {
        emptyEl.querySelector(".empty-state-title").textContent = "No Anomaly Scan Results Yet";
        emptyEl.querySelector(".empty-state-desc").textContent = customMsg;
    }
    document.getElementById("anomaliesTableWrap").classList.add("d-none");
}
