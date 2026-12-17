# Testing and validation

## Automated checks

Run backend integration tests with the H2 in-memory database:

```powershell
cd backend
mvn test
```

Run Python service tests:

```powershell
cd ml-service
.\.venv\Scripts\Activate.ps1
python -m pytest -v
```

Check browser JavaScript syntax with Node:

```powershell
node --check backend/src/main/resources/static/js/reports.js
```

Spring tests use a separate H2 database and do not require a running MySQL server or FastAPI service for their mocked ML integration cases. A full live run still needs MySQL and FastAPI.

## Test coverage

- Upload validation for CSV, XLSX, XLS, column aliases, malformed files, and preview/list/delete behavior.
- Dataset processing, duplicate cleanup, invalid row handling, persistence, processing history, and duplicate processing protection.
- Analytics aggregation, forecasting request/response integration, restocking recommendation persistence, and anomaly detection persistence/filtering.
- Static page delivery, including the Reports page and its JavaScript asset.
- Reports end-to-end flow: upload and process a small dataset, inspect combined summary KPIs, export a summary CSV, export a full XLSX workbook, and inspect workbook sheets.
- ML tests cover health, preprocessing, forecasts for full/short series, restocking, and anomalies using synthetic inputs.

## Manual end-to-end checklist

With MySQL, FastAPI, and Spring Boot running:

1. Confirm `/api/health` reports the database connected and `/api/health/ml` reports the ML service available.
2. Upload a valid CSV and XLSX file; inspect preview and column mapping.
3. Process the dataset and check processing counts and history.
4. Review analytics and compare totals to the source file.
5. Run forecasts for 7 days and 30 days, both aggregated and product-specific; confirm the chart uses the backend values and appropriate labels.
6. Generate restock recommendations and run anomaly detection; verify filtering by product/status where available.
7. Open Reports & Export, change the active dataset, and confirm the analysis summary updates.
8. Download an executive summary CSV, forecast CSV/XLSX, restock CSV/XLSX, and full workbook when those analyses are available. Confirm file names, contents, and workbook sheets.
9. Check browser console and network requests for errors, and exercise empty, unprocessed, and missing-dataset states.

## Current environment run

- Backend `mvn test -q`: **15 tests passed, 0 failures, 0 errors**. This includes the new report integration test, which covers upload → process → summary → CSV and full XLSX export. Static page coverage includes `/js/reports.js`.
- Reports JavaScript `node --check`: passed.
- Live services: Spring health returned `UP` with MySQL `CONNECTED`; FastAPI `/health` returned `UP` (the running service reports Python 3.7.0).
- Browser check: after a hard refresh, Reports loaded dataset #6 and rendered its real KPIs, category breakdown, top products, forecasts, restocking state, and anomaly counts. This resolved the older page shown in the supplied screenshot, which had been served from the browser's cached page state.
- Live report APIs for dataset #6: summary `200`; summary CSV `200` (1,774 bytes); full XLSX `200` (252,718 bytes), both with attachment filenames.
- Python suite: **not run**. The checked-in `ml-service/venv` points to `C:\Users\abhir\AppData\Local\Programs\Python\Python37`, which is not present; starting its bundled interpreter fails to load the `encodings` standard library. The already-running FastAPI process was health-checked, but its pytest suite still needs a valid local Python installation.
- The complete browser walk through upload, processing, forecasting, restocking, and anomalies was not repeated in this session. Existing backend integration coverage exercises those modules; use the manual checklist above once the Python environment is repaired to complete the full cross-service UI walkthrough.

## Troubleshooting

- **Maven cannot resolve dependencies:** confirm network access to Maven Central, then rerun `mvn test`.
- **Python venv cannot start:** install a supported Python interpreter and recreate the venv using the setup guide; do not reuse a venv copied from another machine.
- **Backend reports database disconnected:** check MySQL is running, the database exists, and `DB_USERNAME`/`DB_PASSWORD` match the local account.
- **ML requests fail:** check the FastAPI health endpoint and `ML_SERVICE_URL`.
- **Reports page appears outdated:** restart the Spring Boot process and hard-refresh the browser; static resources can remain old in an already running process or cached tab.
- **Export is disabled:** process the dataset first. Forecast, restock, and anomaly exports also require their respective analysis to be run.
