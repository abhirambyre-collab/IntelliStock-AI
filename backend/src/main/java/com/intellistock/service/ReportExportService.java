package com.intellistock.service;

import com.intellistock.dto.*;
import com.intellistock.entity.Dataset;
import com.intellistock.exception.BadRequestException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Generates live dataset analysis summaries and downloadable CSV / Excel (.xlsx) reports
 * covering sales analytics, ML demand forecasts, restocking plans, and detected anomalies.
 */
@Service
public class ReportExportService {

    public static final MediaType MEDIA_TYPE_CSV = MediaType.parseMediaType("text/csv; charset=UTF-8");
    public static final MediaType MEDIA_TYPE_XLSX =
        MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final DatasetService datasetService;
    private final AnalyticsService analyticsService;
    private final ForecastService forecastService;
    private final RestockService restockService;
    private final AnomalyService anomalyService;

    public ReportExportService(
        DatasetService datasetService,
        AnalyticsService analyticsService,
        ForecastService forecastService,
        RestockService restockService,
        AnomalyService anomalyService
    ) {
        this.datasetService = datasetService;
        this.analyticsService = analyticsService;
        this.forecastService = forecastService;
        this.restockService = restockService;
        this.anomalyService = anomalyService;
    }

    /**
     * Aggregates dataset metadata and persisted results across all IntelliStock AI modules.
     */
    @Transactional(readOnly = true)
    public ReportSummaryResponse getReportSummary(Long datasetId) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);
        SalesAnalyticsResponse analytics = analyticsService.getSalesAnalytics(datasetId);
        DatasetForecastResponse forecastData = forecastService.getDatasetForecasts(datasetId, null);
        DatasetRestockResponse restockData = restockService.getRestockRecommendations(datasetId, null);
        DatasetAnomaliesResponse anomalyData = anomalyService.getAnomalies(datasetId, null);

        return assembleSummary(dataset, analytics, forecastData, restockData, anomalyData);
    }

    /**
     * Generates a downloadable CSV or Excel (.xlsx) report for the requested module type.
     *
     * @param datasetId Target dataset ID
     * @param rawType   One of: summary, forecast, restock, anomalies, full
     * @param rawFormat One of: csv, xlsx (or excel)
     * @return ExportedReport containing file bytes, sanitized filename, and HTTP content type
     */
    @Transactional(readOnly = true)
    public ExportedReport exportReport(Long datasetId, String rawType, String rawFormat) {
        String type = normalizeType(rawType);
        String format = normalizeFormat(rawFormat);

        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);
        SalesAnalyticsResponse analytics = analyticsService.getSalesAnalytics(datasetId);
        DatasetForecastResponse forecastData = forecastService.getDatasetForecasts(datasetId, null);
        DatasetRestockResponse restockData = restockService.getRestockRecommendations(datasetId, null);
        DatasetAnomaliesResponse anomalyData = anomalyService.getAnomalies(datasetId, null);

        validateAvailability(datasetId, type, analytics, forecastData, restockData, anomalyData);

        ReportSummaryResponse summary = assembleSummary(dataset, analytics, forecastData, restockData, anomalyData);
        String filename = buildFilename(dataset, type, format);

        try {
            byte[] content = "csv".equals(format)
                ? buildCsvReport(type, summary, analytics, forecastData, restockData, anomalyData)
                : buildExcelReport(type, summary, analytics, forecastData, restockData, anomalyData);

            MediaType mediaType = "csv".equals(format) ? MEDIA_TYPE_CSV : MEDIA_TYPE_XLSX;
            return new ExportedReport(content, filename, mediaType);
        } catch (IOException ex) {
            throw new BadRequestException("Failed to generate " + format.toUpperCase(Locale.ROOT) + " report: " + ex.getMessage());
        }
    }

    private ReportSummaryResponse assembleSummary(
        Dataset dataset,
        SalesAnalyticsResponse analytics,
        DatasetForecastResponse forecastData,
        DatasetRestockResponse restockData,
        DatasetAnomaliesResponse anomalyData
    ) {
        ReportSummaryResponse summary = new ReportSummaryResponse();
        summary.setDatasetId(dataset.getId());
        summary.setDatasetName(dataset.getDatasetName());
        summary.setOriginalFilename(dataset.getOriginalFilename());
        summary.setDatasetStatus(dataset.getStatus());
        summary.setUploadedAt(dataset.getUploadedAt());
        summary.setProcessedAt(dataset.getProcessedAt());
        summary.setAnalyzedAt(dataset.getAnalyzedAt());
        summary.setTotalRows(dataset.getTotalRows());
        summary.setValidRows(dataset.getValidRows());
        summary.setDuplicateRowsSkipped(dataset.getDuplicateRowsSkipped());
        summary.setInvalidRowsSkipped(dataset.getInvalidRowsSkipped());

        AnalyticsSummaryResponse salesSummary = analytics.getSummary();
        boolean analyticsAvailable = analytics.isProcessed() && salesSummary != null;
        summary.setAnalyticsAvailable(analyticsAvailable);
        if (salesSummary != null) {
            summary.setTotalRevenue(salesSummary.getTotalRevenue());
            summary.setTotalQuantitySold(salesSummary.getTotalQuantitySold());
            summary.setTotalProducts(salesSummary.getTotalProducts());
            summary.setActiveDays(salesSummary.getActiveDays());
            summary.setAvgDailyRevenue(salesSummary.getAvgDailyRevenue());
            summary.setAvgDailyQuantity(salesSummary.getAvgDailyQuantity());
            summary.setStartDate(salesSummary.getStartDate());
            summary.setEndDate(salesSummary.getEndDate());
        }
        summary.setCategoryBreakdown(safeList(analytics.getCategoryBreakdown()));
        summary.setBestSellingProducts(safeList(analytics.getBestSellingProducts()));
        summary.setLowestSellingProducts(safeList(analytics.getLowestSellingProducts()));

        boolean forecastAvailable = forecastData.isAnalyzed() && forecastData.getForecasts() != null && !forecastData.getForecasts().isEmpty();
        summary.setForecastAvailable(forecastAvailable);
        summary.setForecastProductCount(forecastData.getProductCount());
        populateForecastAggregates(summary, forecastData.getForecasts());

        boolean restockAvailable = restockData.isAvailable() && restockData.getRecommendations() != null && !restockData.getRecommendations().isEmpty();
        summary.setRestockAvailable(restockAvailable);
        summary.setCriticalCount(restockData.getCriticalCount());
        summary.setReorderRequiredCount(restockData.getReorderRequiredCount());
        summary.setLowStockCount(restockData.getLowStockCount());
        summary.setHealthyStockCount(restockData.getHealthyStockCount());
        summary.setTotalUnitsToOrder(restockData.getTotalUnitsToOrder());

        boolean anomaliesAvailable = anomalyData.isScanned();
        summary.setAnomaliesAvailable(anomaliesAvailable);
        summary.setTotalAnomalies(anomalyData.getTotalAnomalies());
        summary.setSpikeCount(anomalyData.getSpikeCount());
        summary.setDropCount(anomalyData.getDropCount());
        int otherCount = Math.max(0, anomalyData.getTotalAnomalies() - anomalyData.getSpikeCount() - anomalyData.getDropCount());
        summary.setOtherAnomalyCount(otherCount);

        return summary;
    }

    private void populateForecastAggregates(ReportSummaryResponse summary, List<ForecastViewDto> forecasts) {
        if (forecasts == null || forecasts.isEmpty()) {
            return;
        }
        Set<String> rfProducts = new HashSet<>();
        Set<String> maProducts = new HashSet<>();
        double total7d = 0;
        double total30d = 0;
        double maeSum = 0;
        int maeCount = 0;
        double rmseSum = 0;
        int rmseCount = 0;

        for (ForecastViewDto f : forecasts) {
            if (f.getHorizonDays() == 7) {
                total7d += f.getPredictedTotalDemand();
            } else if (f.getHorizonDays() == 30) {
                total30d += f.getPredictedTotalDemand();
            }

            String model = f.getModelUsed() == null ? "" : f.getModelUsed().toLowerCase(Locale.ROOT);
            if (model.contains("random forest")) {
                rfProducts.add(f.getProductCode());
            } else {
                maProducts.add(f.getProductCode());
            }

            // Use 7-day rows (or first occurrence per product) so metrics aren't double-counted across 7d & 30d
            if (f.getHorizonDays() == 7) {
                if (f.getMae() != null) {
                    maeSum += f.getMae();
                    maeCount++;
                }
                if (f.getRmse() != null) {
                    rmseSum += f.getRmse();
                    rmseCount++;
                }
            }
        }

        summary.setRandomForestCount(rfProducts.size());
        summary.setMovingAverageCount(maProducts.size());
        summary.setTotalPredictedDemand7d(roundTwo(total7d));
        summary.setTotalPredictedDemand30d(roundTwo(total30d));
        summary.setAvgMae(maeCount > 0 ? roundTwo(maeSum / maeCount) : null);
        summary.setAvgRmse(rmseCount > 0 ? roundTwo(rmseSum / rmseCount) : null);
    }

    private void validateAvailability(
        Long datasetId,
        String type,
        SalesAnalyticsResponse analytics,
        DatasetForecastResponse forecastData,
        DatasetRestockResponse restockData,
        DatasetAnomaliesResponse anomalyData
    ) {
        if (!analytics.isProcessed()) {
            throw new BadRequestException(
                "Dataset #" + datasetId + " has not been processed yet. Process or analyze the dataset before exporting reports."
            );
        }
        if ("forecast".equals(type) && (!forecastData.isAnalyzed() || safeList(forecastData.getForecasts()).isEmpty())) {
            throw new BadRequestException(
                "No ML forecast results found for Dataset #" + datasetId + ". Run Demand Forecasting first."
            );
        }
        if ("restock".equals(type) && (!restockData.isAvailable() || safeList(restockData.getRecommendations()).isEmpty())) {
            throw new BadRequestException(
                "No restocking recommendations found for Dataset #" + datasetId + ". Generate Restock Plan first."
            );
        }
        if ("anomalies".equals(type) && !anomalyData.isScanned()) {
            throw new BadRequestException(
                "Anomaly detection has not been run for Dataset #" + datasetId + ". Run Anomaly Detection first."
            );
        }
    }

    // -------------------------------------------------------------------------
    // CSV Generation
    // -------------------------------------------------------------------------

    private byte[] buildCsvReport(
        String type,
        ReportSummaryResponse summary,
        SalesAnalyticsResponse analytics,
        DatasetForecastResponse forecastData,
        DatasetRestockResponse restockData,
        DatasetAnomaliesResponse anomalyData
    ) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        // Write UTF-8 BOM so Microsoft Excel renders characters and symbols cleanly
        out.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        try (
            OutputStreamWriter writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
            CSVPrinter csv = new CSVPrinter(writer, CSVFormat.DEFAULT)
        ) {
            switch (type) {
                case "summary":
                    writeSummaryCsvSection(csv, summary, analytics);
                    break;
                case "forecast":
                    writeForecastCsvTable(csv, safeList(forecastData.getForecasts()));
                    break;
                case "restock":
                    writeRestockCsvTable(csv, safeList(restockData.getRecommendations()));
                    break;
                case "anomalies":
                    writeAnomaliesCsvTable(csv, safeList(anomalyData.getAnomalies()));
                    break;
                case "full":
                    csv.printRecord("SECTION", "EXECUTIVE ANALYSIS SUMMARY");
                    writeSummaryCsvSection(csv, summary, analytics);
                    csv.println();
                    csv.printRecord("SECTION", "DEMAND FORECASTS (7D & 30D)");
                    writeForecastCsvTable(csv, safeList(forecastData.getForecasts()));
                    csv.println();
                    csv.printRecord("SECTION", "SMART RESTOCKING RECOMMENDATIONS");
                    writeRestockCsvTable(csv, safeList(restockData.getRecommendations()));
                    csv.println();
                    csv.printRecord("SECTION", "DETECTED SALES ANOMALIES");
                    writeAnomaliesCsvTable(csv, safeList(anomalyData.getAnomalies()));
                    break;
                default:
                    throw new BadRequestException("Unsupported report type: " + type);
            }
            csv.flush();
        }
        return out.toByteArray();
    }

    private void writeSummaryCsvSection(
        CSVPrinter csv,
        ReportSummaryResponse summary,
        SalesAnalyticsResponse analytics
    ) throws IOException {
        csv.printRecord("Metric", "Value");
        csv.printRecord("Dataset ID", summary.getDatasetId());
        csv.printRecord("Dataset Name", summary.getDatasetName());
        csv.printRecord("Original Filename", summary.getOriginalFilename());
        csv.printRecord("Status", summary.getDatasetStatus());
        csv.printRecord("Date Range", formatDateRange(summary.getStartDate(), summary.getEndDate()));
        csv.printRecord("Total Uploaded Rows", summary.getTotalRows());
        csv.printRecord("Valid Processed Rows", summary.getValidRows());
        csv.printRecord("Duplicates Skipped", summary.getDuplicateRowsSkipped());
        csv.printRecord("Total Revenue (INR)", formatBigDecimal(summary.getTotalRevenue()));
        csv.printRecord("Total Quantity Sold", summary.getTotalQuantitySold());
        csv.printRecord("Total Products", summary.getTotalProducts());
        csv.printRecord("Active Sales Days", summary.getActiveDays());
        csv.printRecord("Avg Daily Revenue (INR)", formatBigDecimal(summary.getAvgDailyRevenue()));
        csv.printRecord("Avg Daily Units Sold", roundTwo(summary.getAvgDailyQuantity()));
        csv.printRecord("Forecasted Products", summary.getForecastProductCount());
        csv.printRecord("Total 7-Day Predicted Demand", summary.getTotalPredictedDemand7d());
        csv.printRecord("Total 30-Day Predicted Demand", summary.getTotalPredictedDemand30d());
        csv.printRecord("Average Model MAE", summary.getAvgMae() != null ? summary.getAvgMae() : "N/A");
        csv.printRecord("Average Model RMSE", summary.getAvgRmse() != null ? summary.getAvgRmse() : "N/A");
        csv.printRecord("Critical Stock Products", summary.getCriticalCount());
        csv.printRecord("Reorder Required Products", summary.getReorderRequiredCount());
        csv.printRecord("Total Recommended Order Qty", summary.getTotalUnitsToOrder());
        csv.printRecord("Total Sales Anomalies Detected", summary.getTotalAnomalies());

        csv.println();
        csv.printRecord("Category", "Products", "Units Sold", "Revenue (INR)", "Revenue Share (%)");
        for (CategorySalesDto cat : safeList(analytics.getCategoryBreakdown())) {
            csv.printRecord(
                cat.getCategory(),
                cat.getProductCount(),
                cat.getTotalQuantity(),
                formatBigDecimal(cat.getTotalRevenue()),
                roundTwo(cat.getRevenueSharePercent())
            );
        }

        csv.println();
        csv.printRecord("Ranking", "Product Code", "Product Name", "Category", "Units Sold", "Revenue (INR)", "Current Stock");
        for (ProductSalesSummaryDto p : safeList(analytics.getBestSellingProducts())) {
            csv.printRecord(
                "Best Selling",
                p.getProductCode(),
                p.getProductName(),
                p.getCategory(),
                p.getTotalQuantitySold(),
                formatBigDecimal(p.getTotalRevenue()),
                p.getCurrentStock()
            );
        }
        for (ProductSalesSummaryDto p : safeList(analytics.getLowestSellingProducts())) {
            csv.printRecord(
                "Lowest Selling",
                p.getProductCode(),
                p.getProductName(),
                p.getCategory(),
                p.getTotalQuantitySold(),
                formatBigDecimal(p.getTotalRevenue()),
                p.getCurrentStock()
            );
        }
    }

    private void writeForecastCsvTable(CSVPrinter csv, List<ForecastViewDto> forecasts) throws IOException {
        csv.printRecord(
            "Product Code", "Product Name", "Category", "Horizon (Days)",
            "Predicted Total Demand", "Predicted Daily Avg", "Model Used",
            "MAE", "RMSE", "Reliability Note"
        );
        for (ForecastViewDto f : forecasts) {
            csv.printRecord(
                f.getProductCode(),
                f.getProductName(),
                f.getCategory(),
                f.getHorizonDays(),
                roundTwo(f.getPredictedTotalDemand()),
                roundTwo(f.getPredictedDailyAvg()),
                f.getModelUsed(),
                f.getMae() != null ? roundTwo(f.getMae()) : "N/A",
                f.getRmse() != null ? roundTwo(f.getRmse()) : "N/A",
                nullSafe(f.getReliabilityNote())
            );
        }
    }

    private void writeRestockCsvTable(CSVPrinter csv, List<RestockRecommendationDto> items) throws IOException {
        csv.printRecord(
            "Product Code", "Product Name", "Category", "Current Stock",
            "Predicted 7d Demand", "Predicted 30d Demand", "Avg Daily Demand",
            "Lead Time (Days)", "Expected Lead-Time Demand", "Safety Stock",
            "Reorder Point", "Target Stock Level", "Recommended Order Qty",
            "Stock Status", "Calculation Explanation"
        );
        for (RestockRecommendationDto r : items) {
            csv.printRecord(
                r.getProductCode(),
                r.getProductName(),
                r.getCategory(),
                r.getCurrentStock(),
                roundTwo(r.getPredictedDemand7d()),
                roundTwo(r.getPredictedDemand30d()),
                roundTwo(r.getAvgDailyDemand()),
                r.getSupplierLeadTime(),
                roundTwo(r.getExpectedLeadTimeDemand()),
                roundTwo(r.getSafetyStock()),
                roundTwo(r.getReorderPoint()),
                roundTwo(r.getTargetStockLevel()),
                r.getRecommendedOrderQty(),
                r.getStockStatus(),
                nullSafe(r.getExplanation())
            );
        }
    }

    private void writeAnomaliesCsvTable(CSVPrinter csv, List<AnomalyRecordDto> anomalies) throws IOException {
        csv.printRecord(
            "Anomaly Date", "Product Code", "Product Name", "Category",
            "Actual Qty", "Expected Qty", "Deviation Score",
            "Anomaly Type", "Detection Method", "Explanation"
        );
        for (AnomalyRecordDto a : anomalies) {
            csv.printRecord(
                a.getAnomalyDate() != null ? a.getAnomalyDate().toString() : "",
                a.getProductCode(),
                a.getProductName(),
                a.getCategory(),
                a.getActualQuantity(),
                roundTwo(a.getExpectedQuantity()),
                roundTwo(a.getDeviationScore()),
                a.getAnomalyType(),
                a.getDetectionMethod(),
                nullSafe(a.getReason())
            );
        }
    }

    // -------------------------------------------------------------------------
    // Excel (.xlsx) Generation with Apache POI
    // -------------------------------------------------------------------------

    private byte[] buildExcelReport(
        String type,
        ReportSummaryResponse summary,
        SalesAnalyticsResponse analytics,
        DatasetForecastResponse forecastData,
        DatasetRestockResponse restockData,
        DatasetAnomaliesResponse anomalyData
    ) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ExcelStyles styles = new ExcelStyles(workbook);

            switch (type) {
                case "summary":
                    addExecutiveSummarySheet(workbook, styles, summary);
                    addSalesAnalyticsSheet(workbook, styles, analytics);
                    break;
                case "forecast":
                    addForecastSheet(workbook, styles, safeList(forecastData.getForecasts()));
                    break;
                case "restock":
                    addRestockSheet(workbook, styles, safeList(restockData.getRecommendations()));
                    break;
                case "anomalies":
                    addAnomaliesSheet(workbook, styles, safeList(anomalyData.getAnomalies()));
                    break;
                case "full":
                    addExecutiveSummarySheet(workbook, styles, summary);
                    addSalesAnalyticsSheet(workbook, styles, analytics);
                    addForecastSheet(workbook, styles, safeList(forecastData.getForecasts()));
                    addRestockSheet(workbook, styles, safeList(restockData.getRecommendations()));
                    addAnomaliesSheet(workbook, styles, safeList(anomalyData.getAnomalies()));
                    break;
                default:
                    throw new BadRequestException("Unsupported report type: " + type);
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    private void addExecutiveSummarySheet(XSSFWorkbook wb, ExcelStyles styles, ReportSummaryResponse summary) {
        Sheet sheet = wb.createSheet("Executive Summary");
        int[] maxWidths = new int[]{28, 36};
        int rowIdx = 0;

        Row titleRow = sheet.createRow(rowIdx++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("IntelliStock AI — Executive Analysis Summary");
        titleCell.setCellStyle(styles.sectionTitleStyle);
        rowIdx++;

        rowIdx = writeHeaderRow(sheet, rowIdx, styles, maxWidths, "Metric", "Value");

        List<Object[]> kpis = Arrays.asList(
            new Object[]{"Dataset ID", summary.getDatasetId()},
            new Object[]{"Dataset Name", summary.getDatasetName()},
            new Object[]{"Original Filename", summary.getOriginalFilename()},
            new Object[]{"Dataset Status", summary.getDatasetStatus() != null ? summary.getDatasetStatus().name() : ""},
            new Object[]{"Uploaded At", summary.getUploadedAt() != null ? summary.getUploadedAt().format(TS_FMT) : ""},
            new Object[]{"Analyzed At", summary.getAnalyzedAt() != null ? summary.getAnalyzedAt().format(TS_FMT) : "Not yet analyzed"},
            new Object[]{"Sales Date Range", formatDateRange(summary.getStartDate(), summary.getEndDate())},
            new Object[]{"Total Uploaded Rows", summary.getTotalRows()},
            new Object[]{"Valid Processed Rows", summary.getValidRows()},
            new Object[]{"Duplicate Rows Skipped", summary.getDuplicateRowsSkipped()},
            new Object[]{"Invalid Rows Skipped", summary.getInvalidRowsSkipped()},
            new Object[]{"Total Revenue (INR)", toDouble(summary.getTotalRevenue())},
            new Object[]{"Total Quantity Sold", summary.getTotalQuantitySold()},
            new Object[]{"Total Products", summary.getTotalProducts()},
            new Object[]{"Active Sales Days", summary.getActiveDays()},
            new Object[]{"Avg Daily Revenue (INR)", toDouble(summary.getAvgDailyRevenue())},
            new Object[]{"Avg Daily Units Sold", roundTwo(summary.getAvgDailyQuantity())},
            new Object[]{"Forecasted Products", summary.getForecastProductCount()},
            new Object[]{"Random Forest Models", summary.getRandomForestCount()},
            new Object[]{"Moving Average Baselines", summary.getMovingAverageCount()},
            new Object[]{"Total 7-Day Predicted Demand", summary.getTotalPredictedDemand7d()},
            new Object[]{"Total 30-Day Predicted Demand", summary.getTotalPredictedDemand30d()},
            new Object[]{"Average Model MAE", summary.getAvgMae() != null ? summary.getAvgMae() : "N/A"},
            new Object[]{"Average Model RMSE", summary.getAvgRmse() != null ? summary.getAvgRmse() : "N/A"},
            new Object[]{"Critical Stock Products", summary.getCriticalCount()},
            new Object[]{"Reorder Required Products", summary.getReorderRequiredCount()},
            new Object[]{"Low Stock Products", summary.getLowStockCount()},
            new Object[]{"Healthy Stock Products", summary.getHealthyStockCount()},
            new Object[]{"Total Recommended Order Units", summary.getTotalUnitsToOrder()},
            new Object[]{"Sales Anomalies Detected", summary.getTotalAnomalies()},
            new Object[]{"Demand Spikes / Drops", summary.getSpikeCount() + " spikes / " + summary.getDropCount() + " drops"}
        );

        for (Object[] entry : kpis) {
            writeDataRow(sheet, rowIdx++, styles, maxWidths, entry);
        }

        applyColumnWidths(sheet, maxWidths);
    }

    private void addSalesAnalyticsSheet(XSSFWorkbook wb, ExcelStyles styles, SalesAnalyticsResponse analytics) {
        Sheet sheet = wb.createSheet("Sales Analytics");
        int[] maxWidths = new int[7];
        int rowIdx = 0;

        Row catTitle = sheet.createRow(rowIdx++);
        Cell catCell = catTitle.createCell(0);
        catCell.setCellValue("Category-Wise Revenue Breakdown");
        catCell.setCellStyle(styles.sectionTitleStyle);

        rowIdx = writeHeaderRow(sheet, rowIdx, styles, maxWidths,
            "Category", "Products", "Total Units Sold", "Total Revenue (INR)", "Revenue Share (%)");
        for (CategorySalesDto cat : safeList(analytics.getCategoryBreakdown())) {
            writeDataRow(sheet, rowIdx++, styles, maxWidths,
                cat.getCategory(),
                cat.getProductCount(),
                cat.getTotalQuantity(),
                toDouble(cat.getTotalRevenue()),
                roundTwo(cat.getRevenueSharePercent())
            );
        }

        rowIdx++;
        Row prodTitle = sheet.createRow(rowIdx++);
        Cell prodCell = prodTitle.createCell(0);
        prodCell.setCellValue("Best-Selling & Lowest-Selling Products");
        prodCell.setCellStyle(styles.sectionTitleStyle);

        rowIdx = writeHeaderRow(sheet, rowIdx, styles, maxWidths,
            "Ranking Group", "Product Code", "Product Name", "Category", "Total Units Sold", "Total Revenue (INR)", "Current Stock");
        for (ProductSalesSummaryDto p : safeList(analytics.getBestSellingProducts())) {
            writeDataRow(sheet, rowIdx++, styles, maxWidths,
                "Best Selling", p.getProductCode(), p.getProductName(), p.getCategory(),
                p.getTotalQuantitySold(), toDouble(p.getTotalRevenue()), p.getCurrentStock());
        }
        for (ProductSalesSummaryDto p : safeList(analytics.getLowestSellingProducts())) {
            writeDataRow(sheet, rowIdx++, styles, maxWidths,
                "Lowest Selling", p.getProductCode(), p.getProductName(), p.getCategory(),
                p.getTotalQuantitySold(), toDouble(p.getTotalRevenue()), p.getCurrentStock());
        }

        applyColumnWidths(sheet, maxWidths);
    }

    private void addForecastSheet(XSSFWorkbook wb, ExcelStyles styles, List<ForecastViewDto> forecasts) {
        Sheet sheet = wb.createSheet("Demand Forecasts");
        sheet.createFreezePane(0, 1);
        int[] maxWidths = new int[10];
        int rowIdx = 0;

        rowIdx = writeHeaderRow(sheet, rowIdx, styles, maxWidths,
            "Product Code", "Product Name", "Category", "Horizon (Days)",
            "Predicted Total Demand", "Predicted Daily Avg", "Model Used",
            "MAE", "RMSE", "Reliability Note"
        );

        for (ForecastViewDto f : forecasts) {
            writeDataRow(sheet, rowIdx++, styles, maxWidths,
                f.getProductCode(),
                f.getProductName(),
                f.getCategory(),
                f.getHorizonDays(),
                roundTwo(f.getPredictedTotalDemand()),
                roundTwo(f.getPredictedDailyAvg()),
                f.getModelUsed(),
                f.getMae() != null ? roundTwo(f.getMae()) : "N/A",
                f.getRmse() != null ? roundTwo(f.getRmse()) : "N/A",
                nullSafe(f.getReliabilityNote())
            );
        }

        applyColumnWidths(sheet, maxWidths);
    }

    private void addRestockSheet(XSSFWorkbook wb, ExcelStyles styles, List<RestockRecommendationDto> items) {
        Sheet sheet = wb.createSheet("Restocking Plan");
        sheet.createFreezePane(0, 1);
        int[] maxWidths = new int[15];
        int rowIdx = 0;

        rowIdx = writeHeaderRow(sheet, rowIdx, styles, maxWidths,
            "Product Code", "Product Name", "Category", "Current Stock",
            "Predicted 7d", "Predicted 30d", "Avg Daily Demand", "Lead Time (d)",
            "Expected Lead-Time Demand", "Safety Stock", "Reorder Point",
            "Target Stock Level", "Recommended Order Qty", "Stock Status", "Explanation"
        );

        for (RestockRecommendationDto r : items) {
            writeDataRow(sheet, rowIdx++, styles, maxWidths,
                r.getProductCode(),
                r.getProductName(),
                r.getCategory(),
                r.getCurrentStock(),
                roundTwo(r.getPredictedDemand7d()),
                roundTwo(r.getPredictedDemand30d()),
                roundTwo(r.getAvgDailyDemand()),
                r.getSupplierLeadTime(),
                roundTwo(r.getExpectedLeadTimeDemand()),
                roundTwo(r.getSafetyStock()),
                roundTwo(r.getReorderPoint()),
                roundTwo(r.getTargetStockLevel()),
                r.getRecommendedOrderQty(),
                r.getStockStatus(),
                nullSafe(r.getExplanation())
            );
        }

        applyColumnWidths(sheet, maxWidths);
    }

    private void addAnomaliesSheet(XSSFWorkbook wb, ExcelStyles styles, List<AnomalyRecordDto> anomalies) {
        Sheet sheet = wb.createSheet("Sales Anomalies");
        sheet.createFreezePane(0, 1);
        int[] maxWidths = new int[10];
        int rowIdx = 0;

        rowIdx = writeHeaderRow(sheet, rowIdx, styles, maxWidths,
            "Anomaly Date", "Product Code", "Product Name", "Category",
            "Actual Qty", "Expected Qty", "Deviation Score",
            "Anomaly Type", "Detection Method", "Explanation"
        );

        for (AnomalyRecordDto a : anomalies) {
            writeDataRow(sheet, rowIdx++, styles, maxWidths,
                a.getAnomalyDate() != null ? a.getAnomalyDate().toString() : "",
                a.getProductCode(),
                a.getProductName(),
                a.getCategory(),
                a.getActualQuantity(),
                roundTwo(a.getExpectedQuantity()),
                roundTwo(a.getDeviationScore()),
                a.getAnomalyType(),
                a.getDetectionMethod(),
                nullSafe(a.getReason())
            );
        }

        applyColumnWidths(sheet, maxWidths);
    }

    private int writeHeaderRow(Sheet sheet, int rowIdx, ExcelStyles styles, int[] maxWidths, String... headers) {
        Row row = sheet.createRow(rowIdx);
        row.setHeightInPoints(22);
        for (int i = 0; i < headers.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(styles.headerStyle);
            updateMaxWidth(maxWidths, i, headers[i]);
        }
        return rowIdx + 1;
    }

    private void writeDataRow(Sheet sheet, int rowIdx, ExcelStyles styles, int[] maxWidths, Object... values) {
        Row row = sheet.createRow(rowIdx);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            Object val = values[i];
            if (val instanceof Integer || val instanceof Long) {
                cell.setCellValue(((Number) val).longValue());
                cell.setCellStyle(styles.integerStyle);
            } else if (val instanceof Double || val instanceof Float) {
                cell.setCellValue(((Number) val).doubleValue());
                cell.setCellStyle(styles.decimalStyle);
            } else {
                String text = val == null ? "" : String.valueOf(val);
                cell.setCellValue(text);
                cell.setCellStyle(styles.textStyle);
                updateMaxWidth(maxWidths, i, text);
            }
            if (val instanceof Number) {
                updateMaxWidth(maxWidths, i, String.valueOf(val));
            }
        }
    }

    private void updateMaxWidth(int[] maxWidths, int colIdx, String text) {
        if (colIdx < maxWidths.length && text != null) {
            maxWidths[colIdx] = Math.max(maxWidths[colIdx], Math.min(48, text.length() + 4));
        }
    }

    private void applyColumnWidths(Sheet sheet, int[] maxWidths) {
        for (int i = 0; i < maxWidths.length; i++) {
            int chars = Math.max(12, Math.min(50, maxWidths[i]));
            sheet.setColumnWidth(i, chars * 256);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers & Types
    // -------------------------------------------------------------------------

    private String normalizeType(String rawType) {
        String type = rawType == null ? "full" : rawType.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("summary", "forecast", "restock", "anomalies", "full").contains(type)) {
            throw new BadRequestException(
                "Invalid report type '" + rawType + "'. Allowed values: summary, forecast, restock, anomalies, full."
            );
        }
        return type;
    }

    private String normalizeFormat(String rawFormat) {
        String fmt = rawFormat == null ? "xlsx" : rawFormat.trim().toLowerCase(Locale.ROOT);
        if ("excel".equals(fmt)) {
            fmt = "xlsx";
        }
        if (!"csv".equals(fmt) && !"xlsx".equals(fmt)) {
            throw new BadRequestException(
                "Invalid export format '" + rawFormat + "'. Allowed values: csv, xlsx."
            );
        }
        return fmt;
    }

    private String buildFilename(Dataset dataset, String type, String format) {
        String baseName = dataset.getDatasetName() == null ? "dataset_" + dataset.getId() : dataset.getDatasetName();
        String safeBase = baseName.replaceAll("[^A-Za-z0-9_-]+", "_").replaceAll("^_+|_+$", "");
        if (safeBase.isEmpty()) {
            safeBase = "dataset_" + dataset.getId();
        }
        return String.format("%s_%s_report.%s", safeBase, type, format);
    }

    private String formatDateRange(java.time.LocalDate start, java.time.LocalDate end) {
        if (start == null || end == null) {
            return "N/A";
        }
        return start + " to " + end;
    }

    private String formatBigDecimal(BigDecimal value) {
        return value == null ? "0.00" : String.format(Locale.US, "%.2f", value);
    }

    private double toDouble(BigDecimal value) {
        return value == null ? 0.0 : roundTwo(value.doubleValue());
    }

    private double roundTwo(double val) {
        return Math.round(val * 100.0) / 100.0;
    }

    private String nullSafe(String s) {
        return s == null ? "" : s;
    }

    private <T> List<T> safeList(List<T> list) {
        return list == null ? Collections.emptyList() : list;
    }

    /**
     * Immutable container holding generated report bytes, filename, and MIME type.
     */
    public static class ExportedReport {
        private final byte[] content;
        private final String filename;
        private final MediaType mediaType;

        public ExportedReport(byte[] content, String filename, MediaType mediaType) {
            this.content = content;
            this.filename = filename;
            this.mediaType = mediaType;
        }

        public byte[] getContent() {
            return content;
        }

        public String getFilename() {
            return filename;
        }

        public MediaType getMediaType() {
            return mediaType;
        }
    }

    private static class ExcelStyles {
        final CellStyle sectionTitleStyle;
        final CellStyle headerStyle;
        final CellStyle textStyle;
        final CellStyle integerStyle;
        final CellStyle decimalStyle;

        ExcelStyles(Workbook wb) {
            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            titleFont.setColor(IndexedColors.DARK_BLUE.getIndex());
            this.sectionTitleStyle = wb.createCellStyle();
            this.sectionTitleStyle.setFont(titleFont);

            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            this.headerStyle = wb.createCellStyle();
            this.headerStyle.setFont(headerFont);
            this.headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            this.headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            this.headerStyle.setAlignment(HorizontalAlignment.LEFT);
            this.headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            this.textStyle = wb.createCellStyle();
            this.textStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            DataFormat df = wb.createDataFormat();
            this.integerStyle = wb.createCellStyle();
            this.integerStyle.setDataFormat(df.getFormat("#,##0"));
            this.integerStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            this.decimalStyle = wb.createCellStyle();
            this.decimalStyle.setDataFormat(df.getFormat("#,##0.00"));
            this.decimalStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        }
    }
}
