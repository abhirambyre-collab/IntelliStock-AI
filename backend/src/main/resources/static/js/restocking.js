/**
 * Connects restocking.html to Spring Boot Restocking APIs and renders
 * KPI cards, status filtering, product search, and explainable order tables.
 */

let cachedRestockData = null;

document.addEventListener("DOMContentLoaded", () => {
    const statusFilter = document.getElementById("restockStatusFilter");
    const searchInput = document.getElementById("restockSearchInput");
    const generateBtn = document.getElementById("generateRestockBtn");

    statusFilter?.addEventListener("change", applyRestockFilters);
    searchInput?.addEventListener("input", applyRestockFilters);

    generateBtn?.addEventListener("click", async () => {
        const datasetId = getActiveDatasetId();
        if (!datasetId) {
            showToast("Please select a dataset first.", "warning");
            return;
        }
        await generateRestockPlan(datasetId);
    });

    window.addEventListener("datasetChanged", (e) => {
        loadRestockRecommendations(e.detail?.datasetId);
    });

    const activeId = getActiveDatasetId();
    if (activeId) {
        loadRestockRecommendations(activeId);
    }
});

async function generateRestockPlan(datasetId) {
    setGlobalLoading(true, "Calculating safety stock, reorder points, and order quantities...");
    try {
        const data = await apiRequest(`/api/restock/${datasetId}/generate`, { method: "POST" });
        cachedRestockData = data;
        renderRestockView(data);
        showToast("Restocking recommendations updated!", "success");
    } catch (err) {
        showToast(err.message || "Failed to generate restocking recommendations.", "error");
    } finally {
        setGlobalLoading(false);
    }
}

async function loadRestockRecommendations(datasetId) {
    const generateBtn = document.getElementById("generateRestockBtn");
    if (!datasetId) {
        if (generateBtn) generateBtn.disabled = true;
        resetRestockView();
        return;
    }
    if (generateBtn) generateBtn.disabled = false;

    try {
        const data = await apiRequest(`/api/restock/${datasetId}`);
        cachedRestockData = data;
        if (!data.available) {
            resetRestockView(`Dataset #${datasetId} has no restocking plan yet. Click "Calculate Restock Plan" above to compute reorder points.`);
            return;
        }
        renderRestockView(data);
    } catch (err) {
        resetRestockView();
        showToast(err.message || "Failed to load restocking recommendations.", "error");
    }
}

function renderRestockView(data) {
    document.getElementById("restockCriticalCount").textContent = formatNumber(data.criticalCount);
    document.getElementById("restockReorderCount").textContent = formatNumber(data.reorderRequiredCount);
    document.getElementById("restockHealthyCount").textContent = formatNumber(data.healthyStockCount);
    document.getElementById("restockTotalUnits").textContent = formatNumber(data.totalUnitsToOrder);
    applyRestockFilters();
}

function applyRestockFilters() {
    if (!cachedRestockData || !cachedRestockData.available) return;

    const status = document.getElementById("restockStatusFilter")?.value || "";
    const query = (document.getElementById("restockSearchInput")?.value || "").trim().toLowerCase();

    const filtered = (cachedRestockData.recommendations || []).filter((item) => {
        const matchesStatus = !status || item.stockStatus === status;
        const matchesQuery = !query ||
            item.productName.toLowerCase().includes(query) ||
            item.productCode.toLowerCase().includes(query) ||
            item.category.toLowerCase().includes(query);
        return matchesStatus && matchesQuery;
    });

    const emptyEl = document.getElementById("restockEmptyState");
    const wrapEl = document.getElementById("restockTableWrap");
    const tbody = document.getElementById("restockTableBody");

    if (filtered.length === 0) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
        emptyEl.querySelector(".empty-state-title").textContent = "No Matching Products";
        emptyEl.querySelector(".empty-state-desc").textContent = "Adjust the status filter or search query.";
        return;
    }

    emptyEl.classList.add("d-none");
    wrapEl.classList.remove("d-none");

    tbody.innerHTML = filtered.map((r) => `
        <tr>
            <td>
                <div class="fw-semibold">${escapeHtml(r.productName)}</div>
                <div class="text-muted" style="font-size: 0.75rem;">
                    <code>${escapeHtml(r.productCode)}</code> &bull; ${escapeHtml(r.category)}
                </div>
            </td>
            <td class="text-end fw-medium">${formatNumber(r.currentStock)}</td>
            <td class="text-end">${formatNumber(Math.round(r.predictedDemand7d))} / ${formatNumber(Math.round(r.predictedDemand30d))}</td>
            <td class="text-end">${formatNumber(r.supplierLeadTime)}d</td>
            <td class="text-end">${r.safetyStock.toFixed(1)}</td>
            <td class="text-end fw-medium">${r.reorderPoint.toFixed(1)}</td>
            <td class="text-end fw-bold ${r.recommendedOrderQty > 0 ? "text-primary" : "text-muted"}">
                ${formatNumber(r.recommendedOrderQty)}
            </td>
            <td>${renderStatusBadge(r.stockStatus)}</td>
            <td class="small text-secondary" style="min-width: 280px; max-width: 380px;">${escapeHtml(r.explanation)}</td>
        </tr>
    `).join("");
}

function renderStatusBadge(status) {
    const map = {
        "Critical Stock": "badge-soft-danger",
        "Reorder Required": "badge-soft-warning",
        "Low Stock": "badge-soft-info",
        "Healthy Stock": "badge-soft-success"
    };
    const cls = map[status] || "badge-soft-info";
    return `<span class="badge ${cls}">${escapeHtml(status)}</span>`;
}

function resetRestockView(customMsg = null) {
    document.getElementById("restockCriticalCount").textContent = "—";
    document.getElementById("restockReorderCount").textContent = "—";
    document.getElementById("restockHealthyCount").textContent = "—";
    document.getElementById("restockTotalUnits").textContent = "—";

    const emptyEl = document.getElementById("restockEmptyState");
    emptyEl.classList.remove("d-none");
    if (customMsg) {
        emptyEl.querySelector(".empty-state-title").textContent = "No Restocking Plan Yet";
        emptyEl.querySelector(".empty-state-desc").textContent = customMsg;
    }
    document.getElementById("restockTableWrap").classList.add("d-none");
}
