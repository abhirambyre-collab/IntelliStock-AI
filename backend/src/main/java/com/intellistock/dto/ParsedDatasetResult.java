package com.intellistock.dto;

import java.util.List;
import java.util.Map;

/**
 * Holds the complete parsed output of an uploaded CSV or Excel file.
 */
public class ParsedDatasetResult {

    private final int totalRows;
    private final int validRows;
    private final int duplicateRowsSkipped;
    private final int invalidRowsSkipped;
    private final Map<String, String> columnMapping;
    private final List<String> warnings;
    private final List<ParsedSalesRow> rows;

    public ParsedDatasetResult(
        int totalRows,
        int validRows,
        int duplicateRowsSkipped,
        int invalidRowsSkipped,
        Map<String, String> columnMapping,
        List<String> warnings,
        List<ParsedSalesRow> rows
    ) {
        this.totalRows = totalRows;
        this.validRows = validRows;
        this.duplicateRowsSkipped = duplicateRowsSkipped;
        this.invalidRowsSkipped = invalidRowsSkipped;
        this.columnMapping = columnMapping;
        this.warnings = warnings;
        this.rows = rows;
    }

    public int getTotalRows() {
        return totalRows;
    }

    public int getValidRows() {
        return validRows;
    }

    public int getDuplicateRowsSkipped() {
        return duplicateRowsSkipped;
    }

    public int getInvalidRowsSkipped() {
        return invalidRowsSkipped;
    }

    public Map<String, String> getColumnMapping() {
        return columnMapping;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public List<ParsedSalesRow> getRows() {
        return rows;
    }
}
