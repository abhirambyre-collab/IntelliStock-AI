<<<<<<< HEAD
# IntelliStock AI

IntelliStock AI is a dataset-driven inventory management and demand forecasting application. It combines sales analytics, demand forecasts, restocking recommendations, anomaly detection, and CSV/Excel reporting.

## Stack

- **Web UI:** HTML, Bootstrap, vanilla JavaScript, Chart.js
- **Application API:** Java 25, Spring Boot 3.5, Spring Data JPA, Apache POI, Apache Commons CSV
- **Database:** MySQL 8
- **ML API:** Python, FastAPI, pandas, NumPy, scikit-learn

The browser calls Spring Boot. Spring Boot persists data in MySQL and calls FastAPI for ML operations.

## Repository map

```text
backend/       Spring Boot app, static UI, integration tests
database/      MySQL schema
docs/          Architecture, setup, API, and test documentation
ml-service/    FastAPI app and Python tests
sample-data/   Synthetic retail sales CSV
```

## Local setup

1. Install Java 25, Maven 3.9+, Python 3.10+, and MySQL 8.
2. Create the database and tables with `database/schema.sql` (or let Hibernate create/update them).
3. Create a Python environment and install ML dependencies:

   ```powershell
   cd ml-service
   py -3.10 -m venv .venv
   .\.venv\Scripts\Activate.ps1
   python -m pip install -r requirements.txt
   uvicorn app.main:app --host 127.0.0.1 --port 8000
   ```

4. In another terminal, set database credentials and start Spring Boot:

   ```powershell
   cd backend
   $env:DB_USERNAME = "root"
   $env:DB_PASSWORD = "your-local-password"
   mvn spring-boot:run
   ```

   Spring Boot uses `http://localhost:8080` and the ML service defaults to `http://localhost:8000`. Override the ML URL with `ML_SERVICE_URL` if needed. An optional untracked `backend/application-local.properties` can hold local Spring configuration; use `application-local.properties.example` as a template.

5. Open [http://localhost:8080](http://localhost:8080), upload a CSV or Excel dataset, process it, then use the analytics, forecasting, restocking, anomaly, and reports pages. A documented sample format is available in `sample-data/`.

More detail: [local setup](docs/setup.md), [API reference](docs/api-reference.md), [architecture](docs/architecture.md), and [testing](docs/testing.md).

## Dataset fields

Uploads need a sale date, product identifier, product name, quantity sold, and unit price. Category, revenue, current stock, and supplier lead time are supported; the parser can infer or default some optional values. The upload page reports the detected column mapping and rejected/duplicate rows.

## Feature status

The project includes dataset upload and processing, sales analytics, demand forecasting, restocking recommendations, anomaly detection, analysis summaries, and CSV/Excel exports. Phase 13 adds regression coverage and operational documentation. Test results and environment limits are recorded in [testing.md](docs/testing.md).

> The included sample dataset is synthetic and intended for demonstration and testing.
=======
# IntelliStock-AI
IntelliStock AI is an AI-powered inventory management system that analyzes retail sales data, predicts future product demand, identifies low and critical stock levels, and provides intelligent restocking recommendations to reduce stockouts and overstocking.
>>>>>>> c636c4b5c54c387d5f34113730e170a5523b4cc9
