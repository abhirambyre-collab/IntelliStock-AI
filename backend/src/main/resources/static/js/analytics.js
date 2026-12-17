/**
 * Connects analytics.html to Spring Boot Sales Analytics REST APIs
 * and renders interactive Chart.js visualizations and product rankings.
 */

const CHART_COLORS = [
    "#2563eb", "#10b981", "#f59e0b", "#8b5cf6", "#ef4444", "#06b6d4", "#ec4899"
];

let analyticsTrendChart = null;
let analyticsCategoryChart = null;
let cachedAnalytics = null;
let currentGranularity = "daily";

document.addEventListener("DOMContentLoaded", () => {
    wireGranularityButtons();

    window.addEventListener("datasetChanged", (e) => {
        loadSalesAnalytics(e.detail?.datasetId);
    });

    const activeId = getActiveDatasetId();
    if (activeId) {
        loadSalesAnalytics(activeId);
    }
});

function wireGranularityButtons() {
    const buttons = document.querySelectorAll("[data-granularity]");
    buttons.forEach((btn) => {
        btn.addEventListener("click", () => {
            buttons.forEach((b) => b.classList.remove("active"));
            btn.classList.add("active");
            currentGranularity = btn.dataset.granularity;
            if (cachedAnalytics && cachedAnalytics.processed) {
                renderTrendChart(cachedAnalytics);
            }
        });
    });
}

async function loadSalesAnalytics(datasetId) {
    if (!datasetId) {
        resetAnalyticsView();
        return;
    }

    try {
        const data = await apiRequest(`/api/analytics/${datasetId}/sales`);
        cachedAnalytics = data;

        if (!data.processed) {
            resetAnalyticsView("Dataset #" + datasetId + " is uploaded but not yet processed. Process it on the Upload page to generate analytics.");
            return;
        }

        renderSummaryStrip(data.summary);
        renderTrendChart(data);
        renderCategoryChart(data.categoryBreakdown || []);
        renderProductTable("bestSellingEmpty", "bestSellingTableWrap", "bestSellingBody", data.bestSellingProducts || []);
        renderProductTable("lowestSellingEmpty", "lowestSellingTableWrap", "lowestSellingBody", data.lowestSellingProducts || []);
    } catch (err) {
        resetAnalyticsView();
        showToast(err.message || "Failed to load sales analytics.", "error");
    }
}

function renderSummaryStrip(summary) {
    document.getElementById("analyticsRevenue").textContent = formatCurrency(summary.totalRevenue);
    document.getElementById("analyticsQty").textContent = formatNumber(summary.totalQuantitySold);
    document.getElementById("analyticsAvgDaily").textContent = formatCurrency(summary.avgDailyRevenue);
    document.getElementById("analyticsProducts").textContent = formatNumber(summary.totalProducts);
}

function renderTrendChart(data) {
    const map = {
        daily: data.dailyTrends || [],
        weekly: data.weeklyTrends || [],
        monthly: data.monthlyTrends || []
    };
    const points = map[currentGranularity] || [];

    const emptyEl = document.getElementById("analyticsTrendEmpty");
    const wrapEl = document.getElementById("analyticsTrendWrap");

    if (points.length === 0) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
        return;
    }

    emptyEl.classList.add("d-none");
    wrapEl.classList.remove("d-none");

    const labels = points.map((p) => p.label);
    const revenues = points.map((p) => Number(p.totalRevenue));
    const quantities = points.map((p) => Number(p.totalQuantity));

    const ctx = document.getElementById("analyticsTrendChart").getContext("2d");
    if (analyticsTrendChart) {
        analyticsTrendChart.destroy();
    }

    analyticsTrendChart = new Chart(ctx, {
        type: "bar",
        data: {
            labels,
            datasets: [
                {
                    type: "line",
                    label: "Revenue (INR)",
                    data: revenues,
                    borderColor: "#2563eb",
                    backgroundColor: "rgba(37, 99, 235, 0.12)",
                    borderWidth: 2,
                    tension: 0.3,
                    fill: true,
                    yAxisID: "yRevenue"
                },
                {
                    type: "bar",
                    label: "Units Sold",
                    data: quantities,
                    backgroundColor: "rgba(16, 185, 129, 0.55)",
                    borderColor: "#10b981",
                    borderWidth: 1,
                    borderRadius: 4,
                    yAxisID: "yUnits"
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            interaction: { mode: "index", intersect: false },
            plugins: {
                legend: { position: "top" },
                tooltip: {
                    callbacks: {
                        label(ctx) {
                            if (ctx.dataset.yAxisID === "yRevenue") {
                                return `${ctx.dataset.label}: ${formatCurrency(ctx.parsed.y)}`;
                            }
                            return `${ctx.dataset.label}: ${formatNumber(ctx.parsed.y)}`;
                        }
                    }
                }
            },
            scales: {
                yRevenue: {
                    type: "linear",
                    position: "left",
                    beginAtZero: true,
                    ticks: {
                        callback: (v) => "₹" + formatNumber(v)
                    }
                },
                yUnits: {
                    type: "linear",
                    position: "right",
                    beginAtZero: true,
                    grid: { drawOnChartArea: false }
                }
            }
        }
    });
}

function renderCategoryChart(categories) {
    const emptyEl = document.getElementById("analyticsCategoryEmpty");
    const wrapEl = document.getElementById("analyticsCategoryWrap");

    if (!categories || categories.length === 0) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
        return;
    }

    emptyEl.classList.add("d-none");
    wrapEl.classList.remove("d-none");

    const ctx = document.getElementById("analyticsCategoryChart").getContext("2d");
    if (analyticsCategoryChart) {
        analyticsCategoryChart.destroy();
    }

    analyticsCategoryChart = new Chart(ctx, {
        type: "doughnut",
        data: {
            labels: categories.map((c) => c.category),
            datasets: [{
                data: categories.map((c) => Number(c.totalRevenue)),
                backgroundColor: categories.map((_, idx) => CHART_COLORS[idx % CHART_COLORS.length]),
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

function renderProductTable(emptyId, wrapId, bodyId, products) {
    const emptyEl = document.getElementById(emptyId);
    const wrapEl = document.getElementById(wrapId);
    const tbody = document.getElementById(bodyId);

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
            <td class="text-end fw-medium">${formatNumber(p.totalQuantitySold)}</td>
            <td class="text-end fw-semibold">${formatCurrency(p.totalRevenue)}</td>
        </tr>
    `).join("");
}

function resetAnalyticsView(customEmptyDesc = null) {
    document.getElementById("analyticsRevenue").textContent = "—";
    document.getElementById("analyticsQty").textContent = "—";
    document.getElementById("analyticsAvgDaily").textContent = "—";
    document.getElementById("analyticsProducts").textContent = "—";

    if (analyticsTrendChart) {
        analyticsTrendChart.destroy();
        analyticsTrendChart = null;
    }
    if (analyticsCategoryChart) {
        analyticsCategoryChart.destroy();
        analyticsCategoryChart = null;
    }

    const trendEmpty = document.getElementById("analyticsTrendEmpty");
    trendEmpty.classList.remove("d-none");
    if (customEmptyDesc) {
        const desc = trendEmpty.querySelector(".empty-state-desc");
        if (desc) desc.textContent = customEmptyDesc;
    }

    document.getElementById("analyticsTrendWrap").classList.add("d-none");
    document.getElementById("analyticsCategoryEmpty").classList.remove("d-none");
    document.getElementById("analyticsCategoryWrap").classList.add("d-none");
    document.getElementById("bestSellingEmpty").classList.remove("d-none");
    document.getElementById("bestSellingTableWrap").classList.add("d-none");
    document.getElementById("lowestSellingEmpty").classList.remove("d-none");
    document.getElementById("lowestSellingTableWrap").classList.add("d-none");
}
