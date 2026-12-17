from datetime import timedelta
import math
from typing import Dict, List, Optional, Tuple
import numpy as np
import pandas as pd
from sklearn.ensemble import RandomForestRegressor
from sklearn.metrics import mean_absolute_error, mean_squared_error

from .preprocessing import (
    MIN_DAYS_FOR_ML,
    add_time_features,
    build_continuous_product_series,
    prepare_daily_sales_dataframe,
)
from .schemas import (
    DailyForecastPoint,
    HistoricalPoint,
    HorizonForecastOutput,
    ProductForecastOutput,
    ProductInput,
    SalesRecordInput,
)

FEATURE_COLUMNS = [
    "day_index",
    "day_of_week",
    "is_weekend",
    "day_of_month",
    "month",
    "lag_1",
    "lag_7",
    "rolling_mean_7",
    "rolling_mean_14",
]


def _moving_average_forecast(history_values: List[float], horizon_days: int, window: int = 7) -> List[float]:
    """
    Baseline recursive 7-day moving average forecast.
    Each predicted day is appended so multi-day horizons stay smooth and non-negative.
    """
    buffer = list(history_values)
    preds = []  # type: List[float]
    for _ in range(horizon_days):
        tail = buffer[-window:] if len(buffer) >= window else buffer
        next_val = max(0.0, float(np.mean(tail))) if tail else 0.0
        preds.append(round(next_val, 2))
        buffer.append(next_val)
    return preds


def _evaluate_moving_average_on_split(train_qty: List[float], test_qty: List[float], window: int = 7) -> Tuple[float, float]:
    """Evaluates rolling 1-step moving average over the chronological test split."""
    buffer = list(train_qty)
    preds = []
    for actual in test_qty:
        tail = buffer[-window:] if len(buffer) >= window else buffer
        pred = max(0.0, float(np.mean(tail))) if tail else 0.0
        preds.append(pred)
        buffer.append(float(actual))

    mae = float(mean_absolute_error(test_qty, preds))
    rmse = float(math.sqrt(mean_squared_error(test_qty, preds)))
    return round(mae, 3), round(rmse, 3)


def _train_and_predict_random_forest(
    featured_df: pd.DataFrame,
    horizon_days: int,
) -> List[DailyForecastPoint]:
    """
    Trains RandomForestRegressor on all observed rows and recursively forecasts
    horizon_days future calendar dates without data leakage.
    """
    X_all = featured_df[FEATURE_COLUMNS].values
    y_all = featured_df["quantity_sold"].values.astype(float)

    model = RandomForestRegressor(
        n_estimators=60,
        max_depth=8,
        min_samples_leaf=2,
        random_state=42,
        n_jobs=1,
    )
    model.fit(X_all, y_all)

    history_qty = list(y_all)
    last_date = featured_df["sale_date"].max()
    last_day_idx = float(featured_df["day_index"].max())

    predictions = []  # type: List[DailyForecastPoint]
    for step in range(1, horizon_days + 1):
        future_date = last_date + timedelta(days=step)
        dow = future_date.weekday()
        lag_1 = history_qty[-1] if history_qty else 0.0
        lag_7 = history_qty[-7] if len(history_qty) >= 7 else lag_1
        rolling_7 = float(np.mean(history_qty[-7:])) if history_qty else 0.0
        rolling_14 = float(np.mean(history_qty[-14:])) if history_qty else 0.0

        row_features = np.array([[
            last_day_idx + step,
            dow,
            1 if dow >= 5 else 0,
            future_date.day,
            future_date.month,
            lag_1,
            lag_7,
            rolling_7,
            rolling_14,
        ]])

        pred_val = max(0.0, float(model.predict(row_features)[0]))
        pred_val = round(pred_val, 2)
        history_qty.append(pred_val)
        predictions.append(
            DailyForecastPoint(
                date=future_date.strftime("%Y-%m-%d"),
                predicted_qty=pred_val,
            )
        )

    return predictions


def _forecast_single_product(
    continuous_df: pd.DataFrame,
    product_meta: Optional[ProductInput],
    product_code: str,
    horizons: List[int],
) -> ProductForecastOutput:
    """
    Forecasts demand for a single product using a chronological train/test split:
    - < 3 days: InsufficientDataBaseline with explicit reliability warning
    - 3..13 days: MovingAverageBaseline (7-day window)
    - >= 14 days: Evaluates RandomForestRegressor vs MovingAverageBaseline chronologically
    """
    prod_name = product_meta.product_name if product_meta else product_code
    category = product_meta.category if product_meta else "Uncategorized"

    featured_df = add_time_features(continuous_df)
    n_days = len(featured_df)
    last_date = featured_df["sale_date"].max()
    qty_list = [float(x) for x in featured_df["quantity_sold"].tolist()]

    historical_series = [
        HistoricalPoint(date=row["sale_date"].strftime("%Y-%m-%d"), actual_qty=round(float(row["quantity_sold"]), 2))
        for _, row in featured_df.iterrows()
    ]

    max_horizon = max(horizons) if horizons else 30

    if n_days < 3:
        avg_qty = max(0.0, round(float(np.mean(qty_list)) if qty_list else 0.0, 2))
        future_points = [
            DailyForecastPoint(
                date=(last_date + timedelta(days=step)).strftime("%Y-%m-%d"),
                predicted_qty=avg_qty,
            )
            for step in range(1, max_horizon + 1)
        ]
        model_used = "InsufficientDataBaseline"
        mae = None
        rmse = None
        baseline_mae = None
        baseline_rmse = None
        note = (
            "Insufficient historical data ({} day(s) observed; minimum 14 days recommended for ML). "
            "Returned simple historical mean as an approximate baseline."
        ).format(n_days)
    elif n_days < MIN_DAYS_FOR_ML:
        split_idx = max(2, int(n_days * 0.8))
        if split_idx >= n_days:
            split_idx = n_days - 1
        train_q = qty_list[:split_idx]
        test_q = qty_list[split_idx:]
        baseline_mae, baseline_rmse = _evaluate_moving_average_on_split(train_q, test_q, window=7)
        preds = _moving_average_forecast(qty_list, max_horizon, window=7)
        future_points = [
            DailyForecastPoint(
                date=(last_date + timedelta(days=i + 1)).strftime("%Y-%m-%d"),
                predicted_qty=preds[i],
            )
            for i in range(max_horizon)
        ]
        model_used = "MovingAverageBaseline"
        mae = baseline_mae
        rmse = baseline_rmse
        note = (
            "Limited history ({} days observed; < 14 days needed for Random Forest). "
            "Used 7-day Moving Average baseline evaluated chronologically on the last {} day(s)."
        ).format(n_days, len(test_q))
    else:
        # Strict chronological train/test split (first 80% train, last 20% test; never shuffled)
        split_idx = max(10, int(n_days * 0.8))
        if n_days - split_idx < 3:
            split_idx = n_days - 3

        train_df = featured_df.iloc[:split_idx]
        test_df = featured_df.iloc[split_idx:]

        X_train = train_df[FEATURE_COLUMNS].values
        y_train = train_df["quantity_sold"].values.astype(float)
        X_test = test_df[FEATURE_COLUMNS].values
        y_test = test_df["quantity_sold"].values.astype(float)

        rf_eval = RandomForestRegressor(
            n_estimators=60,
            max_depth=8,
            min_samples_leaf=2,
            random_state=42,
            n_jobs=1,
        )
        rf_eval.fit(X_train, y_train)
        rf_preds = np.clip(rf_eval.predict(X_test), 0.0, None)

        rf_mae = round(float(mean_absolute_error(y_test, rf_preds)), 3)
        rf_rmse = round(float(math.sqrt(mean_squared_error(y_test, rf_preds))), 3)

        baseline_mae, baseline_rmse = _evaluate_moving_average_on_split(
            y_train.tolist(), y_test.tolist(), window=7
        )

        # Select Random Forest when competitive with or better than Moving Average baseline
        if rf_rmse <= baseline_rmse * 1.15 or baseline_rmse == 0.0:
            model_used = "RandomForestRegressor"
            mae = rf_mae
            rmse = rf_rmse
            future_points = _train_and_predict_random_forest(featured_df, max_horizon)
            note = (
                "Chronological 80/20 split ({} train days, {} test days). "
                "RandomForestRegressor MAE={}, RMSE={} vs MovingAverage MAE={}, RMSE={}."
            ).format(len(train_df), len(test_df), rf_mae, rf_rmse, baseline_mae, baseline_rmse)
        else:
            model_used = "MovingAverageBaseline"
            mae = baseline_mae
            rmse = baseline_rmse
            preds = _moving_average_forecast(qty_list, max_horizon, window=7)
            future_points = [
                DailyForecastPoint(
                    date=(last_date + timedelta(days=i + 1)).strftime("%Y-%m-%d"),
                    predicted_qty=preds[i],
                )
                for i in range(max_horizon)
            ]
            note = (
                "Chronological 80/20 split ({} train days, {} test days). "
                "Selected MovingAverageBaseline (RMSE={}) because it outperformed RandomForest (RMSE={}) on recent holdout days."
            ).format(len(train_df), len(test_df), baseline_rmse, rf_rmse)

    horizon_outputs = []  # type: List[HorizonForecastOutput]
    for h in sorted(set(horizons)):
        if h <= 0:
            continue
        slice_points = future_points[:h]
        total_demand = round(sum(p.predicted_qty for p in slice_points), 2)
        daily_avg = round(total_demand / len(slice_points), 2) if slice_points else 0.0
        horizon_outputs.append(
            HorizonForecastOutput(
                horizon_days=h,
                predicted_total_demand=total_demand,
                predicted_daily_avg=daily_avg,
                daily_predictions=slice_points,
            )
        )

    return ProductForecastOutput(
        product_code=product_code,
        product_name=prod_name,
        category=category,
        days_observed=n_days,
        model_used=model_used,
        mae=mae,
        rmse=rmse,
        baseline_mae=baseline_mae,
        baseline_rmse=baseline_rmse,
        reliability_note=note,
        historical_series=historical_series,
        horizons=horizon_outputs,
    )


def generate_forecasts(
    dataset_id: int,
    sales_records: List[SalesRecordInput],
    products: List[ProductInput],
    horizons: List[int],
) -> dict:
    """
    Aggregates historical sales by product & date and generates 7-day / 30-day
    demand forecasts for every product in the dataset.
    """
    daily_df, product_lookup, warnings = prepare_daily_sales_dataframe(sales_records, products)
    target_horizons = horizons if horizons else [7, 30]

    forecasts = []  # type: List[ProductForecastOutput]
    for product_code in sorted(daily_df["product_code"].unique()):
        continuous = build_continuous_product_series(daily_df, product_code)
        product_meta = product_lookup.get(product_code)
        forecasts.append(_forecast_single_product(continuous, product_meta, product_code, target_horizons))

    return {
        "dataset_id": dataset_id,
        "product_count": len(forecasts),
        "warnings": warnings,
        "forecasts": forecasts,
    }
