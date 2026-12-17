# API reference

The browser calls the Spring Boot API on the same origin (`http://localhost:8080`). JSON APIs return Spring's standard error response for invalid input, missing resources, and unavailable operations. The FastAPI service is called by Spring Boot; the UI does not call it directly.

## Spring Boot endpoints

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/api/health` | Backend and database health |
| `GET` | `/api/health/ml` | ML-service connectivity through Spring |
| `POST` | `/api/datasets/upload` | Multipart upload; fields `file` and optional `datasetName` |
| `GET` | `/api/datasets` | List datasets |
| `GET` | `/api/datasets/{id}` | Dataset metadata |
| `GET` | `/api/datasets/{id}/preview` | Upload validation and preview |
| `DELETE` | `/api/datasets/{id}` | Delete dataset and its related data |
| `POST` | `/api/datasets/{id}/process` | Clean and persist uploaded records |
| `GET` | `/api/datasets/{id}/processing-status` | Current processing status |
| `GET` | `/api/datasets/{id}/processing-summary` | Latest processing run counts |
| `GET` | `/api/datasets/{id}/processing-history` | Processing run history |
| `GET` | `/api/datasets/{id}/products` | Products found during processing |
| `GET` | `/api/datasets/{id}/sales?page=0&size=25&productId=` | Paginated processed sales |
| `GET` | `/api/analytics/{datasetId}/summary` | Sales KPI summary |
| `GET` | `/api/analytics/{datasetId}/sales` | Daily, weekly, monthly, category, and product analytics |
| `POST` | `/api/datasets/{id}/analyze` | Generate and persist demand forecasts (Spring calls FastAPI) |
| `GET` | `/api/forecast/{datasetId}?horizon=7` | Forecast results and time series, optionally filtered by horizon |
| `GET` | `/api/restock/{datasetId}?status=` | Persisted restock recommendations, optionally filtered by stock status |
| `POST` | `/api/restock/{datasetId}/generate` | Generate restock recommendations |
| `GET` | `/api/anomalies/{datasetId}?type=` | Persisted anomalies, optionally filtered by type |
| `POST` | `/api/anomalies/{datasetId}/detect` | Run anomaly detection |
| `GET` | `/api/reports/{datasetId}/summary` | Combined dataset analysis summary |
| `GET` | `/api/reports/{datasetId}/export?type={type}&format={format}` | Download a report |

Report `type` values are `summary`, `forecast`, `restock`, `anomalies`, and `full`. `format` accepts `csv`, `xlsx`, or `excel` (an alias for `xlsx`). Forecast, restock, and anomaly exports require the corresponding analysis to have been run. `summary` and `full` require a processed dataset. Downloads are returned with an attachment filename in `Content-Disposition`.

## FastAPI endpoints

FastAPI is normally reached through Spring's ML client. Direct local endpoints are:

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/health` or `/api/ml/health` | Health and library versions |
| `POST` | `/api/ml/preprocess` | Summarize cleaned time-series readiness |
| `POST` | `/api/ml/forecast` | Return product historical series and 7/30-day forecasts |
| `POST` | `/api/ml/restock` | Return order quantities and stock status |
| `POST` | `/api/ml/anomalies` | Detect unusual spikes and drops |

FastAPI's interactive schema is available at `http://localhost:8000/docs` when running locally. Request and response models are defined in `ml-service/app/schemas.py`.

## CSV/XLSX input

The parser maps common aliases to canonical fields. Required values are sale date, product identifier, product name, quantity sold, and unit price. Category, revenue, stock, and lead time are optional or derivable/defaultable. The upload response includes a column mapping, validation counts, and preview rows. Processing removes duplicate sales rows and persists the normalized records used by later modules.
