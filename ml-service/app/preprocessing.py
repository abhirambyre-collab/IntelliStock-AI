from typing import Dict, List, Tuple
import numpy as np
import pandas as pd

from .schemas import ProductInput, ProductSeriesStats, SalesRecordInput

MIN_DAYS_FOR_ML = 14


def prepare_daily_sales_dataframe(
    sales_records: List[SalesRecordInput],
    products: List[ProductInput],
) -> Tuple[pd.DataFrame, Dict[str, ProductInput], List[str]]:
    """
    Converts raw sales records into a clean, date-sorted DataFrame aggregated
    by (product_code, sale_date). Returns (daily_df, product_lookup, warnings).
    """
    warnings = []  # type: List[str]
    product_lookup = {p.product_code.strip(): p for p in products}

    if not sales_records:
        raise ValueError("No sales records provided for preprocessing.")

    raw_rows = []
    for rec in sales_records:
        revenue = rec.revenue if rec.revenue is not None else round(rec.quantity_sold * rec.unit_price, 2)
        raw_rows.append({
            "product_code": rec.product_code.strip(),
            "sale_date": rec.sale_date.strip(),
            "quantity_sold": int(rec.quantity_sold),
            "unit_price": float(rec.unit_price),
            "revenue": float(revenue),
        })

    df = pd.DataFrame(raw_rows)
    df["sale_date"] = pd.to_datetime(df["sale_date"], errors="coerce")

    invalid_dates = int(df["sale_date"].isna().sum())
    if invalid_dates > 0:
        warnings.append("Dropped {} record(s) with unparseable sale_date.".format(invalid_dates))
        df = df.dropna(subset=["sale_date"])

    if df.empty:
        raise ValueError("All sales records had invalid dates after preprocessing.")

    df["quantity_sold"] = pd.to_numeric(df["quantity_sold"], errors="coerce").fillna(0).clip(lower=0)
    df["revenue"] = pd.to_numeric(df["revenue"], errors="coerce").fillna(0.0).clip(lower=0.0)

    # Aggregate multiple transactions on the same (product_code, sale_date)
    daily_df = (
        df.groupby(["product_code", "sale_date"], as_index=False)
        .agg({"quantity_sold": "sum", "revenue": "sum", "unit_price": "mean"})
        .sort_values(["product_code", "sale_date"])
        .reset_index(drop=True)
    )

    return daily_df, product_lookup, warnings


def build_continuous_product_series(daily_df: pd.DataFrame, product_code: str) -> pd.DataFrame:
    """
    Reindexes a single product's daily sales onto a continuous daily calendar from
    its first observed sale date to its last observed sale date, filling missing days with 0.
    """
    prod_df = daily_df[daily_df["product_code"] == product_code].copy()
    if prod_df.empty:
        return prod_df

    prod_df = prod_df.sort_values("sale_date").set_index("sale_date")
    full_range = pd.date_range(start=prod_df.index.min(), end=prod_df.index.max(), freq="D")

    reindexed = prod_df.reindex(full_range)
    reindexed.index.name = "sale_date"
    reindexed["product_code"] = product_code
    reindexed["quantity_sold"] = reindexed["quantity_sold"].fillna(0).astype(float)
    reindexed["revenue"] = reindexed["revenue"].fillna(0.0).astype(float)
    reindexed["unit_price"] = reindexed["unit_price"].ffill().bfill().fillna(0.0).astype(float)

    return reindexed.reset_index()


def add_time_features(series_df: pd.DataFrame) -> pd.DataFrame:
    """
    Adds calendar and lag/rolling features required by demand forecasting models
    using strictly past observations (shifted lags) to avoid future-data leakage.
    """
    df = series_df.sort_values("sale_date").reset_index(drop=True).copy()
    dates = df["sale_date"]

    df["day_index"] = np.arange(len(df), dtype=float)
    df["day_of_week"] = dates.dt.dayofweek.astype(int)
    df["is_weekend"] = (df["day_of_week"] >= 5).astype(int)
    df["day_of_month"] = dates.dt.day.astype(int)
    df["month"] = dates.dt.month.astype(int)

    # Shifted lag & rolling features (computed from past days only)
    qty = df["quantity_sold"].astype(float)
    df["lag_1"] = qty.shift(1).bfill()
    df["lag_7"] = qty.shift(7).fillna(df["lag_1"])
    df["rolling_mean_7"] = qty.shift(1).rolling(window=7, min_periods=1).mean().fillna(qty.iloc[0])
    df["rolling_mean_14"] = qty.shift(1).rolling(window=14, min_periods=1).mean().fillna(df["rolling_mean_7"])

    return df


def summarize_preprocessed_dataset(
    dataset_id: int,
    sales_records: List[SalesRecordInput],
    products: List[ProductInput],
) -> dict:
    """
    Runs full preprocessing and returns summary statistics per product.
    """
    daily_df, product_lookup, warnings = prepare_daily_sales_dataframe(sales_records, products)
    product_stats = []  # type: List[ProductSeriesStats]

    for product_code in sorted(daily_df["product_code"].unique()):
        continuous = build_continuous_product_series(daily_df, product_code)
        prod_meta = product_lookup.get(product_code)
        prod_name = prod_meta.product_name if prod_meta else product_code
        category = prod_meta.category if prod_meta else "Uncategorized"

        qty_series = continuous["quantity_sold"]
        active_days = int((daily_df[daily_df["product_code"] == product_code]["quantity_sold"] > 0).sum())
        total_days = int(len(continuous))
        std_val = float(qty_series.std(ddof=0)) if total_days > 1 else 0.0

        product_stats.append(
            ProductSeriesStats(
                product_code=product_code,
                product_name=prod_name,
                category=category,
                total_days_observed=total_days,
                active_days_sold=active_days,
                total_quantity=int(qty_series.sum()),
                avg_daily_quantity=round(float(qty_series.mean()), 2),
                std_daily_quantity=round(std_val, 2),
                min_date=continuous["sale_date"].min().strftime("%Y-%m-%d"),
                max_date=continuous["sale_date"].max().strftime("%Y-%m-%d"),
                ready_for_ml=total_days >= MIN_DAYS_FOR_ML,
            )
        )

    return {
        "dataset_id": dataset_id,
        "total_input_records": len(sales_records),
        "aggregated_daily_rows": int(len(daily_df)),
        "product_count": len(product_stats),
        "date_range_start": daily_df["sale_date"].min().strftime("%Y-%m-%d"),
        "date_range_end": daily_df["sale_date"].max().strftime("%Y-%m-%d"),
        "warnings": warnings,
        "product_stats": product_stats,
    }
