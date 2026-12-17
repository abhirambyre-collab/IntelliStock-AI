package com.intellistock.service;

import com.intellistock.dto.DatasetPreviewResponse;
import com.intellistock.dto.DatasetResponse;
import com.intellistock.dto.ParsedDatasetResult;
import com.intellistock.dto.ParsedSalesRow;
import com.intellistock.entity.Dataset;
import com.intellistock.entity.DatasetStatus;
import com.intellistock.exception.BadRequestException;
import com.intellistock.exception.ResourceNotFoundException;
import com.intellistock.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Handles dataset file validation, upload storage, metadata persistence in MySQL,
 * and preview generation.
 */
@Service
public class DatasetService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("csv", "xlsx", "xls");
    private static final int PREVIEW_ROW_LIMIT = 25;

    private final DatasetRepository datasetRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final SalesRecordRepository salesRecordRepository;
    private final ForecastResultRepository forecastResultRepository;
    private final RestockRecommendationRepository restockRecommendationRepository;
    private final AnomalyRecordRepository anomalyRecordRepository;
    private final DatasetProcessingHistoryRepository historyRepository;
    private final DatasetParserService parserService;
    private final Path uploadRoot;

    public DatasetService(
        DatasetRepository datasetRepository,
        CategoryRepository categoryRepository,
        ProductRepository productRepository,
        SalesRecordRepository salesRecordRepository,
        ForecastResultRepository forecastResultRepository,
        RestockRecommendationRepository restockRecommendationRepository,
        AnomalyRecordRepository anomalyRecordRepository,
        DatasetProcessingHistoryRepository historyRepository,
        DatasetParserService parserService,
        @Value("${intellistock.storage.upload-dir:uploads}") String uploadDir
    ) {
        this.datasetRepository = datasetRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.salesRecordRepository = salesRecordRepository;
        this.forecastResultRepository = forecastResultRepository;
        this.restockRecommendationRepository = restockRecommendationRepository;
        this.anomalyRecordRepository = anomalyRecordRepository;
        this.historyRepository = historyRepository;
        this.parserService = parserService;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Transactional
    public DatasetPreviewResponse uploadAndValidate(MultipartFile file, String customDatasetName) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded file is empty. Please choose a valid CSV or Excel dataset.");
        }

        String originalFilename = sanitizeFilename(file.getOriginalFilename());
        String extension = extractExtension(originalFilename);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Unsupported file format '." + extension + "'. Only .csv, .xlsx, and .xls files are allowed.");
        }
        String fileType = extension.toUpperCase(Locale.ROOT);

        // Stream and validate file contents BEFORE saving metadata or file to disk
        ParsedDatasetResult parsed;
        try (InputStream is = file.getInputStream()) {
            parsed = parserService.parseForPreview(is, fileType, PREVIEW_ROW_LIMIT);
        } catch (IOException ex) {
            throw new BadRequestException("Could not read uploaded file: " + ex.getMessage());
        }

        String storedFilename = UUID.randomUUID() + "_" + originalFilename;
        saveFileToDisk(file, storedFilename);

        String resolvedName = (customDatasetName != null && !customDatasetName.isBlank())
            ? customDatasetName.trim()
            : stripExtension(originalFilename);

        Dataset dataset = new Dataset();
        dataset.setDatasetName(resolvedName);
        dataset.setOriginalFilename(originalFilename);
        dataset.setStoredFilename(storedFilename);
        dataset.setFileType(fileType);
        dataset.setTotalRows(parsed.getTotalRows());
        dataset.setValidRows(parsed.getValidRows());
        dataset.setDuplicateRowsSkipped(parsed.getDuplicateRowsSkipped());
        dataset.setInvalidRowsSkipped(parsed.getInvalidRowsSkipped());
        dataset.setStatus(DatasetStatus.UPLOADED);

        Dataset saved = datasetRepository.save(dataset);
        return buildPreviewResponse(saved, parsed);
    }

    @Transactional(readOnly = true)
    public List<DatasetResponse> listDatasets() {
        return datasetRepository.findAllByOrderByUploadedAtDesc()
            .stream()
            .map(DatasetResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public DatasetResponse getDataset(Long id) {
        return DatasetResponse.fromEntity(findDatasetOrThrow(id));
    }

    @Transactional(readOnly = true)
    public DatasetPreviewResponse getDatasetPreview(Long id) {
        Dataset dataset = findDatasetOrThrow(id);
        ParsedDatasetResult parsed = parseStoredFileForPreview(dataset);
        return buildPreviewResponse(dataset, parsed);
    }

    /**
     * Parses the stored uploaded file for an existing dataset (reused by Phase 5 processing).
     */
    public ParsedDatasetResult parseStoredFile(Dataset dataset) {
        return parseStoredFileInternal(dataset, Integer.MAX_VALUE);
    }

    private ParsedDatasetResult parseStoredFileForPreview(Dataset dataset) {
        return parseStoredFileInternal(dataset, PREVIEW_ROW_LIMIT);
    }

    private ParsedDatasetResult parseStoredFileInternal(Dataset dataset, int maxRowsToRetain) {
        if (dataset.getStoredFilename() == null || dataset.getStoredFilename().isBlank()) {
            throw new BadRequestException("Stored file reference is missing for dataset #" + dataset.getId());
        }
        Path filePath = uploadRoot.resolve(dataset.getStoredFilename()).normalize();
        if (!filePath.startsWith(uploadRoot) || !Files.exists(filePath)) {
            throw new ResourceNotFoundException("Uploaded file for dataset #" + dataset.getId() + " was not found on disk.");
        }
        try (InputStream is = Files.newInputStream(filePath)) {
            return parserService.parseForPreview(is, dataset.getFileType(), maxRowsToRetain);
        } catch (IOException ex) {
            throw new BadRequestException("Unable to open stored dataset file: " + ex.getMessage());
        }
    }

    @Transactional
    public void deleteDataset(Long id) {
        Dataset dataset = findDatasetOrThrow(id);
        if (dataset.getStoredFilename() != null && !dataset.getStoredFilename().isBlank()) {
            Path filePath = uploadRoot.resolve(dataset.getStoredFilename()).normalize();
            if (filePath.startsWith(uploadRoot)) {
                try {
                    Files.deleteIfExists(filePath);
                } catch (IOException ignored) {
                    // Best-effort cleanup of stored file
                }
            }
        }
        anomalyRecordRepository.deleteByDatasetId(id);
        restockRecommendationRepository.deleteByDatasetId(id);
        forecastResultRepository.deleteByDatasetId(id);
        salesRecordRepository.deleteByDatasetId(id);
        productRepository.deleteByDatasetId(id);
        categoryRepository.deleteByDatasetId(id);
        historyRepository.deleteByDatasetId(id);
        datasetRepository.delete(dataset);
    }

    public Dataset findDatasetOrThrow(Long id) {
        return datasetRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Dataset not found with ID: " + id));
    }

    private DatasetPreviewResponse buildPreviewResponse(Dataset dataset, ParsedDatasetResult parsed) {
        List<ParsedSalesRow> previewRows = parsed.getRows().stream()
            .limit(PREVIEW_ROW_LIMIT)
            .toList();
        return new DatasetPreviewResponse(
            DatasetResponse.fromEntity(dataset),
            parsed.getColumnMapping(),
            parsed.getWarnings(),
            previewRows
        );
    }

    private void saveFileToDisk(MultipartFile file, String storedFilename) {
        try {
            Files.createDirectories(uploadRoot);
            Path destination = uploadRoot.resolve(storedFilename).normalize();
            if (!destination.startsWith(uploadRoot)) {
                throw new BadRequestException("Invalid file path.");
            }
            try (InputStream is = file.getInputStream()) {
                Files.copy(is, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new BadRequestException("Failed to store uploaded file: " + ex.getMessage());
        }
    }

    private String sanitizeFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new BadRequestException("Uploaded filename is missing.");
        }
        return Paths.get(originalFilename).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String extractExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) {
            throw new BadRequestException("File must have a valid extension (.csv, .xlsx, or .xls).");
        }
        return filename.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
    }

    private String stripExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        return dotIndex > 0 ? filename.substring(0, dotIndex) : filename;
    }
}
