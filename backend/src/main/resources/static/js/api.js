/**
 * Shared API client, state helpers, notifications, and formatters
 * for the IntelliStock AI frontend.
 */

const API_BASE = ""; // Same origin when served by Spring Boot on port 8080
const ACTIVE_DATASET_KEY = "intellistock_active_dataset_id";

/**
 * Wrapper around fetch() that handles JSON responses and errors consistently.
 */
async function apiRequest(path, options = {}) {
    const response = await fetch(`${API_BASE}${path}`, options);
    const contentType = response.headers.get("content-type") || "";
    const isJson = contentType.includes("application/json");
    const payload = isJson ? await response.json() : await response.text();

    if (!response.ok) {
        const message =
            (payload && typeof payload === "object" && (payload.message || payload.error)) ||
            `Request failed with status ${response.status}`;
        const err = new Error(message);
        err.status = response.status;
        err.payload = payload;
        throw err;
    }
    return payload;
}

/**
 * Uploads FormData using XMLHttpRequest so callers receive live progress events.
 */
function uploadFormDataWithProgress(path, formData, onProgress) {
    return new Promise((resolve, reject) => {
        const xhr = new XMLHttpRequest();
        xhr.open("POST", `${API_BASE}${path}`, true);
        xhr.timeout = 300000; // 5 minutes for large datasets

        xhr.upload.addEventListener("progress", (event) => {
            if (event.lengthComputable && typeof onProgress === "function") {
                const percent = Math.round((event.loaded / event.total) * 100);
                onProgress(percent);
            }
        });

        xhr.addEventListener("load", () => {
            const contentType = xhr.getResponseHeader("content-type") || "";
            let payload = xhr.responseText;
            if (contentType.includes("application/json") && xhr.responseText) {
                try {
                    payload = JSON.parse(xhr.responseText);
                } catch (_) {
                    // Keep text fallback
                }
            }

            if (xhr.status >= 200 && xhr.status < 300) {
                resolve(payload);
            } else {
                const message =
                    (payload && typeof payload === "object" && (payload.message || payload.error)) ||
                    `Upload failed with status ${xhr.status}`;
                const err = new Error(message);
                err.status = xhr.status;
                err.payload = payload;
                reject(err);
            }
        });

        xhr.addEventListener("error", () => {
            reject(new Error("Connection failed or reset while uploading. Ensure the Spring Boot server was restarted and file size is within 200 MB."));
        });

        xhr.addEventListener("timeout", () => {
            reject(new Error("Upload timed out while processing the dataset."));
        });

        xhr.send(formData);
    });
}

/**
 * Gets or sets the currently selected dataset ID in localStorage.
 */
function getActiveDatasetId() {
    return localStorage.getItem(ACTIVE_DATASET_KEY);
}

function setActiveDatasetId(datasetId) {
    if (datasetId) {
        localStorage.setItem(ACTIVE_DATASET_KEY, String(datasetId));
    } else {
        localStorage.removeItem(ACTIVE_DATASET_KEY);
    }
}

/**
 * Shows or hides the global full-screen loading spinner.
 */
function setGlobalLoading(visible, text = "Processing request...") {
    const overlay = document.getElementById("globalLoadingOverlay");
    const label = document.getElementById("globalLoadingText");
    if (!overlay) return;
    if (label) label.textContent = text;
    overlay.classList.toggle("show", visible);
}

/**
 * Displays a Bootstrap toast notification in the bottom-right corner.
 */
function showToast(message, type = "info") {
    const container = document.getElementById("toastContainer");
    if (!container) return;

    const bgMap = {
        success: "text-bg-success",
        error: "text-bg-danger",
        warning: "text-bg-warning",
        info: "text-bg-primary"
    };
    const cls = bgMap[type] || bgMap.info;

    const toastEl = document.createElement("div");
    toastEl.className = `toast align-items-center ${cls} border-0`;
    toastEl.setAttribute("role", "alert");
    toastEl.innerHTML = `
        <div class="d-flex">
            <div class="toast-body">${escapeHtml(message)}</div>
            <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button>
        </div>
    `;

    container.appendChild(toastEl);
    const toast = new bootstrap.Toast(toastEl, { delay: 4000 });
    toast.show();
    toastEl.addEventListener("hidden.bs.toast", () => toastEl.remove());
}

/**
 * Escapes HTML special characters to safely render dynamic strings.
 */
function escapeHtml(value) {
    if (value === null || value === undefined) return "";
    return String(value)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}

function formatCurrency(value) {
    if (value === null || value === undefined || isNaN(value)) return "—";
    return new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR",
        maximumFractionDigits: 2
    }).format(Number(value));
}

function formatNumber(value) {
    if (value === null || value === undefined || isNaN(value)) return "—";
    return new Intl.NumberFormat("en-IN").format(Number(value));
}
