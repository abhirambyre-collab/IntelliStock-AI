package com.intellistock.service;

import com.intellistock.dto.ParsedDatasetResult;
import com.intellistock.dto.ParsedSalesRow;
import com.intellistock.exception.BadRequestException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Streams and parses CSV, XLSX, and XLS retail datasets, maps flexible column names,
 * validates data types, handles missing values, and detects duplicate rows.
 */
@Service
public class DatasetParserService {

    private static final int MAX_WARNINGS = 20;
    private static final int DEFAULT_LEAD_TIME_DAYS = 3;

    private enum CanonicalColumn {
        DATE("Date", true, List.of("date", "sale_date", "sales_date", "order_date", "transaction_date", "bill_date")),
        PRODUCT_ID("Product_ID", true, List.of("product_id", "productid", "sku", "sku_id", "item_id", "item_code", "product_code")),
        PRODUCT_NAME("Product_Name", true, List.of("product_name", "productname", "item_name", "product", "name", "title")),
        CATEGORY("Category", true, List.of("category", "product_category", "department", "dept", "group")),
        QUANTITY_SOLD("Quantity_Sold", true, List.of("quantity_sold", "quantity", "qty", "qty_sold", "units_sold", "units", "sold_qty")),
        UNIT_PRICE("Unit_Price", true, List.of("unit_price", "price", "selling_price", "mrp", "rate", "item_price")),
        REVENUE("Revenue", false, List.of("revenue", "total_revenue", "total_sales", "sales_amount", "amount", "total_price", "sales", "total")),
        CURRENT_STOCK("Current_Stock", true, List.of("current_stock", "stock", "inventory", "available_stock", "stock_on_hand", "closing_stock")),
        SUPPLIER_LEAD_TIME("Supplier_Lead_Time", true, List.of("supplier_lead_time", "lead_time", "lead_time_days", "supplier_lead_days", "delivery_days"));

        private final String displayName;
        private final boolean required;
        private final List<String> aliases;

        CanonicalColumn(String displayName, boolean required, List<String> aliases) {
            this.displayName = displayName;
            this.required = required;
            this.aliases = aliases;
        }
    }

    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d-MMM-yyyy", Locale.ENGLISH)
    );

    @FunctionalInterface
    private interface CellReader {
        String readCell(int columnIndex);
    }

    /**
     * Parses the entire file and retains all valid rows (used for database persistence).
     */
    public ParsedDatasetResult parse(InputStream inputStream, String fileType) {
        return parseForPreview(inputStream, fileType, Integer.MAX_VALUE);
    }

    /**
     * Streams and validates every row in the file while retaining at most maxRowsToRetain
     * sample rows in memory, keeping large uploads (e.g. 70+ MB CSVs) fast and memory-safe.
     */
    public ParsedDatasetResult parseForPreview(InputStream inputStream, String fileType, int maxRowsToRetain) {
        String normalizedType = fileType == null ? "" : fileType.trim().toUpperCase(Locale.ROOT);
        try {
            return switch (normalizedType) {
                case "CSV" -> parseCsv(inputStream, maxRowsToRetain);
                case "XLSX", "XLS" -> parseExcel(inputStream, maxRowsToRetain);
                default -> throw new BadRequestException("Unsupported file type: " + fileType);
            };
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Failed to read " + normalizedType + " file: " + ex.getMessage());
        }
    }

    private ParsedDatasetResult parseCsv(InputStream inputStream, int maxRowsToRetain) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8), 65536)) {
            CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .build();

            try (CSVParser parser = format.parse(reader)) {
                List<String> rawHeaders = parser.getHeaderNames();
                if (rawHeaders == null || rawHeaders.isEmpty()) {
                    throw new BadRequestException("The CSV file is empty or missing a header row.");
                }

                HeaderMapping headerMapping = resolveHeaders(rawHeaders);
                ValidationAccumulator accumulator = new ValidationAccumulator(headerMapping, maxRowsToRetain);

                int dataRowNumber = 1;
                for (CSVRecord record : parser) {
                    if (isCsvRecordBlank(record)) {
                        continue;
                    }
                    dataRowNumber++;
                    accumulator.processRow(dataRowNumber, idx -> idx < record.size() ? record.get(idx) : "");
                }

                return accumulator.buildResult();
            }
        }
    }

    private ParsedDatasetResult parseExcel(InputStream inputStream, int maxRowsToRetain) throws IOException {
        try (Workbook workbook = WorkbookFactory.create(inputStream)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new BadRequestException("The Excel workbook contains no sheets.");
            }
            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rowIterator = sheet.iterator();

            Row headerRow = null;
            while (rowIterator.hasNext()) {
                Row candidate = rowIterator.next();
                if (!isExcelRowBlank(candidate)) {
                    headerRow = candidate;
                    break;
                }
            }
            if (headerRow == null) {
                throw new BadRequestException("The Excel sheet is empty or missing a header row.");
            }

            DataFormatter formatter = new DataFormatter(Locale.ENGLISH);
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();

            int columnCount = headerRow.getLastCellNum();
            List<String> rawHeaders = new ArrayList<>(columnCount);
            for (int i = 0; i < columnCount; i++) {
                Cell cell = headerRow.getCell(i, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                String text = cell == null ? "" : formatter.formatCellValue(cell, evaluator).trim();
                rawHeaders.add(text);
            }

            HeaderMapping headerMapping = resolveHeaders(rawHeaders);
            ValidationAccumulator accumulator = new ValidationAccumulator(headerMapping, maxRowsToRetain);

            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();
                if (isExcelRowBlank(row)) {
                    continue;
                }
                int excelRowNumber = row.getRowNum() + 1;
                accumulator.processRow(excelRowNumber, idx -> {
                    if (idx >= columnCount) {
                        return "";
                    }
                    Cell cell = row.getCell(idx, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    return readExcelCellValue(cell, formatter, evaluator);
                });
            }

            return accumulator.buildResult();
        }
    }

    private String readExcelCellValue(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            type = evaluator.evaluateFormulaCell(cell);
        }
        if (type == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate().toString();
        }
        return formatter.formatCellValue(cell, evaluator).trim();
    }

    private HeaderMapping resolveHeaders(List<String> rawHeaders) {
        Map<CanonicalColumn, Integer> columnIndices = new EnumMap<>(CanonicalColumn.class);
        Map<String, String> displayMapping = new LinkedHashMap<>();

        List<String> cleanedHeaders = new ArrayList<>(rawHeaders.size());
        for (int i = 0; i < rawHeaders.size(); i++) {
            String header = stripBom(rawHeaders.get(i)).trim();
            cleanedHeaders.add(header);
            String normalized = normalizeHeader(header);

            for (CanonicalColumn canonical : CanonicalColumn.values()) {
                if (!columnIndices.containsKey(canonical) && canonical.aliases.contains(normalized)) {
                    columnIndices.put(canonical, i);
                    displayMapping.put(canonical.displayName, header);
                }
            }
        }

        List<String> missingColumns = new ArrayList<>();
        for (CanonicalColumn canonical : CanonicalColumn.values()) {
            if (canonical.required && !columnIndices.containsKey(canonical)) {
                missingColumns.add(canonical.displayName);
            }
        }

        if (!missingColumns.isEmpty()) {
            throw new BadRequestException(
                "Missing mandatory column(s): " + String.join(", ", missingColumns) +
                ". Found columns: " + String.join(", ", cleanedHeaders)
            );
        }

        if (!columnIndices.containsKey(CanonicalColumn.REVENUE)) {
            displayMapping.put(CanonicalColumn.REVENUE.displayName, "(Computed: Quantity_Sold * Unit_Price)");
        }

        return new HeaderMapping(columnIndices, displayMapping);
    }

    private class ValidationAccumulator {
        private final HeaderMapping mapping;
        private final int maxRowsToRetain;
        private final List<ParsedSalesRow> retainedRows = new ArrayList<>();
        private final List<String> warnings = new ArrayList<>();
        private final Set<String> seenRowKeys = new HashSet<>();

        private int totalRows = 0;
        private int validRows = 0;
        private int duplicateRowsSkipped = 0;
        private int invalidRowsSkipped = 0;

        private ValidationAccumulator(HeaderMapping mapping, int maxRowsToRetain) {
            this.mapping = mapping;
            this.maxRowsToRetain = maxRowsToRetain;
        }

        private void processRow(int rowNumber, CellReader reader) {
            totalRows++;
            try {
                LocalDate date = parseDate(getCell(reader, mapping, CanonicalColumn.DATE));
                String productId = cleanCode(requireText(getCell(reader, mapping, CanonicalColumn.PRODUCT_ID), "Product_ID"));
                String productName = cleanSpaces(requireText(getCell(reader, mapping, CanonicalColumn.PRODUCT_NAME), "Product_Name"));
                String category = normalizeCategory(getCell(reader, mapping, CanonicalColumn.CATEGORY));
                int quantitySold = parseNonNegativeInt(getCell(reader, mapping, CanonicalColumn.QUANTITY_SOLD), "Quantity_Sold");
                BigDecimal unitPrice = parsePositiveDecimal(getCell(reader, mapping, CanonicalColumn.UNIT_PRICE), "Unit_Price");

                String rawStock = getCell(reader, mapping, CanonicalColumn.CURRENT_STOCK);
                int currentStock = rawStock.isBlank() ? 0 : parseNonNegativeInt(rawStock, "Current_Stock");

                String rawLeadTime = getCell(reader, mapping, CanonicalColumn.SUPPLIER_LEAD_TIME);
                int leadTime;
                if (rawLeadTime.isBlank()) {
                    leadTime = DEFAULT_LEAD_TIME_DAYS;
                    addWarning(warnings, "Row " + rowNumber + ": Missing Supplier_Lead_Time defaulted to " + DEFAULT_LEAD_TIME_DAYS + " days.");
                } else {
                    leadTime = parseNonNegativeInt(rawLeadTime, "Supplier_Lead_Time");
                }

                BigDecimal revenue;
                String rawRevenue = getCell(reader, mapping, CanonicalColumn.REVENUE);
                if (rawRevenue.isBlank()) {
                    revenue = unitPrice.multiply(BigDecimal.valueOf(quantitySold)).setScale(2, RoundingMode.HALF_UP);
                } else {
                    revenue = parseNonNegativeDecimal(rawRevenue, "Revenue").setScale(2, RoundingMode.HALF_UP);
                    if (revenue.compareTo(BigDecimal.ZERO) == 0 && quantitySold > 0) {
                        revenue = unitPrice.multiply(BigDecimal.valueOf(quantitySold)).setScale(2, RoundingMode.HALF_UP);
                        addWarning(warnings, "Row " + rowNumber + ": Zero revenue with positive quantity recomputed from Unit_Price * Quantity_Sold.");
                    }
                }

                String duplicateKey = date + "|" + productId.toLowerCase(Locale.ROOT) + "|" + quantitySold + "|" + unitPrice.stripTrailingZeros().toPlainString();
                if (!seenRowKeys.add(duplicateKey)) {
                    duplicateRowsSkipped++;
                    addWarning(warnings, "Row " + rowNumber + ": Duplicate record for " + productId + " on " + date + " skipped.");
                    return;
                }

                validRows++;
                if (retainedRows.size() < maxRowsToRetain) {
                    retainedRows.add(new ParsedSalesRow(
                        date,
                        productId,
                        productName,
                        category,
                        quantitySold,
                        unitPrice.setScale(2, RoundingMode.HALF_UP),
                        revenue,
                        currentStock,
                        leadTime
                    ));
                }
            } catch (IllegalArgumentException ex) {
                invalidRowsSkipped++;
                addWarning(warnings, "Row " + rowNumber + ": " + ex.getMessage());
            }
        }

        private ParsedDatasetResult buildResult() {
            if (totalRows == 0) {
                throw new BadRequestException("The uploaded file contains headers but no data rows.");
            }
            if (validRows == 0) {
                String firstIssue = warnings.isEmpty() ? "All rows failed validation." : warnings.get(0);
                throw new BadRequestException("No valid sales records found in the file. " + firstIssue);
            }
            return new ParsedDatasetResult(
                totalRows,
                validRows,
                duplicateRowsSkipped,
                invalidRowsSkipped,
                mapping.displayMapping,
                warnings,
                retainedRows
            );
        }
    }

    private String getCell(CellReader reader, HeaderMapping mapping, CanonicalColumn col) {
        Integer idx = mapping.columnIndices.get(col);
        if (idx == null || idx < 0) {
            return "";
        }
        String val = reader.readCell(idx);
        return val == null ? "" : val.trim();
    }

    private LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Missing Date value.");
        }
        for (DateTimeFormatter formatter : DATE_FORMATTERS) {
            try {
                LocalDate parsed = LocalDate.parse(raw.trim(), formatter);
                if (parsed.getYear() < 1990 || parsed.getYear() > 2100) {
                    throw new IllegalArgumentException("Date year out of valid range (1990-2100): '" + raw + "'.");
                }
                return parsed;
            } catch (DateTimeParseException ignored) {
                // Try next format
            }
        }
        throw new IllegalArgumentException("Invalid Date '" + raw + "'. Expected YYYY-MM-DD or DD/MM/YYYY.");
    }

    private String cleanSpaces(String text) {
        return text.trim().replaceAll("\\s+", " ");
    }

    private String cleanCode(String code) {
        return cleanSpaces(code).toUpperCase(Locale.ROOT);
    }

    private String normalizeCategory(String rawCategory) {
        if (rawCategory == null || rawCategory.isBlank()) {
            return "Uncategorized";
        }
        String collapsed = cleanSpaces(rawCategory);
        String[] words = collapsed.split(" ");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            if (w.equals("&") || w.equalsIgnoreCase("and")) {
                sb.append(w.equals("&") ? "&" : "and");
            } else {
                sb.append(Character.toUpperCase(w.charAt(0)));
                if (w.length() > 1) {
                    sb.append(w.substring(1).toLowerCase(Locale.ROOT));
                }
            }
        }
        return sb.length() == 0 ? "Uncategorized" : sb.toString();
    }

    private String requireText(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Missing " + fieldName + " value.");
        }
        return raw.trim();
    }

    private int parseNonNegativeInt(String raw, String fieldName) {
        BigDecimal decimal = parseNumeric(raw, fieldName);
        int value;
        try {
            value = decimal.intValueExact();
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException(fieldName + " must be a whole number, found '" + raw + "'.");
        }
        if (value < 0) {
            throw new IllegalArgumentException(fieldName + " cannot be negative (" + value + ").");
        }
        return value;
    }

    private BigDecimal parsePositiveDecimal(String raw, String fieldName) {
        BigDecimal value = parseNumeric(raw, fieldName);
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(fieldName + " must be greater than zero, found '" + raw + "'.");
        }
        return value;
    }

    private BigDecimal parseNonNegativeDecimal(String raw, String fieldName) {
        BigDecimal value = parseNumeric(raw, fieldName);
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(fieldName + " cannot be negative (" + raw + ").");
        }
        return value;
    }

    private BigDecimal parseNumeric(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Missing " + fieldName + " value.");
        }
        String cleaned = raw.replace("₹", "")
            .replace("$", "")
            .replace(",", "")
            .trim();
        try {
            return new BigDecimal(cleaned);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid number for " + fieldName + ": '" + raw + "'.");
        }
    }

    private void addWarning(List<String> warnings, String message) {
        if (warnings.size() < MAX_WARNINGS) {
            warnings.add(message);
        }
    }

    private String stripBom(String text) {
        if (text != null && text.startsWith("\uFEFF")) {
            return text.substring(1);
        }
        return text == null ? "" : text;
    }

    private String normalizeHeader(String header) {
        return header.trim()
            .replaceAll("([a-z0-9])([A-Z])", "$1_$2")
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "_")
            .replaceAll("^_+|_+$", "");
    }

    private boolean isCsvRecordBlank(CSVRecord record) {
        for (String val : record) {
            if (val != null && !val.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private boolean isExcelRowBlank(Row row) {
        if (row == null) return true;
        for (int c = row.getFirstCellNum(); c < row.getLastCellNum(); c++) {
            Cell cell = row.getCell(c, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
            if (cell != null && cell.getCellType() != CellType.BLANK && !cell.toString().trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static class HeaderMapping {
        private final Map<CanonicalColumn, Integer> columnIndices;
        private final Map<String, String> displayMapping;

        private HeaderMapping(Map<CanonicalColumn, Integer> columnIndices, Map<String, String> displayMapping) {
            this.columnIndices = columnIndices;
            this.displayMapping = displayMapping;
        }
    }
}
