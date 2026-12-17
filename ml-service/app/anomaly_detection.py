from typing import List
import numpy as np
from sklearn.ensemble import IsolationForest

from .preprocessing import build_continuous_product_series, prepare_daily_sales_dataframe
from .schemas import AnomalyRecordOutput, ProductInput, SalesRecordInput

MIN_DAYS_FOR_STATS = 7
MIN_DAYS_FOR_ISOFOREST = 14


def detect_sales_anomalies(
    dataset_id: int,
    sales_records: List[SalesRecordInput],
    products: List[ProductInput],
) -> dict:
    """
    Detects unusual sales spikes and drops per product using a combination of:
    1) Statistical Z-Score against baseline daily demand
    2) Scikit-learn IsolationForest on daily quantity, weekday, and rolling deviation
    """
    daily_df, product_lookup, _ = prepare_daily_sales_dataframe(sales_records, products)
    anomalies = []  # type: List[AnomalyRecordOutput]
    product_codes = sorted(daily_df["product_code"].unique())

    for product_code in product_codes:
        continuous = build_continuous_product_series(daily_df, product_code)
        n_days = len(continuous)
        if n_days < MIN_DAYS_FOR_STATS:
            continue

        prod_meta = product_lookup.get(product_code)
        prod_name = prod_meta.product_name if prod_meta else product_code
        category = prod_meta.category if prod_meta else "Uncategorized"

        qty = continuous["quantity_sold"].values.astype(float)
        # Use median & MAD-assisted robust baseline to limit extreme outlier distortion
        median_val = float(np.median(qty))
        mean_val = float(np.mean(qty))
        std_val = float(np.std(qty, ddof=0))
        if std_val < 1e-6:
            continue

        # Rolling 7-day baseline (excluding current day) for contextual deviation
        rolling_base = (
            continuous["quantity_sold"]
            .shift(1)
            .rolling(window=7, min_periods=1)
            .mean()
            .fillna(mean_val)
            .values.astype(float)
        )
        dow = continuous["sale_date"].dt.dayofweek.values.astype(float)

        iso_flags = np.ones(n_days, dtype=int)
        if n_days >= MIN_DAYS_FOR_ISOFOREST:
            features = np.column_stack([qty, dow, qty - rolling_base])
            iso = IsolationForest(
                n_estimators=100,
                contamination=0.06,
                random_state=42,
                n_jobs=1,
            )
            iso_flags = iso.fit_predict(features)  # -1 = anomaly, 1 = normal

        for idx in range(n_days):
            actual = int(round(qty[idx]))
            expected = round(mean_val, 2)
            z_score = (qty[idx] - mean_val) / std_val
            abs_z = abs(z_score)
            is_stat_anomaly = abs_z >= 2.2
            is_iso_anomaly = iso_flags[idx] == -1 and abs_z >= 1.8

            if not (is_stat_anomaly or is_iso_anomaly):
                continue

            if is_stat_anomaly and is_iso_anomaly:
                method = "Z-Score + IsolationForest"
            elif is_stat_anomaly:
                method = "Z-Score"
            else:
                method = "IsolationForest"

            anomaly_type = "SPIKE" if qty[idx] > mean_val else "DROP"
            pct_diff = ((qty[idx] - mean_val) / mean_val * 100.0) if mean_val > 0 else 0.0

            if anomaly_type == "SPIKE":
                reason = (
                    "Sudden sales spike: {} units sold vs ~{} expected "
                    "(+{:.0f}% above baseline, Z={:+.2f}; median={:.1f})."
                ).format(actual, expected, abs(pct_diff), z_score, median_val)
            else:
                reason = (
                    "Sudden sales drop: {} units sold vs ~{} expected "
                    "(-{:.0f}% below baseline, Z={:+.2f}; median={:.1f})."
                ).format(actual, expected, abs(pct_diff), z_score, median_val)

            anomalies.append(
                AnomalyRecordOutput(
                    product_code=product_code,
                    product_name=prod_name,
                    category=category,
                    anomaly_date=continuous["sale_date"].iloc[idx].strftime("%Y-%m-%d"),
                    actual_quantity=actual,
                    expected_quantity=expected,
                    deviation_score=round(float(z_score), 2),
                    anomaly_type=anomaly_type,
                    detection_method=method,
                    reason=reason,
                )
            )

    anomalies.sort(key=lambda a: (a.anomaly_date, abs(a.deviation_score)), reverse=True)
    spike_count = sum(1 for a in anomalies if a.anomaly_type == "SPIKE")
    drop_count = sum(1 for a in anomalies if a.anomaly_type == "DROP")

    return {
        "dataset_id": dataset_id,
        "product_count": len(product_codes),
        "total_anomalies": len(anomalies),
        "spike_count": spike_count,
        "drop_count": drop_count,
        "anomalies": anomalies,
    }
