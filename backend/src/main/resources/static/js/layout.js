/**
 * Injects the shared SaaS sidebar, top navigation bar, loading overlay,
 * toast container, and runs the live backend/MySQL health check on every page.
 */

const NAV_ITEMS = [
    { id: "dashboard", label: "Dashboard", href: "index.html", icon: "bi-grid-1x2-fill", section: "Overview" },
    { id: "upload", label: "Upload Dataset", href: "upload.html", icon: "bi-cloud-arrow-up-fill", section: "Data Pipeline" },
    { id: "analytics", label: "Sales Analytics", href: "analytics.html", icon: "bi-bar-chart-line-fill", section: "Insights" },
    { id: "forecasting", label: "Demand Forecasting", href: "forecasting.html", icon: "bi-graph-up-arrow", section: "Insights" },
    { id: "restocking", label: "Restocking", href: "restocking.html", icon: "bi-box-seam-fill", section: "Operations" },
    { id: "anomalies", label: "Anomaly Detection", href: "anomalies.html", icon: "bi-exclamation-triangle-fill", section: "Operations" },
    { id: "reports", label: "Reports & Export", href: "reports.html", icon: "bi-file-earmark-spreadsheet-fill", section: "Operations" }
];

document.addEventListener("DOMContentLoaded", () => {
    const activePage = document.body.dataset.page || "dashboard";
    const pageTitle = document.body.dataset.title || "Dashboard";

    renderLayoutShell(activePage, pageTitle);
    wireMobileSidebar();
    checkBackendHealth();
    loadDatasetSelector();
});

function renderLayoutShell(activePage, pageTitle) {
    const pageContent = document.getElementById("pageContent");
    if (!pageContent) return;

    let currentSection = "";
    const navHtml = NAV_ITEMS.map((item) => {
        let sectionHtml = "";
        if (item.section !== currentSection) {
            currentSection = item.section;
            sectionHtml = `<div class="nav-section-label">${escapeHtml(currentSection)}</div>`;
        }
        const activeClass = item.id === activePage ? "active" : "";
        return `
            ${sectionHtml}
            <a href="${item.href}" class="sidebar-link ${activeClass}">
                <i class="bi ${item.icon}"></i>
                <span>${escapeHtml(item.label)}</span>
            </a>
        `;
    }).join("");

    const wrapper = document.createElement("div");
    wrapper.className = "app-wrapper";
    wrapper.innerHTML = `
        <div id="sidebarBackdrop" class="sidebar-backdrop"></div>
        <aside id="appSidebar" class="sidebar">
            <a href="index.html" class="sidebar-brand">
                <span class="brand-icon"><i class="bi bi-boxes"></i></span>
                <span class="brand-text">
                    <span class="brand-title">IntelliStock AI</span>
                    <span class="brand-subtitle">Inventory &amp; Demand ML</span>
                </span>
            </a>
            <nav class="sidebar-nav">${navHtml}</nav>
            <div class="sidebar-footer">
                <div class="fw-semibold text-white-50">Dataset-Driven Analytics</div>
                <div>Spring Boot + MySQL + FastAPI</div>
            </div>
        </aside>

        <div class="main-content">
            <header class="topbar">
                <div class="topbar-left">
                    <button id="sidebarToggleBtn" class="btn btn-outline-secondary btn-sm d-lg-none" type="button" aria-label="Toggle navigation">
                        <i class="bi bi-list fs-5"></i>
                    </button>
                    <h1 class="page-title">${escapeHtml(pageTitle)}</h1>
                </div>

                <div class="topbar-right">
                    <select id="activeDatasetSelect" class="form-select form-select-sm dataset-selector" aria-label="Active dataset">
                        <option value="">No dataset selected</option>
                    </select>
                    <span id="backendStatusPill" class="status-pill" title="Backend and MySQL connectivity">
                        <span class="status-dot"></span>
                        <span id="backendStatusText">Checking API...</span>
                    </span>
                    <a href="upload.html" class="btn btn-primary btn-sm d-none d-sm-inline-flex align-items-center gap-1">
                        <i class="bi bi-plus-lg"></i>
                        <span>Upload</span>
                    </a>
                </div>
            </header>

            <main id="mainSlot" class="content-body"></main>
        </div>

        <div id="globalLoadingOverlay" class="loading-overlay">
            <div class="loading-box">
                <div class="spinner-border text-primary mb-2" role="status"></div>
                <div id="globalLoadingText" class="fw-semibold small text-secondary">Loading...</div>
            </div>
        </div>

        <div id="toastContainer" class="toast-container position-fixed bottom-0 end-0 p-3"></div>
    `;

    const mainSlot = wrapper.querySelector("#mainSlot");
    mainSlot.appendChild(pageContent);
    document.body.prepend(wrapper);
}

function wireMobileSidebar() {
    const toggleBtn = document.getElementById("sidebarToggleBtn");
    const sidebar = document.getElementById("appSidebar");
    const backdrop = document.getElementById("sidebarBackdrop");

    const closeSidebar = () => {
        sidebar?.classList.remove("open");
        backdrop?.classList.remove("show");
    };

    toggleBtn?.addEventListener("click", () => {
        sidebar?.classList.toggle("open");
        backdrop?.classList.toggle("show");
    });

    backdrop?.addEventListener("click", closeSidebar);
}

async function checkBackendHealth() {
    const pill = document.getElementById("backendStatusPill");
    const text = document.getElementById("backendStatusText");
    if (!pill || !text) return;

    try {
        const data = await apiRequest("/api/health");
        if (data.status === "UP" && data.database === "CONNECTED") {
            pill.classList.add("connected");
            text.textContent = "API & MySQL Connected";
        } else {
            pill.classList.add("disconnected");
            text.textContent = "DB Disconnected";
        }
    } catch (err) {
        pill.classList.add("disconnected");
        text.textContent = "Backend Offline";
    }
}

/**
 * Loads available datasets into the topbar dropdown once Phase 4/5 API exists.
 * Fails silently with a clean empty state during Phase 3.
 */
async function loadDatasetSelector(preferredId = null) {
    const select = document.getElementById("activeDatasetSelect");
    if (!select) return;

    if (!select.dataset.bound) {
        select.dataset.bound = "true";
        select.addEventListener("change", (e) => {
            setActiveDatasetId(e.target.value);
            window.dispatchEvent(new CustomEvent("datasetChanged", { detail: { datasetId: e.target.value } }));
        });
    }

    try {
        const datasets = await apiRequest("/api/datasets");
        if (!Array.isArray(datasets) || datasets.length === 0) {
            select.innerHTML = `<option value="">No dataset uploaded</option>`;
            setActiveDatasetId("");
            return;
        }
        const savedId = preferredId || getActiveDatasetId();
        select.innerHTML = `<option value="">Select a dataset...</option>` +
            datasets.map((ds) => `<option value="${ds.id}">${escapeHtml(ds.datasetName)} (#${ds.id})</option>`).join("");

        if (savedId && datasets.some((d) => String(d.id) === String(savedId))) {
            select.value = String(savedId);
        } else {
            select.value = String(datasets[0].id);
            setActiveDatasetId(datasets[0].id);
        }
        window.dispatchEvent(new CustomEvent("datasetChanged", { detail: { datasetId: select.value } }));
    } catch (_) {
        // Endpoint unavailable or server offline
    }
}

window.refreshDatasetSelector = loadDatasetSelector;
