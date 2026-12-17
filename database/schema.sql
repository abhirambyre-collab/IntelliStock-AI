-- ============================================================================
-- IntelliStock AI - MySQL Database Schema
-- ============================================================================
-- Note: Synthetic DMart-style retail schema for educational and analytics use.
-- Spring Boot JPA/Hibernate maps directly to these 6 core tables.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS intellistock_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE intellistock_db;

-- 1. datasets: Stores metadata about each uploaded CSV or Excel file
CREATE TABLE IF NOT EXISTS datasets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dataset_name VARCHAR(255) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    stored_filename VARCHAR(255) NULL,
    file_type VARCHAR(20) NOT NULL,          -- CSV or XLSX/XLS
    total_rows INT NOT NULL DEFAULT 0,
    valid_rows INT NOT NULL DEFAULT 0,
    duplicate_rows_skipped INT NOT NULL DEFAULT 0,
    invalid_rows_skipped INT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'UPLOADED', -- UPLOADED, PROCESSING, PROCESSED, ANALYZED, FAILED
    error_message TEXT NULL,
    uploaded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at DATETIME NULL,
    analyzed_at DATETIME NULL
) ENGINE=InnoDB;

-- 2. categories: Stores normalized product categories per dataset
CREATE TABLE IF NOT EXISTS categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dataset_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_categories_dataset
        FOREIGN KEY (dataset_id) REFERENCES datasets(id) ON DELETE CASCADE,
    CONSTRAINT uq_dataset_category_name UNIQUE (dataset_id, name)
) ENGINE=InnoDB;

-- 3. products: Stores distinct products discovered in an uploaded dataset
CREATE TABLE IF NOT EXISTS products (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dataset_id BIGINT NOT NULL,
    category_id BIGINT NULL,
    product_code VARCHAR(100) NOT NULL,      -- Maps to Product_ID from uploaded file
    product_name VARCHAR(255) NOT NULL,
    category VARCHAR(100) NOT NULL,
    unit_price DECIMAL(12, 2) NOT NULL,
    current_stock INT NOT NULL,
    supplier_lead_time INT NOT NULL,         -- Lead time in days
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_products_dataset
        FOREIGN KEY (dataset_id) REFERENCES datasets(id) ON DELETE CASCADE,
    CONSTRAINT fk_products_category
        FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE SET NULL,
    CONSTRAINT uq_dataset_product_code UNIQUE (dataset_id, product_code)
) ENGINE=InnoDB;

-- 3. sales_records: Stores cleaned daily/transactional sales rows per product
CREATE TABLE IF NOT EXISTS sales_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dataset_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    sale_date DATE NOT NULL,
    quantity_sold INT NOT NULL,
    unit_price DECIMAL(12, 2) NOT NULL,
    revenue DECIMAL(14, 2) NOT NULL,
    stock_snapshot INT NULL,                 -- Current_Stock reported on that row
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sales_dataset
        FOREIGN KEY (dataset_id) REFERENCES datasets(id) ON DELETE CASCADE,
    CONSTRAINT fk_sales_product
        FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
    INDEX idx_sales_dataset_date (dataset_id, sale_date),
    INDEX idx_sales_product_date (product_id, sale_date)
) ENGINE=InnoDB;

-- 4. forecast_results: Stores ML demand forecasts (7-day & 30-day) and evaluation metrics
CREATE TABLE IF NOT EXISTS forecast_results (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dataset_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    horizon_days INT NOT NULL,               -- 7 or 30
    predicted_total_demand DOUBLE NOT NULL,
    predicted_daily_avg DOUBLE NOT NULL,
    model_used VARCHAR(100) NOT NULL,        -- e.g. RandomForestRegressor or MovingAverageBaseline
    mae DOUBLE NULL,
    rmse DOUBLE NULL,
    daily_predictions_json LONGTEXT NULL,    -- JSON array of {date, predicted_qty}
    reliability_note VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_forecast_dataset
        FOREIGN KEY (dataset_id) REFERENCES datasets(id) ON DELETE CASCADE,
    CONSTRAINT fk_forecast_product
        FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
    INDEX idx_forecast_dataset (dataset_id)
) ENGINE=InnoDB;

-- 5. restock_recommendations: Stores explainable inventory replenishment recommendations
CREATE TABLE IF NOT EXISTS restock_recommendations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dataset_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    current_stock INT NOT NULL,
    predicted_demand_7d DOUBLE NOT NULL,
    predicted_demand_30d DOUBLE NOT NULL,
    avg_daily_demand DOUBLE NOT NULL,
    supplier_lead_time INT NOT NULL,
    expected_lead_time_demand DOUBLE NOT NULL,
    safety_stock DOUBLE NOT NULL,
    reorder_point DOUBLE NOT NULL,
    target_stock_level DOUBLE NOT NULL,
    recommended_order_qty INT NOT NULL,
    stock_status VARCHAR(40) NOT NULL,       -- Healthy Stock, Low Stock, Critical Stock, Reorder Required
    explanation TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_restock_dataset
        FOREIGN KEY (dataset_id) REFERENCES datasets(id) ON DELETE CASCADE,
    CONSTRAINT fk_restock_product
        FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
    INDEX idx_restock_dataset (dataset_id)
) ENGINE=InnoDB;

-- 6. anomaly_records: Stores unusual sales spikes or drops detected by ML/statistics
CREATE TABLE IF NOT EXISTS anomaly_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dataset_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    anomaly_date DATE NOT NULL,
    actual_quantity INT NOT NULL,
    expected_quantity DOUBLE NOT NULL,
    deviation_score DOUBLE NOT NULL,         -- Z-score or Isolation Forest score
    anomaly_type VARCHAR(40) NOT NULL,       -- SPIKE or DROP
    detection_method VARCHAR(60) NOT NULL,   -- Z-Score / IsolationForest
    reason VARCHAR(500) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_anomaly_dataset
        FOREIGN KEY (dataset_id) REFERENCES datasets(id) ON DELETE CASCADE,
    CONSTRAINT fk_anomaly_product
        FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
    INDEX idx_anomaly_dataset (dataset_id)
) ENGINE=InnoDB;

-- 7. dataset_processing_history: Audit trail of processing runs and cleaning counts
CREATE TABLE IF NOT EXISTS dataset_processing_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dataset_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,             -- STARTED, COMPLETED, FAILED
    total_records_processed INT NOT NULL DEFAULT 0,
    stored_records_count INT NOT NULL DEFAULT 0,
    products_stored_count INT NOT NULL DEFAULT 0,
    categories_stored_count INT NOT NULL DEFAULT 0,
    rejected_records_count INT NOT NULL DEFAULT 0,
    duplicate_records_count INT NOT NULL DEFAULT 0,
    skipped_records_count INT NOT NULL DEFAULT 0,
    message TEXT NULL,
    started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at DATETIME NULL,
    CONSTRAINT fk_processing_history_dataset
        FOREIGN KEY (dataset_id) REFERENCES datasets(id) ON DELETE CASCADE,
    INDEX idx_processing_history_dataset (dataset_id, started_at)
) ENGINE=InnoDB;
