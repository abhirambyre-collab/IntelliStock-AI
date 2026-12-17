import csv
import os
from datetime import date, timedelta
from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_health_endpoint():
    response = client.get("/health")
    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "UP"
    assert "pandas" in body["libraries"]
    assert "scikit_learn" in body["libraries"]


def test_preprocess_aggregates_and_fills_missing_days():
    payload = {
        "dataset_id": 1,
        "products": [
            {
                "product_code": "P101",
                "product_name": "Basmati Rice 5kg",
                "category": "Grocery",
                "unit_price": 350.0,
                "current_stock": 45,
                "supplier_lead_time": 5,
            }
        ],
        "sales_records": [
            {"product_code": "P101", "sale_date": "2026-01-01", "quantity_sold": 10, "unit_price": 350.0, "revenue": 3500.0},
            {"product_code": "P101", "sale_date": "2026-01-01", "quantity_sold": 5, "unit_price": 350.0, "revenue": 1750.0},
            {"product_code": "P101", "sale_date": "2026-01-03", "quantity_sold": 15, "unit_price": 350.0, "revenue": 5250.0},
            {"product_code": "P101", "sale_date": "bad-date", "quantity_sold": 5, "unit_price": 350.0, "revenue": 1750.0},
        ],
    }

    response = client.post("/api/ml/preprocess", json=payload)
    assert response.status_code == 200
    data = response.json()
    assert data["dataset_id"] == 1
    assert data["total_input_records"] == 4
    assert data["aggregated_daily_rows"] == 2
    assert data["product_count"] == 1
    assert len(data["warnings"]) == 1

    stats = data["product_stats"][0]
    assert stats["product_code"] == "P101"
    assert stats["total_days_observed"] == 3
    assert stats["total_quantity"] == 30
    assert stats["avg_daily_quantity"] == 10.0
    assert stats["ready_for_ml"] is False


def test_forecast_handles_full_ml_short_series_and_insufficient_data():
    start = date(2026, 1, 1)
    sales_records = []

    # P101: 40 days of seasonal data -> triggers chronological RandomForest evaluation
    for i in range(40):
        d = start + timedelta(days=i)
        qty = 20 + (6 if d.weekday() >= 5 else 0) + (i % 5)
        sales_records.append({
            "product_code": "P101",
            "sale_date": d.isoformat(),
            "quantity_sold": qty,
            "unit_price": 350.0,
        })

    # P102: 6 days -> MovingAverageBaseline
    for i in range(6):
        d = start + timedelta(days=i)
        sales_records.append({
            "product_code": "P102",
            "sale_date": d.isoformat(),
            "quantity_sold": 12 + i,
            "unit_price": 150.0,
        })

    # P103: 2 days -> InsufficientDataBaseline
    for i in range(2):
        d = start + timedelta(days=i)
        sales_records.append({
            "product_code": "P103",
            "sale_date": d.isoformat(),
            "quantity_sold": 8,
            "unit_price": 100.0,
        })

    payload = {
        "dataset_id": 2,
        "horizons": [7, 30],
        "products": [
            {"product_code": "P101", "product_name": "Basmati Rice 5kg", "category": "Grocery", "unit_price": 350.0, "current_stock": 45, "supplier_lead_time": 5},
            {"product_code": "P102", "product_name": "Sunflower Oil 1L", "category": "Grocery", "unit_price": 150.0, "current_stock": 85, "supplier_lead_time": 4},
            {"product_code": "P103", "product_name": "New Item", "category": "Snacks", "unit_price": 100.0, "current_stock": 10, "supplier_lead_time": 3},
        ],
        "sales_records": sales_records,
    }

    response = client.post("/api/ml/forecast", json=payload)
    assert response.status_code == 200
    body = response.json()
    assert body["product_count"] == 3

    by_code = {f["product_code"]: f for f in body["forecasts"]}

    # Verify P101 (40 days)
    f101 = by_code["P101"]
    assert f101["days_observed"] == 40
    assert f101["model_used"] in ("RandomForestRegressor", "MovingAverageBaseline")
    assert f101["mae"] is not None
    assert f101["rmse"] is not None
    assert len(f101["historical_series"]) == 40
    assert [h["horizon_days"] for h in f101["horizons"]] == [7, 30]
    assert len(f101["horizons"][0]["daily_predictions"]) == 7
    assert len(f101["horizons"][1]["daily_predictions"]) == 30
    assert f101["horizons"][0]["predicted_total_demand"] > 0

    # Verify P102 (6 days -> MovingAverageBaseline)
    f102 = by_code["P102"]
    assert f102["model_used"] == "MovingAverageBaseline"
    assert f102["mae"] is not None

    # Verify P103 (2 days -> InsufficientDataBaseline)
    f103 = by_code["P103"]
    assert f103["model_used"] == "InsufficientDataBaseline"
    assert f103["mae"] is None
    assert "Insufficient" in f103["reliability_note"]


def test_forecast_on_synthetic_dmart_csv():
    csv_path = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "sample-data", "dmart_synthetic_retail_sales.csv"))
    products = {}
    sales_records = []

    with open(csv_path, "r", encoding="utf-8") as f:
        reader = csv.DictReader(f)
        for row in reader:
            code = row["Product_ID"]
            if code not in products:
                products[code] = {
                    "product_code": code,
                    "product_name": row["Product_Name"],
                    "category": row["Category"],
                    "unit_price": float(row["Unit_Price"]),
                    "current_stock": int(row["Current_Stock"]),
                    "supplier_lead_time": int(row["Supplier_Lead_Time"]),
                }
            sales_records.append({
                "product_code": code,
                "sale_date": row["Date"],
                "quantity_sold": int(row["Quantity_Sold"]),
                "unit_price": float(row["Unit_Price"]),
                "revenue": float(row["Revenue"]),
            })

    response = client.post(
        "/api/ml/forecast",
        json={
            "dataset_id": 10,
            "horizons": [7, 30],
            "products": list(products.values()),
            "sales_records": sales_records,
        },
    )
    assert response.status_code == 200
    body = response.json()
    assert body["product_count"] == 12
    for fc in body["forecasts"]:
        assert fc["days_observed"] == 90
        assert fc["mae"] is not None and fc["mae"] >= 0
        assert fc["rmse"] is not None and fc["rmse"] >= 0
        assert len(fc["horizons"]) == 2


def test_restock_recommendations_on_synthetic_csv():
    csv_path = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "sample-data", "dmart_synthetic_retail_sales.csv"))
    products = {}
    sales_records = []

    with open(csv_path, "r", encoding="utf-8") as f:
        reader = csv.DictReader(f)
        for row in reader:
            code = row["Product_ID"]
            if code not in products:
                products[code] = {
                    "product_code": code,
                    "product_name": row["Product_Name"],
                    "category": row["Category"],
                    "unit_price": float(row["Unit_Price"]),
                    "current_stock": int(row["Current_Stock"]),
                    "supplier_lead_time": int(row["Supplier_Lead_Time"]),
                }
            sales_records.append({
                "product_code": code,
                "sale_date": row["Date"],
                "quantity_sold": int(row["Quantity_Sold"]),
                "unit_price": float(row["Unit_Price"]),
                "revenue": float(row["Revenue"]),
            })

    response = client.post(
        "/api/ml/restock",
        json={
            "dataset_id": 10,
            "products": list(products.values()),
            "sales_records": sales_records,
        },
    )
    assert response.status_code == 200
    body = response.json()
    assert body["product_count"] == 12
    assert body["items_needing_restock"] > 0

    statuses = {r["stock_status"] for r in body["recommendations"]}
    assert "Critical Stock" in statuses
    assert "Healthy Stock" in statuses
    for rec in body["recommendations"]:
        assert rec["recommended_order_qty"] >= 0
        assert rec["reorder_point"] >= rec["expected_lead_time_demand"]
        assert "Reorder Point" in rec["explanation"]


def test_anomaly_detection_on_synthetic_csv():
    csv_path = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "sample-data", "dmart_synthetic_retail_sales.csv"))
    products = {}
    sales_records = []

    with open(csv_path, "r", encoding="utf-8") as f:
        reader = csv.DictReader(f)
        for row in reader:
            code = row["Product_ID"]
            if code not in products:
                products[code] = {
                    "product_code": code,
                    "product_name": row["Product_Name"],
                    "category": row["Category"],
                    "unit_price": float(row["Unit_Price"]),
                    "current_stock": int(row["Current_Stock"]),
                    "supplier_lead_time": int(row["Supplier_Lead_Time"]),
                }
            sales_records.append({
                "product_code": code,
                "sale_date": row["Date"],
                "quantity_sold": int(row["Quantity_Sold"]),
                "unit_price": float(row["Unit_Price"]),
                "revenue": float(row["Revenue"]),
            })

    response = client.post(
        "/api/ml/anomalies",
        json={
            "dataset_id": 10,
            "products": list(products.values()),
            "sales_records": sales_records,
        },
    )
    assert response.status_code == 200
    body = response.json()
    assert body["product_count"] == 12
    assert body["total_anomalies"] >= 4
    assert body["spike_count"] > 0
    assert body["drop_count"] > 0
    # Verify intentional P101 spike (day 25 -> 2026-01-26) was caught
    p101_dates = {a["anomaly_date"] for a in body["anomalies"] if a["product_code"] == "P101"}
    assert "2026-01-26" in p101_dates


