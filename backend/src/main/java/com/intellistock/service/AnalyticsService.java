package com.intellistock.service;

import com.intellistock.dto.*;
import com.intellistock.entity.Dataset;
import com.intellistock.entity.Product;
import com.intellistock.entity.RestockRecommendation;
import com.intellistock.entity.SalesRecord;
import com.intellistock.repository.ProductRepository;
import com.intellistock.repository.RestockRecommendationRepository;
import com.intellistock.repository.SalesRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.WeekFields;
import java.util.*;

/**
 * Computes dataset-driven sales analytics (KPIs, daily/weekly/monthly trends,
 * category revenue breakdown, and best/lowest-selling product rankings) directly
 * from persisted MySQL sales records.
 */
@Service
public class AnalyticsService {

    private static final int TOP_PRODUCTS_LIMIT = 5;

    private final DatasetService datasetService;
    private final SalesRecordRepository salesRecordRepository;
    private final ProductRepository productRepository;
    private final RestockRecommendationRepository restockRepository;

    public AnalyticsService(
        DatasetService datasetService,
        SalesRecordRepository salesRecordRepository,
        ProductRepository productRepository,
        RestockRecommendationRepository restockRepository
    ) {
        this.datasetService = datasetService;
        this.salesRecordRepository = salesRecordRepository;
        this.productRepository = productRepository;
        this.restockRepository = restockRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsSummaryResponse getSummary(Long datasetId) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);
        List<SalesRecord> records = salesRecordRepository.findWithProductByDatasetIdOrderBySaleDateAsc(datasetId);
        return buildSummary(dataset, records);
    }

    @Transactional(readOnly = true)
    public SalesAnalyticsResponse getSalesAnalytics(Long datasetId) {
        Dataset dataset = datasetService.findDatasetOrThrow(datasetId);
        List<SalesRecord> records = salesRecordRepository.findWithProductByDatasetIdOrderBySaleDateAsc(datasetId);

        AnalyticsSummaryResponse summary = buildSummary(dataset, records);
        SalesAnalyticsResponse response = new SalesAnalyticsResponse();
        response.setDatasetId(datasetId);
        response.setProcessed(summary.isProcessed());
        response.setSummary(summary);

        if (records.isEmpty()) {
            response.setDailyTrends(Collections.emptyList());
            response.setWeeklyTrends(Collections.emptyList());
            response.setMonthlyTrends(Collections.emptyList());
            response.setCategoryBreakdown(Collections.emptyList());
            response.setBestSellingProducts(Collections.emptyList());
            response.setLowestSellingProducts(Collections.emptyList());
            return response;
        }

        Map<LocalDate, TrendAccumulator> dailyMap = new TreeMap<>();
        Map<String, TrendAccumulator> weeklyMap = new TreeMap<>();
        Map<YearMonth, TrendAccumulator> monthlyMap = new TreeMap<>();
        Map<String, CategoryAccumulator> categoryMap = new LinkedHashMap<>();
        Map<Long, ProductAccumulator> productMap = new LinkedHashMap<>();

        WeekFields isoWeek = WeekFields.ISO;
        BigDecimal grandTotalRevenue = BigDecimal.ZERO;

        for (SalesRecord sr : records) {
            LocalDate date = sr.getSaleDate();
            long qty = sr.getQuantitySold();
            BigDecimal rev = sr.getRevenue();
            grandTotalRevenue = grandTotalRevenue.add(rev);

            // Daily
            dailyMap.computeIfAbsent(date, d -> new TrendAccumulator()).add(qty, rev);

            // Weekly (ISO week e.g. 2026-W01)
            int weekYear = date.get(isoWeek.weekBasedYear());
            int weekNum = date.get(isoWeek.weekOfWeekBasedYear());
            String weekKey = String.format("%d-W%02d", weekYear, weekNum);
            weeklyMap.computeIfAbsent(weekKey, k -> new TrendAccumulator()).add(qty, rev);

            // Monthly (YYYY-MM)
            YearMonth ym = YearMonth.from(date);
            monthlyMap.computeIfAbsent(ym, k -> new TrendAccumulator()).add(qty, rev);

            // Category & Product
            Product product = sr.getProduct();
            String catName = product.getCategory();
            categoryMap.computeIfAbsent(catName, k -> new CategoryAccumulator()).add(product.getId(), qty, rev);
            productMap.computeIfAbsent(product.getId(), id -> new ProductAccumulator(product)).add(qty, rev);
        }

        response.setDailyTrends(
            dailyMap.entrySet().stream()
                .map(e -> new TrendPointDto(e.getKey().toString(), e.getValue().qty, e.getValue().revenue))
                .toList()
        );

        response.setWeeklyTrends(
            weeklyMap.entrySet().stream()
                .map(e -> new TrendPointDto(e.getKey(), e.getValue().qty, e.getValue().revenue))
                .toList()
        );

        response.setMonthlyTrends(
            monthlyMap.entrySet().stream()
                .map(e -> new TrendPointDto(e.getKey().toString(), e.getValue().qty, e.getValue().revenue))
                .toList()
        );

        final BigDecimal totalRevForShare = grandTotalRevenue;
        List<CategorySalesDto> categories = categoryMap.entrySet().stream()
            .map(e -> {
                CategoryAccumulator acc = e.getValue();
                double share = totalRevForShare.compareTo(BigDecimal.ZERO) > 0
                    ? acc.revenue.multiply(BigDecimal.valueOf(100))
                        .divide(totalRevForShare, 2, RoundingMode.HALF_UP)
                        .doubleValue()
                    : 0.0;
                return new CategorySalesDto(
                    e.getKey(),
                    acc.qty,
                    acc.revenue,
                    acc.productIds.size(),
                    share
                );
            })
            .sorted(Comparator.comparing(CategorySalesDto::getTotalRevenue).reversed())
            .toList();
        response.setCategoryBreakdown(categories);

        List<ProductSalesSummaryDto> allProductSummaries = productMap.values().stream()
            .map(acc -> new ProductSalesSummaryDto(
                acc.product.getId(),
                acc.product.getProductCode(),
                acc.product.getProductName(),
                acc.product.getCategory(),
                acc.qty,
                acc.revenue,
                acc.product.getUnitPrice(),
                acc.product.getCurrentStock()
            ))
            .toList();

        List<ProductSalesSummaryDto> bestSelling = allProductSummaries.stream()
            .sorted(
                Comparator.comparingLong(ProductSalesSummaryDto::getTotalQuantitySold).reversed()
                    .thenComparing(ProductSalesSummaryDto::getTotalRevenue, Comparator.reverseOrder())
            )
            .limit(TOP_PRODUCTS_LIMIT)
            .toList();

        List<ProductSalesSummaryDto> lowestSelling = allProductSummaries.stream()
            .sorted(
                Comparator.comparingLong(ProductSalesSummaryDto::getTotalQuantitySold)
                    .thenComparing(ProductSalesSummaryDto::getTotalRevenue)
            )
            .limit(TOP_PRODUCTS_LIMIT)
            .toList();

        response.setBestSellingProducts(bestSelling);
        response.setLowestSellingProducts(lowestSelling);
        return response;
    }

    private AnalyticsSummaryResponse buildSummary(Dataset dataset, List<SalesRecord> records) {
        AnalyticsSummaryResponse summary = new AnalyticsSummaryResponse();
        summary.setDatasetId(dataset.getId());
        summary.setDatasetName(dataset.getDatasetName());

        if (records.isEmpty()) {
            summary.setProcessed(false);
            summary.setTotalRevenue(BigDecimal.ZERO);
            summary.setTotalQuantitySold(0);
            summary.setTotalProducts(productRepository.countByDatasetId(dataset.getId()));
            summary.setActiveDays(0);
            summary.setAvgDailyRevenue(BigDecimal.ZERO);
            summary.setAvgDailyQuantity(0.0);
            summary.setProductsRequiringRestock(0);
            return summary;
        }

        BigDecimal totalRevenue = BigDecimal.ZERO;
        long totalQty = 0;
        Set<LocalDate> uniqueDates = new HashSet<>();
        LocalDate minDate = null;
        LocalDate maxDate = null;

        for (SalesRecord sr : records) {
            totalRevenue = totalRevenue.add(sr.getRevenue());
            totalQty += sr.getQuantitySold();
            LocalDate d = sr.getSaleDate();
            uniqueDates.add(d);
            if (minDate == null || d.isBefore(minDate)) minDate = d;
            if (maxDate == null || d.isAfter(maxDate)) maxDate = d;
        }

        long activeDays = Math.max(1, uniqueDates.size());
        BigDecimal avgDailyRevenue = totalRevenue.divide(BigDecimal.valueOf(activeDays), 2, RoundingMode.HALF_UP);
        double avgDailyQty = Math.round(((double) totalQty / activeDays) * 100.0) / 100.0;

        List<RestockRecommendation> restocks = restockRepository.findByDatasetIdOrderByRecommendedOrderQtyDesc(dataset.getId());
        long restockAlerts = restocks.stream()
            .filter(r -> r.getRecommendedOrderQty() > 0 || !"Healthy Stock".equalsIgnoreCase(r.getStockStatus()))
            .count();

        summary.setProcessed(true);
        summary.setTotalRevenue(totalRevenue.setScale(2, RoundingMode.HALF_UP));
        summary.setTotalQuantitySold(totalQty);
        summary.setTotalProducts(productRepository.countByDatasetId(dataset.getId()));
        summary.setActiveDays(uniqueDates.size());
        summary.setAvgDailyRevenue(avgDailyRevenue);
        summary.setAvgDailyQuantity(avgDailyQty);
        summary.setProductsRequiringRestock(restockAlerts);
        summary.setStartDate(minDate);
        summary.setEndDate(maxDate);
        return summary;
    }

    private static class TrendAccumulator {
        private long qty = 0;
        private BigDecimal revenue = BigDecimal.ZERO;

        private void add(long q, BigDecimal r) {
            this.qty += q;
            this.revenue = this.revenue.add(r);
        }
    }

    private static class CategoryAccumulator {
        private final Set<Long> productIds = new HashSet<>();
        private long qty = 0;
        private BigDecimal revenue = BigDecimal.ZERO;

        private void add(Long productId, long q, BigDecimal r) {
            this.productIds.add(productId);
            this.qty += q;
            this.revenue = this.revenue.add(r);
        }
    }

    private static class ProductAccumulator {
        private final Product product;
        private long qty = 0;
        private BigDecimal revenue = BigDecimal.ZERO;

        private ProductAccumulator(Product product) {
            this.product = product;
        }

        private void add(long q, BigDecimal r) {
            this.qty += q;
            this.revenue = this.revenue.add(r);
        }
    }
}
