from typing import Dict, List, Optional
from pydantic import BaseModel, Field, validator


class HealthResponse(BaseModel):
    status: str
    service: str
    python_version: str
    libraries: Dict[str, str]


class ProductInput(BaseModel):
    product_id: Optional[int] = None
    product_code: str = Field(..., min_length=1)
    product_name: str = Field(..., min_length=1)
    category: str = Field(default="Uncategorized")
    unit_price: float = Field(..., gt=0)
    current_stock: int = Field(default=0, ge=0)
    supplier_lead_time: int = Field(default=3, ge=0)


class SalesRecordInput(BaseModel):
    product_code: str = Field(..., min_length=1)
    sale_date: str = Field(..., min_length=8)
    quantity_sold: int = Field(..., ge=0)
    unit_price: float = Field(..., gt=0)
    revenue: Optional[float] = Field(default=None, ge=0)

    @validator("product_code")
    def strip_product_code(cls, value: str) -> str:
        cleaned = value.strip()
        if not cleaned:
            raise ValueError("product_code cannot be blank")
        return cleaned


class PreprocessRequest(BaseModel):
    dataset_id: int = Field(..., gt=0)
    products: List[ProductInput] = Field(default_factory=list)
    sales_records: List[SalesRecordInput] = Field(..., min_items=1)


class ProductSeriesStats(BaseModel):
    product_code: str
    product_name: str
    category: str
    total_days_observed: int
    active_days_sold: int
    total_quantity: int
    avg_daily_quantity: float
    std_daily_quantity: float
    min_date: str
    max_date: str
    ready_for_ml: bool


class PreprocessResponse(BaseModel):
    dataset_id: int
    total_input_records: int
    aggregated_daily_rows: int
    product_count: int
    date_range_start: str
    date_range_end: str
    warnings: List[str]
    product_stats: List[ProductSeriesStats]


class ForecastRequest(BaseModel):
    dataset_id: int = Field(..., gt=0)
    horizons: List[int] = Field(default=[7, 30])
    products: List[ProductInput] = Field(default_factory=list)
    sales_records: List[SalesRecordInput] = Field(..., min_items=1)


class DailyForecastPoint(BaseModel):
    date: str
    predicted_qty: float


class HistoricalPoint(BaseModel):
    date: str
    actual_qty: float


class HorizonForecastOutput(BaseModel):
    horizon_days: int
    predicted_total_demand: float
    predicted_daily_avg: float
    daily_predictions: List[DailyForecastPoint]


class ProductForecastOutput(BaseModel):
    product_code: str
    product_name: str
    category: str
    days_observed: int
    model_used: str
    mae: Optional[float] = None
    rmse: Optional[float] = None
    baseline_mae: Optional[float] = None
    baseline_rmse: Optional[float] = None
    reliability_note: str
    historical_series: List[HistoricalPoint]
    horizons: List[HorizonForecastOutput]


class ForecastResponse(BaseModel):
    dataset_id: int
    product_count: int
    warnings: List[str]
    forecasts: List[ProductForecastOutput]


class RestockRequest(BaseModel):
    dataset_id: int = Field(..., gt=0)
    products: List[ProductInput] = Field(..., min_items=1)
    sales_records: List[SalesRecordInput] = Field(..., min_items=1)
    forecasts: Optional[List[ProductForecastOutput]] = None


class RestockRecommendationOutput(BaseModel):
    product_code: str
    product_name: str
    category: str
    current_stock: int
    predicted_demand_7d: float
    predicted_demand_30d: float
    avg_daily_demand: float
    supplier_lead_time: int
    expected_lead_time_demand: float
    safety_stock: float
    reorder_point: float
    target_stock_level: float
    recommended_order_qty: int
    stock_status: str
    explanation: str


class RestockResponse(BaseModel):
    dataset_id: int
    product_count: int
    items_needing_restock: int
    recommendations: List[RestockRecommendationOutput]


class AnomalyRequest(BaseModel):
    dataset_id: int = Field(..., gt=0)
    products: List[ProductInput] = Field(default_factory=list)
    sales_records: List[SalesRecordInput] = Field(..., min_items=1)


class AnomalyRecordOutput(BaseModel):
    product_code: str
    product_name: str
    category: str
    anomaly_date: str
    actual_quantity: int
    expected_quantity: float
    deviation_score: float
    anomaly_type: str
    detection_method: str
    reason: str


class AnomalyResponse(BaseModel):
    dataset_id: int
    product_count: int
    total_anomalies: int
    spike_count: int
    drop_count: int
    anomalies: List[AnomalyRecordOutput]
