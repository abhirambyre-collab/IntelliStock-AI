package com.intellistock;

import com.intellistock.repository.DatasetRepository;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests covering CSV, XLSX, and XLS uploads, flexible column mapping,
 * duplicate/invalid row handling, preview, listing, deletion, and error handling.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DatasetUploadIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DatasetRepository datasetRepository;

    @BeforeEach
    void cleanDb() {
        datasetRepository.deleteAll();
    }

    @Test
    void shouldUploadValidatePreviewListAndDeleteCsvDataset() throws Exception {
        String csvContent = """
            sale_date,sku,item_name,department,qty,price,stock,lead_time
            2026-01-01,P101,Basmati Rice 5kg,Grocery,25,350,120,5
            2026-01-01,P101,Basmati Rice 5kg,Grocery,25,350,120,5
            2026-01-02,P102,Sunflower Oil 1L,Grocery,15,150,80,4
            bad-date,P103,Broken Row,Grocery,-5,100,20,3
            """;

        MockMultipartFile file = new MockMultipartFile(
            "file",
            "retail_sample.csv",
            "text/csv",
            csvContent.getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/datasets/upload")
                .file(file)
                .param("datasetName", "Q1 Alias Test"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.dataset.datasetName", is("Q1 Alias Test")))
            .andExpect(jsonPath("$.dataset.fileType", is("CSV")))
            .andExpect(jsonPath("$.dataset.totalRows", is(4)))
            .andExpect(jsonPath("$.dataset.validRows", is(2)))
            .andExpect(jsonPath("$.dataset.duplicateRowsSkipped", is(1)))
            .andExpect(jsonPath("$.dataset.invalidRowsSkipped", is(1)))
            .andExpect(jsonPath("$.dataset.status", is("UPLOADED")))
            .andExpect(jsonPath("$.previewRows", hasSize(2)))
            .andExpect(jsonPath("$.previewRows[0].revenue", is(8750.00)))
            .andExpect(jsonPath("$.columnMapping.Product_ID", is("sku")));

        Long id = datasetRepository.findAll().get(0).getId();

        mockMvc.perform(get("/api/datasets"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].id", is(id.intValue())));

        mockMvc.perform(get("/api/datasets/" + id + "/preview"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.previewRows", hasSize(2)));

        mockMvc.perform(delete("/api/datasets/" + id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message", containsString("deleted")));

        mockMvc.perform(get("/api/datasets/" + id))
            .andExpect(status().isNotFound());
    }

    @Test
    void shouldUploadValidXlsxAndXlsFiles() throws Exception {
        byte[] xlsxBytes = createExcelBytes(new XSSFWorkbook());
        MockMultipartFile xlsxFile = new MockMultipartFile(
            "file",
            "sales.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            xlsxBytes
        );

        mockMvc.perform(multipart("/api/datasets/upload").file(xlsxFile))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.dataset.fileType", is("XLSX")))
            .andExpect(jsonPath("$.dataset.validRows", is(1)))
            .andExpect(jsonPath("$.previewRows[0].productId", is("P201")));

        byte[] xlsBytes = createExcelBytes(new HSSFWorkbook());
        MockMultipartFile xlsFile = new MockMultipartFile(
            "file",
            "sales.xls",
            "application/vnd.ms-excel",
            xlsBytes
        );

        mockMvc.perform(multipart("/api/datasets/upload").file(xlsFile))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.dataset.fileType", is("XLS")))
            .andExpect(jsonPath("$.dataset.validRows", is(1)));
    }

    @Test
    void shouldRejectUnsupportedExtensionAndMissingColumns() throws Exception {
        MockMultipartFile badExt = new MockMultipartFile(
            "file",
            "notes.txt",
            "text/plain",
            "hello world".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/datasets/upload").file(badExt))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message", containsString("Unsupported file format")));

        MockMultipartFile missingCols = new MockMultipartFile(
            "file",
            "bad_columns.csv",
            "text/csv",
            "Date,Product_Name\n2026-01-01,Rice\n".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/datasets/upload").file(missingCols))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message", containsString("Missing mandatory column(s)")))
            .andExpect(jsonPath("$.message", containsString("Product_ID")));
    }

    @Test
    void shouldSupportCamelCaseColumnHeaders() throws Exception {
        String csvContent = """
            Date,ProductId,ProductName,ProductCategory,Quantity,UnitPrice,Total,CurrentStock,SupplierLeadTime
            2026-01-10,P301,Masala Noodles Pack,Snacks,20,84.00,1680.00,390,3
            """;

        MockMultipartFile file = new MockMultipartFile(
            "file",
            "camelcase_sales.csv",
            "text/csv",
            csvContent.getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/datasets/upload").file(file))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.dataset.validRows", is(1)))
            .andExpect(jsonPath("$.columnMapping.Unit_Price", is("UnitPrice")))
            .andExpect(jsonPath("$.columnMapping.Category", is("ProductCategory")))
            .andExpect(jsonPath("$.columnMapping.Revenue", is("Total")));
    }

    private byte[] createExcelBytes(Workbook workbook) throws Exception {
        try (workbook; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Sales");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Date");
            header.createCell(1).setCellValue("Product_ID");
            header.createCell(2).setCellValue("Product_Name");
            header.createCell(3).setCellValue("Category");
            header.createCell(4).setCellValue("Quantity_Sold");
            header.createCell(5).setCellValue("Unit_Price");
            header.createCell(6).setCellValue("Revenue");
            header.createCell(7).setCellValue("Current_Stock");
            header.createCell(8).setCellValue("Supplier_Lead_Time");

            Row row = sheet.createRow(1);
            row.createCell(0).setCellValue("2026-01-05");
            row.createCell(1).setCellValue("P201");
            row.createCell(2).setCellValue("Amul Butter 500g");
            row.createCell(3).setCellValue("Dairy");
            row.createCell(4).setCellValue(10);
            row.createCell(5).setCellValue(275.0);
            row.createCell(6).setCellValue(2750.0);
            row.createCell(7).setCellValue(100);
            row.createCell(8).setCellValue(2);

            workbook.write(out);
            return out.toByteArray();
        }
    }
}
