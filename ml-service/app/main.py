import sys
import joblib
import numpy as np
import pandas as pd
import sklearn
from fastapi import FastAPI, HTTPException

from .anomaly_detection import detect_sales_anomalies
from .forecasting import generate_forecasts
from .preprocessing import summarize_preprocessed_dataset
from .restocking import calculate_restock_recommendations
from .schemas import (
    AnomalyRequest,
    AnomalyResponse,
    ForecastRequest,
    ForecastResponse,
    HealthResponse,
    PreprocessRequest,
    PreprocessResponse,
    RestockRequest,
    RestockResponse,
)

app = FastAPI(
    title="IntelliStock AI ML Service",
    description="Demand forecasting, smart restocking, and sales anomaly detection microservice.",
    version="1.0.0",
)


@app.get("/health", response_model=HealthResponse)
@app.get("/api/ml/health", response_model=HealthResponse)
def health_check():
    """Returns ML microservice status and active scientific library versions."""
    return HealthResponse(
        status="UP",
        service="IntelliStock AI ML Service",
        python_version=sys.version.split()[0],
        libraries={
            "pandas": pd.__version__,
            "numpy": np.__version__,
            "scikit_learn": sklearn.__version__,
            "joblib": joblib.__version__,
        },
    )


@app.post("/api/ml/preprocess", response_model=PreprocessResponse)
def preprocess_dataset(request: PreprocessRequest):
    """
    Validates, aggregates by (product_code, sale_date), and summarizes
    historical sales time-series readiness before forecasting.
    """
    try:
        result = summarize_preprocessed_dataset(
            dataset_id=request.dataset_id,
            sales_records=request.sales_records,
            products=request.products,
        )
        return PreprocessResponse(**result)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))


@app.post("/api/ml/forecast", response_model=ForecastResponse)
def forecast_demand(request: ForecastRequest):
    """
    Trains demand forecasting models (Moving Average baseline + RandomForestRegressor)
    using chronological train/test splits and returns 7-day and 30-day forecasts.
    """
    try:
        result = generate_forecasts(
            dataset_id=request.dataset_id,
            sales_records=request.sales_records,
            products=request.products,
            horizons=request.horizons,
        )
        return ForecastResponse(**result)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))


@app.post("/api/ml/restock", response_model=RestockResponse)
def recommend_restock(request: RestockRequest):
    """
    Calculates explainable reorder points, safety stock, stockout risk statuses,
    and non-negative recommended order quantities per product.
    """
    try:
        result = calculate_restock_recommendations(
            dataset_id=request.dataset_id,
            sales_records=request.sales_records,
            products=request.products,
            forecast_outputs=request.forecasts,
        )
        return RestockResponse(**result)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))


@app.post("/api/ml/anomalies", response_model=AnomalyResponse)
def detect_anomalies(request: AnomalyRequest):
    """
    Detects unusual sales spikes and drops using Statistical Z-Score
    and Scikit-learn IsolationForest.
    """
    try:
        result = detect_sales_anomalies(
            dataset_id=request.dataset_id,
            sales_records=request.sales_records,
            products=request.products,
        )
        return AnomalyResponse(**result)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))
