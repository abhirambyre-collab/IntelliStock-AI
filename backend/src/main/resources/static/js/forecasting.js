/**
 * Connects forecasting.html to Spring Boot ML orchestration & forecast APIs,
 * rendering Historical Sales vs Predicted Demand charts and product forecast tables.
 */

let forecastChart = null;
let cachedForecastData = null;
let selectedHorizon = 7;
let selectedProductCode = "";
let selectedHistoryDays = 90;

document.addEventListener("DOMContentLoaded", () => {
    wireControls();

    window.addEventListener("datasetChanged", (e) => {
        loadForecasts(e.detail?.datasetId);
    });

    const activeId = getActiveDatasetId();
    if (activeId) {
        loadForecasts(activeId);
    }
});

function wireControls() {
    document.querySelectorAll("[data-horizon]").forEach((btn) => {
        btn.addEventListener("click", () => {
            document.querySelectorAll("[data-horizon]").forEach((b) => b.classList.remove("active"));
            btn.classList.add("active");
            btn.blur();
            selectedHorizon = Number(btn.dataset.horizon);
            if (cachedForecastData && cachedForecastData.analyzed) {
                renderForecastView(cachedForecastData);
            }
        });
    });

    document.querySelectorAll("[data-window]").forEach((btn) => {
        btn.addEventListener("click", () => {
            document.querySelectorAll("[data-window]").forEach((b) => b.classList.remove("active"));
            btn.classList.add("active");
            btn.blur();
            selectedHistoryDays = Number(btn.dataset.window);
            if (cachedForecastData && cachedForecastData.analyzed) {
                renderForecastView(cachedForecastData);
            }
        });
    });

    const productSelect = document.getElementById("forecastProductSelect");
    productSelect?.addEventListener("change", (e) => {
        selectedProductCode = e.target.value;
        if (cachedForecastData && cachedForecastData.analyzed) {
            renderForecastView(cachedForecastData);
        }
    });

    const runBtn = document.getElementById("runForecastBtn");
    runBtn?.addEventListener("click", async () => {
        const datasetId = getActiveDatasetId();
        if (!datasetId) {
            showToast("Please select or upload a dataset first.", "warning");
            return;
        }
        await runMlAnalysis(datasetId);
    });
}

async function runMlAnalysis(datasetId) {
    setGlobalLoading(true, "Training Random Forest & Moving Average models via FastAPI...");
    try {
        const data = await apiRequest(`/api/datasets/${datasetId}/analyze`, { method: "POST" });
        cachedForecastData = data;
        populateProductFilter(data.forecasts || []);
        renderForecastView(data);
        showToast("Demand forecasts generated and saved to MySQL!", "success");
    } catch (err) {
        showToast(err.message || "Failed to run ML demand forecasting.", "error");
    } finally {
        setGlobalLoading(false);
    }
}

async function loadForecasts(datasetId) {
    const runBtn = document.getElementById("runForecastBtn");
    if (!datasetId) {
        if (runBtn) runBtn.disabled = true;
        resetForecastView();
        return;
    }
    if (runBtn) runBtn.disabled = false;

    try {
        const data = await apiRequest(`/api/forecast/${datasetId}`);
        cachedForecastData = data;
        if (!data.analyzed) {
            resetForecastView(`Dataset #${datasetId} has not been forecasted yet. Click "Run ML Forecast" above to train models and generate predictions.`);
            return;
        }
        populateProductFilter(data.forecasts || []);
        renderForecastView(data);
    } catch (err) {
        resetForecastView();
        showToast(err.message || "Failed to load forecasts.", "error");
    }
}

function populateProductFilter(forecasts) {
    const select = document.getElementById("forecastProductSelect");
    if (!select) return;

    const seen = new Map();
    forecasts.forEach((f) => {
        if (!seen.has(f.productCode)) {
            seen.set(f.productCode, f.productName);
        }
    });

    const prev = selectedProductCode;
    select.innerHTML = `<option value="">All Products (Aggregated)</option>` +
        Array.from(seen.entries()).map(([code, name]) =>
            `<option value="${escapeHtml(code)}">${escapeHtml(name)} (${escapeHtml(code)})</option>`
        ).join("");

    if (prev && seen.has(prev)) {
        select.value = prev;
    } else {
        selectedProductCode = "";
        select.value = "";
    }
}

function renderForecastView(data) {
    const horizonRows = (data.forecasts || []).filter((f) => Number(f.horizonDays) === selectedHorizon);
    const filteredRows = selectedProductCode
        ? horizonRows.filter((f) => f.productCode === selectedProductCode)
        : horizonRows;

    renderMetricsBanner(filteredRows);
    renderForecastChart(filteredRows);
    renderForecastTable(filteredRows);
}

function renderMetricsBanner(rows) {
    const banner = document.getElementById("forecastMetricsAlert");
    if (!banner || rows.length === 0) {
        banner?.classList.add("d-none");
        return;
    }

    banner.classList.remove("d-none");
    if (rows.length === 1) {
        const r = rows[0];
        const maeText = r.mae !== null && r.mae !== undefined ? Number(r.mae).toFixed(2) : "N/A";
        const rmseText = r.rmse !== null && r.rmse !== undefined ? Number(r.rmse).toFixed(2) : "N/A";
        banner.innerHTML = `
            <strong>${escapeHtml(r.productName)}</strong> &bull;
            Model: <span class="badge badge-soft-info">${escapeHtml(r.modelUsed)}</span> &bull;
            Predicted (${selectedHorizon}d): <strong>${formatNumber(Math.round(Number(r.predictedTotalDemand || 0)))} units</strong> &bull;
            MAE: <strong>${maeText}</strong> &bull;
            RMSE: <strong>${rmseText}</strong><br>
            <span class="text-muted">${escapeHtml(r.reliabilityNote || "")}</span>
        `;
    } else {
        const rfCount = rows.filter((r) => r.modelUsed === "RandomForestRegressor").length;
        const maCount = rows.filter((r) => r.modelUsed === "MovingAverageBaseline").length;
        const totalPredicted = rows.reduce((sum, r) => sum + Number(r.predictedTotalDemand || 0), 0);
        banner.innerHTML = `
            Showing <strong>${selectedHorizon}-day forecast</strong> across <strong>${rows.length}</strong> products &bull;
            Total Predicted Demand: <strong>${formatNumber(Math.round(totalPredicted))} units</strong> &bull;
            Models: <span class="badge badge-soft-success">${rfCount} Random Forest</span>
            <span class="badge badge-soft-warning">${maCount} Moving Average</span>
        `;
    }
}

/**
 * Safely reads numeric values whether serialized in snake_case (actual_qty / predicted_qty)
 * or camelCase (actualQty / predictedQty).
 */
function extractNumericField(point, snakeKey, camelKey) {
    if (!point || typeof point !== "object") return null;
    const raw = point[snakeKey] !== undefined ? point[snakeKey] : point[camelKey];
    if (raw === null || raw === undefined || raw === "") return null;
    const num = Number(raw);
    return Number.isFinite(num) ? num : null;
}

function addDaysIso(isoDateStr, daysToAdd) {
    const [y, m, d] = isoDateStr.split("-").map(Number);
    const dt = new Date(Date.UTC(y, m - 1, d + daysToAdd));
    return dt.toISOString().slice(0, 10);
}

function renderForecastChart(rows) {
    const emptyEl = document.getElementById("forecastChartEmpty");
    const wrapEl = document.getElementById("forecastChartWrap");

    if (!rows || rows.length === 0) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
        return;
    }

    // Aggregate daily historical sales across selected product(s)
    const histMap = new Map();
    const predMap = new Map();

    rows.forEach((r) => {
        (r.historicalSeries || []).forEach((pt) => {
            if (!pt || !pt.date) return;
            const qty = extractNumericField(pt, "actual_qty", "actualQty");
            if (qty !== null) {
                histMap.set(pt.date, (histMap.get(pt.date) || 0) + qty);
            }
        });
    });

    let histDates = Array.from(histMap.keys()).sort();
    const globalLastHistDate = histDates.length > 0 ? histDates[histDates.length - 1] : null;

    if (rows.length > 1 && globalLastHistDate) {
        // Align each product's relative horizon step (Day +1..N) after the dataset's final historical date
        // so aggregated predicted demand sums cleanly across all products without overlapping history.
        rows.forEach((r) => {
            (r.dailyPredictions || []).forEach((pt, idx) => {
                const qty = extractNumericField(pt, "predicted_qty", "predictedQty");
                if (qty !== null) {
                    const alignedDate = addDaysIso(globalLastHistDate, idx + 1);
                    predMap.set(alignedDate, (predMap.get(alignedDate) || 0) + qty);
                }
            });
        });
    } else {
        rows.forEach((r) => {
            (r.dailyPredictions || []).forEach((pt) => {
                if (!pt || !pt.date) return;
                const qty = extractNumericField(pt, "predicted_qty", "predictedQty");
                if (qty !== null) {
                    predMap.set(pt.date, (predMap.get(pt.date) || 0) + qty);
                }
            });
        });
    }

    const predDates = Array.from(predMap.keys()).sort();

    if (histDates.length === 0 && predDates.length === 0) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
        return;
    }

    if (selectedHistoryDays > 0 && histDates.length > selectedHistoryDays) {
        histDates = histDates.slice(-selectedHistoryDays);
    }

    const visibleHistSet = new Set(histDates);
    const allLabels = Array.from(new Set([...histDates, ...predDates])).sort();

    const histSeries = allLabels.map((d) =>
        visibleHistSet.has(d) && histMap.has(d) ? Math.round(histMap.get(d) * 100) / 100 : null
    );
    const predSeries = allLabels.map((d) =>
        predMap.has(d) ? Math.round(predMap.get(d) * 100) / 100 : null
    );

    const firstForecastIdx = predDates.length > 0 ? allLabels.indexOf(predDates[0]) : -1;
    const histPointRadius = histDates.length > 120 ? 1 : (histDates.length > 45 ? 2 : 3.5);

    emptyEl.classList.add("d-none");
    wrapEl.classList.remove("d-none");

    const ctx = document.getElementById("forecastChart").getContext("2d");
    if (forecastChart) {
        forecastChart.destroy();
    }

    const forecastZonePlugin = {
        id: "forecastZoneHighlight",
        beforeDatasetsDraw(chart) {
            if (firstForecastIdx < 0) return;
            const { ctx: c, chartArea, scales } = chart;
            if (!chartArea || !scales.x) return;

            const startX = scales.x.getPixelForValue(firstForecastIdx);
            c.save();
            // Subtle shaded forecast background zone
            c.fillStyle = "rgba(16, 185, 129, 0.06)";
            c.fillRect(startX, chartArea.top, chartArea.right - startX, chartArea.bottom - chartArea.top);

            // Vertical divider line marking forecast start
            c.strokeStyle = "rgba(16, 185, 129, 0.55)";
            c.lineWidth = 1.5;
            c.setLineDash([4, 4]);
            c.beginPath();
            c.moveTo(startX, chartArea.top);
            c.lineTo(startX, chartArea.bottom);
            c.stroke();

            c.fillStyle = "#059669";
            c.font = "600 11px Inter, sans-serif";
            c.textAlign = startX > chartArea.right - 95 ? "right" : "left";
            const labelX = startX > chartArea.right - 95 ? startX - 6 : startX + 6;
            c.fillText("Forecast Start", labelX, chartArea.top + 14);
            c.restore();
        }
    };

    forecastChart = new Chart(ctx, {
        type: "line",
        data: {
            labels: allLabels,
            datasets: [
                {
                    label: "Historical Sales (Units)",
                    data: histSeries,
                    borderColor: "#2563eb",
                    backgroundColor: "rgba(37, 99, 235, 0.08)",
                    borderWidth: 2.25,
                    tension: 0.25,
                    fill: true,
                    spanGaps: false,
                    pointRadius: histPointRadius,
                    pointHoverRadius: 5,
                    pointBackgroundColor: "#2563eb"
                },
                {
                    label: `Predicted Demand (${selectedHorizon}d)`,
                    data: predSeries,
                    borderColor: "#10b981",
                    backgroundColor: "rgba(16, 185, 129, 0.14)",
                    borderDash: [6, 4],
                    borderWidth: 2.75,
                    tension: 0.25,
                    fill: true,
                    spanGaps: false,
                    pointRadius: 3.5,
                    pointHoverRadius: 6,
                    pointBackgroundColor: "#10b981"
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            interaction: { mode: "index", intersect: false },
            plugins: {
                legend: {
                    position: "top",
                    labels: { usePointStyle: true, padding: 16 }
                },
                tooltip: {
                    backgroundColor: "rgba(15, 23, 42, 0.92)",
                    padding: 10,
                    callbacks: {
                        title: (items) => (items.length ? `Date: ${items[0].label}` : ""),
                        label(item) {
                            const val = item.parsed.y;
                            if (val === null || val === undefined || Number.isNaN(val)) return null;
                            return `${item.dataset.label}: ${Number(val).toLocaleString("en-IN", { maximumFractionDigits: 2 })} units`;
                        }
                    }
                }
            },
            scales: {
                x: {
                    title: { display: true, text: "Date", font: { weight: "600", size: 12 } },
                    grid: { color: "rgba(148, 163, 184, 0.14)" },
                    ticks: {
                        autoSkip: true,
                        maxTicksLimit: 12,
                        maxRotation: 35,
                        minRotation: 0
                    }
                },
                y: {
                    beginAtZero: true,
                    grace: "12%",
                    title: { display: true, text: "Units Sold / Predicted Units", font: { weight: "600", size: 12 } },
                    grid: { color: "rgba(148, 163, 184, 0.18)" },
                    ticks: {
                        callback: (v) => formatNumber(v)
                    }
                }
            }
        },
        plugins: [forecastZonePlugin]
    });
}

function renderForecastTable(rows) {
    const emptyEl = document.getElementById("forecastTableEmpty");
    const wrapEl = document.getElementById("forecastTableWrap");
    const tbody = document.getElementById("forecastTableBody");
    const badge = document.getElementById("forecastTableCountBadge");

    if (!rows || rows.length === 0) {
        emptyEl.classList.remove("d-none");
        wrapEl.classList.add("d-none");
        badge.classList.add("d-none");
        return;
    }

    emptyEl.classList.add("d-none");
    wrapEl.classList.remove("d-none");
    badge.classList.remove("d-none");
    badge.textContent = `${rows.length} product(s) • ${selectedHorizon}d`;

    tbody.innerHTML = rows.map((r) => {
        const modelBadge = r.modelUsed === "RandomForestRegressor"
            ? "badge-soft-success"
            : (r.modelUsed === "MovingAverageBaseline" ? "badge-soft-warning" : "badge-soft-danger");
        const maeStr = r.mae !== null && r.mae !== undefined ? Number(r.mae).toFixed(2) : "—";
        const rmseStr = r.rmse !== null && r.rmse !== undefined ? Number(r.rmse).toFixed(2) : "—";
        return `
            <tr>
                <td>
                    <div class="fw-semibold">${escapeHtml(r.productName)}</div>
                    <div class="text-muted" style="font-size: 0.75rem;"><code>${escapeHtml(r.productCode)}</code></div>
                </td>
                <td><span class="badge text-bg-light border">${escapeHtml(r.category)}</span></td>
                <td class="text-end text-nowrap">${r.horizonDays}d</td>
                <td class="text-end fw-semibold text-nowrap">${formatNumber(Math.round(Number(r.predictedTotalDemand || 0)))}</td>
                <td class="text-end text-nowrap">${Number(r.predictedDailyAvg || 0).toFixed(1)}</td>
                <td class="text-nowrap"><span class="badge ${modelBadge}">${escapeHtml(r.modelUsed)}</span></td>
                <td class="text-end text-nowrap">${maeStr}</td>
                <td class="text-end text-nowrap">${rmseStr}</td>
                <td class="small text-muted" style="min-width: 240px; max-width: 340px;">${escapeHtml(r.reliabilityNote || "")}</td>
            </tr>
        `;
    }).join("");
}

function resetForecastView(customMsg = null) {
    if (forecastChart) {
        forecastChart.destroy();
        forecastChart = null;
    }
    document.getElementById("forecastMetricsAlert")?.classList.add("d-none");
    const chartEmpty = document.getElementById("forecastChartEmpty");
    chartEmpty.classList.remove("d-none");
    if (customMsg) {
        const desc = chartEmpty.querySelector(".empty-state-desc");
        if (desc) desc.textContent = customMsg;
    }
    document.getElementById("forecastChartWrap").classList.add("d-none");
    document.getElementById("forecastTableEmpty").classList.remove("d-none");
    document.getElementById("forecastTableWrap").classList.add("d-none");
    document.getElementById("forecastTableCountBadge").classList.add("d-none");
}
