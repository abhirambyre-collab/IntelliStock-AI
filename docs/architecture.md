# IntelliStock AI – Architecture Overview

## 1. High-Level System Architecture

```
+---------------------------------------------------------------+
|  Browser (HTML5 + CSS3 + Bootstrap 5 + Vanilla JS + Chart.js) |
+-------------------------------+-------------------------------+
                                | HTTP / REST (JSON + Multipart)
                                v
+---------------------------------------------------------------+
|          Spring Boot 3 Backend (Java, port 8080)              |
|  - Controllers (REST APIs)                                    |
|  - Services (Validation, Analytics, Orchestration, Reports)   |
|  - Repositories (Spring Data JPA / Hibernate)                 |
|  - ML Client (RestTemplate / WebClient -> FastAPI)            |
+---------------+-------------------------------+---------------+
                | JDBC / SQL                    | HTTP / JSON
                v                               v
+-------------------------------+   +---------------------------+
|     MySQL 8.0 Database        |   |  Python FastAPI Service   |
|  (intellistock_db, port 3306) |   |     (ML, port 8000)       |
|  - datasets                   |   |  - preprocessing.py       |
|  - products                   |   |  - forecasting.py         |
|  - sales_records              |   |  - restocking.py          |
|  - forecast_results           |   |  - anomaly_detection.py   |
|  - restock_recommendations    |   +---------------------------+
|  - anomaly_records            |
+-------------------------------+
```

## 2. Design Principles
- **Single Coordinator**: The frontend talks *only* to Spring Boot. Spring Boot persists data in MySQL and coordinates calls to the Python ML microservice.
- **No Fake Results**: All KPIs, charts, forecasts, restock quantities, and anomaly alerts are computed directly from the uploaded dataset.
- **Beginner-Friendly & Modular**: Clear separation between Controller, Service, Repository, Entity, DTO, and ML Python modules.

## 3. Request and Data Flow

1. The upload UI sends a CSV/XLS/XLSX file to `POST /api/datasets/upload`.
2. The parser validates columns and rows, creates a dataset record, stores the source file under the configured upload directory, and returns a preview with column mappings.
3. `POST /api/datasets/{id}/process` normalizes values, skips duplicates and invalid records, and stores dataset products, categories, sales rows, and a processing history entry.
4. Analytics endpoints aggregate persisted sales directly. Forecasting, restocking, and anomaly detection pass dataset-specific product and sales data through Spring's ML client to FastAPI, then persist results for later reads.
5. The Reports service combines persisted results with sales analytics. Its summary endpoint powers the report page, and its export endpoint generates CSV or a multi-sheet XLSX workbook.

## 4. Backend Module Responsibilities

| Package | Responsibility |
| --- | --- |
| `controller` | HTTP routes and request/response wiring |
| `service` | Validation, orchestration, calculations, persistence workflows, and report generation |
| `repository` | Spring Data access to dataset-scoped entities |
| `entity` | JPA mappings for datasets, sales, products, forecasts, restock, anomalies, and processing history |
| `dto` | API contracts and ML-service request/response models |
| `client` | HTTP communication from Spring Boot to FastAPI |
| `exception` | Consistent API errors for invalid requests and missing resources |
| `config` | HTTP client, CORS, and startup configuration |

## 5. Main Data Relationships

- A dataset owns categories, products, sales rows, forecast results, restock recommendations, anomalies, and processing history.
- A product belongs to one dataset and category; product codes are unique within a dataset.
- Sales rows refer to both their dataset and product and are indexed by dataset/date and product/date.
- ML result rows refer to the dataset and product. Forecast daily predictions are retained as JSON alongside horizon totals and evaluation metrics.
- Deleting a dataset cascades to its relational result data.

See `database/schema.sql` for the MySQL DDL and [api-reference.md](api-reference.md) for routes.

## 6. Frontend

Pages are static resources served from `backend/src/main/resources/static`. `js/api.js` provides shared API, dataset selection, formatting, and toast helpers. `js/layout.js` creates the common sidebar/top bar and publishes the active dataset as a `datasetChanged` event. Feature scripts load data for the selected dataset and update the relevant views. The Reports page uses the same event to refresh summary data and enable only exports supported by the selected dataset's analysis state.
