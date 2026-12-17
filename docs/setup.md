# Local setup

## Prerequisites

- Java 25 (the Maven project sets `java.version` to 25)
- Maven 3.9 or newer
- Python 3.10 or newer
- MySQL 8, running on the configured host

Installations should be available on `PATH` as `java`, `mvn`, and `py`/`python`. On Windows, the project examples use PowerShell.

## Database

Create the database and schema using `database/schema.sql`. Alternatively, Spring JPA is configured with `ddl-auto=update` and creates/updates mapped tables at startup. Use a local database account and avoid committing credentials.

The backend reads `DB_USERNAME` and `DB_PASSWORD` environment variables. For IDE runs, copy `backend/application-local.properties.example` to `backend/application-local.properties` and fill in local values. That local file is ignored by Git. Default JDBC URL is `jdbc:mysql://localhost:3306/intellistock_db`.

## Start the ML service

```powershell
cd ml-service
py -3.10 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
uvicorn app.main:app --host 127.0.0.1 --port 8000
```

The API health check is `GET http://localhost:8000/health`; the interactive OpenAPI page is at `/docs`.

## Start the backend

In a second terminal:

```powershell
cd backend
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "your-local-password"
mvn spring-boot:run
```

The application serves both UI and API on port 8080. The ML client defaults to `http://localhost:8000`; set `ML_SERVICE_URL` to override it.

## First run

1. Open `http://localhost:8080`.
2. Upload a CSV or Excel file with sale date, product ID, product name, quantity, and unit price. Optional columns include category, revenue, current stock, and supplier lead time.
3. Review the detected column mapping and validation counts, then process the dataset.
4. Use Sales Analytics for historical KPIs, Demand Forecasting to generate forecasts, Restocking to generate recommendations, and Anomaly Detection to scan sales.
5. Use Reports & Export to review the current dataset summary and download available reports as CSV or Excel.

For a sample file, see `sample-data/dmart_synthetic_retail_sales.csv`.

## Configuration notes

- Spring Boot: `backend/src/main/resources/application.properties`
- Test database: `backend/src/test/resources/application.properties` (H2 in MySQL mode)
- Python dependencies: `ml-service/requirements.txt`
- MySQL DDL: `database/schema.sql`
- Upload files are stored under `backend/uploads/` by default; configure `intellistock.storage.upload-dir` to use another local folder.
- Uploaded data and generated results are dataset-specific. Deleting a dataset removes its associated records through foreign-key cascade behavior.
