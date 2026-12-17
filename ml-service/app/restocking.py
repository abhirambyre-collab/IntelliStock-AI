import math
from typing import Dict, List, Optional
import numpy as np

from .forecasting import generate_forecasts
from .preprocessing import build_continuous_product_series, prepare_daily_sales_dataframe
from .schemas import (
    ProductForecastOutput,
    ProductInput,
    RestockRecommendationOutput,
    SalesRecordInput,
)

# 95% service level Z-score for safety stock buffer
SERVICE_LEVEL_Z = 1.65
REVIEW_CYCLE_DAYS = 14.0


def calculate_restock_recommendations(
    dataset_id: int,
    sales_records: List[SalesRecordInput],
    products: List[ProductInput],
    forecast_outputs: Optional[List[ProductForecastOutput]] = None,
) -> dict:
    """
    Calculates explainable inventory replenishment metrics (safety stock,
    reorder point, target stock level, non-negative order quantity, and status)
    from predicted demand, demand variability, current stock, and supplier lead time.
    """
    daily_df, product_lookup, _ = prepare_daily_sales_dataframe(sales_records, products)

    if forecast_outputs is None:
        fc_result = generate_forecasts(dataset_id, sales_records, products, [7, 30])
        forecast_outputs = fc_result["forecasts"]

    forecast_by_code = {fc.product_code: fc for fc in forecast_outputs}
    recommendations = []  # type: List[RestockRecommendationOutput]

    for product_code in sorted(product_lookup.keys()):
        prod = product_lookup[product_code]
        continuous = build_continuous_product_series(daily_df, product_code)

        if continuous.empty:
            daily_std = 0.0
            hist_avg = 0.0
        else:
            qty_vals = continuous["quantity_sold"].values.astype(float)
            daily_std = float(np.std(qty_vals, ddof=0)) if len(qty_vals) > 1 else 0.0
            hist_avg = float(np.mean(qty_vals))

        fc = forecast_by_code.get(product_code)
        pred_7d = 0.0
        pred_30d = 0.0
        if fc is not None:
            for h in fc.horizons:
                if h.horizon_days == 7:
                    pred_7d = float(h.predicted_total_demand)
                elif h.horizon_days == 30:
                    pred_30d = float(h.predicted_total_demand)

        if pred_30d > 0:
            avg_daily_demand = round(pred_30d / 30.0, 2)
        elif pred_7d > 0:
            avg_daily_demand = round(pred_7d / 7.0, 2)
        else:
            avg_daily_demand = round(hist_avg, 2)

        lead_time = max(0, int(prod.supplier_lead_time))
        expected_lead_demand = round(avg_daily_demand * lead_time, 2)

        # Safety stock combines demand variability buffer and minimum 25% lead-time buffer
        variability_buffer = SERVICE_LEVEL_Z * daily_std * math.sqrt(max(1, lead_time))
        min_buffer = 0.25 * expected_lead_demand
        safety_stock = round(max(variability_buffer, min_buffer), 2)

        reorder_point = round(expected_lead_demand + safety_stock, 2)
        target_stock_level = round(reorder_point + (REVIEW_CYCLE_DAYS * avg_daily_demand), 2)

        current_stock = max(0, int(prod.current_stock))

        if avg_daily_demand > 0 and current_stock <= expected_lead_demand:
            stock_status = "Critical Stock"
            order_qty = max(1, int(math.ceil(target_stock_level - current_stock)))
            risk_reason = (
                "Current stock ({}) is at or below expected lead-time demand ({}), "
                "creating immediate stockout risk before replenishment arrives."
            ).format(current_stock, expected_lead_demand)
        elif current_stock <= reorder_point and reorder_point > 0:
            stock_status = "Reorder Required"
            order_qty = max(1, int(math.ceil(target_stock_level - current_stock)))
            risk_reason = (
                "Current stock ({}) has dropped to or below the Reorder Point ({}). "
                "Order {} units to reach Target Stock ({})."
            ).format(current_stock, reorder_point, order_qty, target_stock_level)
        elif current_stock <= reorder_point * 1.25 and reorder_point > 0:
            stock_status = "Low Stock"
            order_qty = 0
            risk_reason = (
                "Current stock ({}) is within 25% above Reorder Point ({}). "
                "Monitor closely; no immediate order required yet."
            ).format(current_stock, reorder_point)
        else:
            stock_status = "Healthy Stock"
            order_qty = 0
            risk_reason = (
                "Current stock ({}) comfortably exceeds Reorder Point ({})."
            ).format(current_stock, reorder_point)

        explanation = (
            "Avg daily demand = {} units/day; Lead time = {} day(s) -> Expected lead-time demand = {} units. "
            "Safety stock = {} units (95% service buffer) -> Reorder Point = {} units; "
            "Target stock (14-day cover above ROP) = {} units. {}"
        ).format(
            avg_daily_demand,
            lead_time,
            expected_lead_demand,
            safety_stock,
            reorder_point,
            target_stock_level,
            risk_reason,
        )

        recommendations.append(
            RestockRecommendationOutput(
                product_code=product_code,
                product_name=prod.product_name,
                category=prod.category,
                current_stock=current_stock,
                predicted_demand_7d=round(pred_7d, 2),
                predicted_demand_30d=round(pred_30d, 2),
                avg_daily_demand=avg_daily_demand,
                supplier_lead_time=lead_time,
                expected_lead_time_demand=expected_lead_demand,
                safety_stock=safety_stock,
                reorder_point=reorder_point,
                target_stock_level=target_stock_level,
                recommended_order_qty=max(0, order_qty),
                stock_status=stock_status,
                explanation=explanation,
            )
        )

    recommendations.sort(key=lambda r: r.recommended_order_qty, reverse=True)
    needing_restock = sum(
        1 for r in recommendations if r.recommended_order_qty > 0 or r.stock_status in ("Critical Stock", "Reorder Required")
    )

    return {
        "dataset_id": dataset_id,
        "product_count": len(recommendations),
        "items_needing_restock": needing_restock,
        "recommendations": recommendations,
    }
