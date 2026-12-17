/**
 * Connects index.html (Executive Dashboard) to Spring Boot Sales Analytics APIs
 * and renders KPI cards, daily trend chart, category chart, and top products.
 */

const DASH_COLORS = [
    "#2563eb", "#10b981", "#f59e0b", "#8b5cf6", "#ef4444", "#06b6d4", "#ec4899"
];

let dashSalesTrendChart = null;
let dashCategoryChart = null;

document.addEventListener("DOMContentLoaded", () => {
    window.addEventListener("datasetChanged", (e) => {
        loadDashboardData(e.detail?.datasetId);
    });

    const activeId = getActiveDatasetId();
    if (activeId) {
        loadDashboardData(activeId);
    }
});

async function loadDashboardData(datasetId) {
    if (!datasetId) {
        resetDashboardView();
        return;
    }

    try {
        const data = await apiRequest(`/api/analytics/${datasetId}/sales`);
        if (!data.processed) {
            resetDashboardView(
                `Dataset #${datasetId} is uploaded, waiting for processing. Open Upload Dataset and click "Process Dataset".`
            );
            return;
        }

        const summary = data.summary;
        updateDashboardBanner(summary);

        document.getElementById("kpiTotalRevenue").textContent = formatCurrency(summary.totalRevenue);
        document.getElementById("kpiTotalUnits").textContent = formatNumber(summary.totalQuantitySold);
        document.getElementById("kpiProductsCount").textContent = formatNumber(summary.totalProducts);
        document.getElementById("kpiRestockCount").textContent = formatNumber(summary.productsRequiringRestock);

        renderDashSalesTrend(data.dailyTrends || []);
        renderDashCategoryChart(data.categoryBreakdown || []);
        renderDashTopProducts(data.bestSellingProducts || []);
        await loadDashRestockAlerts(datasetId);
    } catch (err) {
        resetDashboardView();
        showToast(err.message || "Failed to load dashboard data.", "error");
    }
}

async function loadDashRestockAlerts(datasetId) {
    const emptyEl = document.getElementById("dashAlertsEmpty");
    const wrapEl = document.getElementById("dashAlertsWrap");
    const listEl = document.getElementById("dashRestockAlertsList");
    if (!emptyEl || !wrapEl || !listEl) return;

    try {
        const [restock, anomalyRes] = await Promise.all([
            apiRequest(`/api/restock/${datasetId}`).catch(() => ({ available: false })),
            apiRequest(`/api/anomalies/${datasetId}`).catch(() => ({ scanned: false, anomalies: [] }))
        ]);

        const urgentRestocks = restock.available
            ? (restock.recommendations || []).filter((r) => r.recommendedOrderQty > 0 || r.stockStatus !== "Healthy Stock").slice(0, 3)
            : [];
        const recentAnomalies = anomalyRes.scanned
            ? (anomalyRes.anomalies || []).slice(0, 3)
            : [];

        if (urgentRestocks.length === 0 && recentAnomalies.length === 0) {
            emptyEl.classList.remove("d-none");
            wrapEl.classList.add("d-none");
            if (restock.available || anomalyRes.scanned) {
                emptyEl.querySelector(".empty-state-title").textContent = "All Stock Levels & Sales Normal";
                emptyEl.querySelector(".empty-state-desc").textContent = "No urgent restock orders or sales anomalies detected.";
            }
            return;
        }

        emptyEl.classList.add("d-none");
        wrapEl.classList.remove("d-none");

        const restockHtml = urgentRestocks.map((r) => {
            const cls = r.stockStatus === "Critical Stock" ? "badge-soft-danger"
                : (r.stockStatus === "Reorder Required" ? "badge-soft-warning" : "badge-soft-info");
            return `
                <div class="list-group-item px-0 d-flex justify-content-between align-items-center gap-2">
                    <div>
                        <div class="fw-semibold">${escapeHtml(r.productName)}</div>
                        <div class="text-muted">Stock: ${formatNumber(r.currentStock)} &bull; ROP: ${r.reorderPoint.toFixed(1)}</div>
                    </div>
                    <div class="text-end text-nowrap">
                        <span class="badge ${cls} mb-1 d-inline-block">${escapeHtml(r.stockStatus)}</span>
                        <div class="fw-semibold text-primary">Order ${formatNumber(r.recommendedOrderQty)}</div>
                    </div>
                </div>
            `;
        }).join("");

        const anomalyHtml = recentAnomalies.map((a) => {
            const cls = a.anomalyType === "SPIKE" ? "badge-soft-info" : "badge-soft-danger";
            return `
                <div class="list-group-item px-0 d-flex justify-content-between align-items-center gap-2">
                    <div>
                        <div class="fw-semibold">${escapeHtml(a.productName)} <span class="text-muted fw-normal">(${escapeHtml(a.anomalyDate)})</span></div>
                        <div class="text-muted">Actual: ${formatNumber(a.actualQuantity)} vs Expected: ${a.expectedQuantity.toFixed(1)}</div>
                    </div>
                    <div class="text-end text-nowrap">
                        <span class="badge ${cls}">${escapeHtml(a.anomalyType)} (Z=${a.deviationScore})</span>
                    </div>
                </div>
            `;
        }).join("");

        listEl.innerHTML = restockHtml + anomalyHtml;
    } catch (_) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
    }
}

function updateDashboardBanner(summary) {
    const banner = document.getElementById("dashboardEmptyBanner");
    if (!banner) return;
    banner.innerHTML = `
        <div class="d-flex flex-column flex-md-row align-items-md-center justify-content-between gap-3">
            <div>
                <span class="badge badge-soft-success mb-2">Active Processed Dataset</span>
                <h2 class="h5 fw-bold mb-1">${escapeHtml(summary.datasetName)} (#${summary.datasetId})</h2>
                <p class="text-secondary small mb-0">
                    Date range: <strong>${escapeHtml(summary.startDate || "—")}</strong> to <strong>${escapeHtml(summary.endDate || "—")}</strong>
                    &bull; ${formatNumber(summary.activeDays)} active sales days
                    &bull; Avg daily revenue: <strong>${formatCurrency(summary.avgDailyRevenue)}</strong>
                </p>
            </div>
            <div class="d-flex gap-2 flex-shrink-0">
                <a href="analytics.html" class="btn btn-outline-primary btn-sm">
                    <i class="bi bi-bar-chart-line me-1"></i> Full Analytics
                </a>
                <a href="upload.html" class="btn btn-primary btn-sm">
                    <i class="bi bi-cloud-arrow-up me-1"></i> Upload New
                </a>
            </div>
        </div>
    `;
}

function renderDashSalesTrend(dailyTrends) {
    const emptyEl = document.getElementById("dashSalesTrendEmpty");
    const wrapEl = document.getElementById("dashSalesTrendWrap");

    if (!dailyTrends || dailyTrends.length === 0) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
        return;
    }

    emptyEl.classList.add("d-none");
    wrapEl.classList.remove("d-none");

    const ctx = document.getElementById("dashSalesTrendChart").getContext("2d");
    if (dashSalesTrendChart) {
        dashSalesTrendChart.destroy();
    }

    dashSalesTrendChart = new Chart(ctx, {
        type: "line",
        data: {
            labels: dailyTrends.map((d) => d.label),
            datasets: [
                {
                    label: "Daily Revenue (INR)",
                    data: dailyTrends.map((d) => Number(d.totalRevenue)),
                    borderColor: "#2563eb",
                    backgroundColor: "rgba(37, 99, 235, 0.12)",
                    borderWidth: 2,
                    fill: true,
                    tension: 0.3
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: {
                    callbacks: {
                        label: (ctx) => `Revenue: ${formatCurrency(ctx.parsed.y)}`
                    }
                }
            },
            scales: {
                y: {
                    beginAtZero: true,
                    ticks: { callback: (v) => "₹" + formatNumber(v) }
                }
            }
        }
    });
}

function renderDashCategoryChart(categories) {
    const emptyEl = document.getElementById("dashCategoryEmpty");
    const wrapEl = document.getElementById("dashCategoryWrap");

    if (!categories || categories.length === 0) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
        return;
    }

    emptyEl.classList.add("d-none");
    wrapEl.classList.remove("d-none");

    const ctx = document.getElementById("dashCategoryChart").getContext("2d");
    if (dashCategoryChart) {
        dashCategoryChart.destroy();
    }

    dashCategoryChart = new Chart(ctx, {
        type: "doughnut",
        data: {
            labels: categories.map((c) => c.category),
            datasets: [{
                data: categories.map((c) => Number(c.totalRevenue)),
                backgroundColor: categories.map((_, idx) => DASH_COLORS[idx % DASH_COLORS.length]),
                borderWidth: 2,
                borderColor: "#ffffff"
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            cutout: "62%",
            plugins: {
                legend: { position: "bottom" },
                tooltip: {
                    callbacks: {
                        label(ctx) {
                            const cat = categories[ctx.dataIndex];
                            return `${cat.category}: ${formatCurrency(cat.totalRevenue)} (${cat.revenueSharePercent}%)`;
                        }
                    }
                }
            }
        }
    });
}

function renderDashTopProducts(products) {
    const emptyEl = document.getElementById("dashTopProductsEmpty");
    const wrapEl = document.getElementById("dashTopProductsWrap");
    const tbody = document.getElementById("dashTopProductsBody");

    if (!products || products.length === 0) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
        return;
    }

    emptyEl.classList.add("d-none");
    wrapEl.classList.remove("d-none");

    tbody.innerHTML = products.map((p) => `
        <tr>
            <td>
                <div class="fw-semibold">${escapeHtml(p.productName)}</div>
                <div class="text-muted" style="font-size: 0.75rem;"><code>${escapeHtml(p.productCode)}</code></div>
            </td>
            <td><span class="badge text-bg-light border">${escapeHtml(p.category)}</span></td>
            <td class="text-end">${formatNumber(p.totalQuantitySold)}</td>
            <td class="text-end fw-semibold">${formatCurrency(p.totalRevenue)}</td>
        </tr>
    `).join("");
}

function resetDashboardView(customNote = null) {
    document.getElementById("kpiTotalRevenue").textContent = "—";
    document.getElementById("kpiTotalUnits").textContent = "—";
    document.getElementById("kpiProductsCount").textContent = "—";
    document.getElementById("kpiRestockCount").textContent = "—";

    if (dashSalesTrendChart) {
        dashSalesTrendChart.destroy();
        dashSalesTrendChart = null;
    }
    if (dashCategoryChart) {
        dashCategoryChart.destroy();
        dashCategoryChart = null;
    }

    document.getElementById("dashSalesTrendEmpty").classList.remove("d-none");
    document.getElementById("dashSalesTrendWrap").classList.add("d-none");
    document.getElementById("dashCategoryEmpty").classList.remove("d-none");
    document.getElementById("dashCategoryWrap").classList.add("d-none");
    document.getElementById("dashTopProductsEmpty").classList.remove("d-none");
    document.getElementById("dashTopProductsWrap").classList.add("d-none");
    document.getElementById("dashAlertsEmpty")?.classList.remove("d-none");
    document.getElementById("dashAlertsWrap")?.classList.add("d-none");

    if (customNote) {
        const desc = document.querySelector("#dashboardEmptyBanner p");
        if (desc) desc.textContent = customNote;
    }
}
