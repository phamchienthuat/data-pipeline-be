package com.codewithme.datapipelinebe.ingestion.service;

import com.codewithme.datapipelinebe.ingestion.transform.CustomerTransformer;
import com.codewithme.datapipelinebe.ingestion.validation.CustomerRecordBatchValidator;
import com.codewithme.datapipelinebe.ingestion.validation.RejectedRecord;
import com.codewithme.datapipelinebe.ingestion.validation.SchemaValidationException;
import com.codewithme.datapipelinebe.ingestion.validation.ValidationSummary;
import com.codewithme.datapipelinebe.persistence.entity.CustomerEntity;
import com.codewithme.datapipelinebe.persistence.entity.PipelineRunEntity;
import com.codewithme.datapipelinebe.persistence.entity.RejectedRecordEntity;
import com.codewithme.datapipelinebe.persistence.repository.CustomerRepository;
import com.codewithme.datapipelinebe.persistence.repository.RejectedRecordRepository;
import com.codewithme.datapipelinebe.persistence.service.PipelineRunService;
import com.codewithme.datapipelinebe.source.GoogleDriveSource;
import com.codewithme.datapipelinebe.source.GoogleSheetsSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class PipelineTriggerService {

    private static final String ERROR_INVALID_SCHEMA = "INVALID_SCHEMA";
    private static final String ERROR_SOURCE_READ_ERROR = "SOURCE_READ_ERROR";
    private static final String ERROR_UNKNOWN = "UNKNOWN_ERROR";

    private final GoogleDriveSource driveSource;
    private final GoogleSheetsSource sheetsSource;
    private final CustomerRawIngestionService ingestionService;
    private final CustomerRecordBatchValidator batchValidator;
    private final CustomerTransformer transformer;
    private final CustomerRepository customerRepository;
    private final RejectedRecordRepository rejectedRecordRepository;
    private final PipelineRunService pipelineRunService;

    @Value("${google.drive.folder-id}")
    private String folderId;

    @Value("${google.sheets.customer-range}")
    private String customerRange;

    public List<PipelineRunEntity> runIngestion() throws IOException {

        var files = driveSource.listCustomerSheets(folderId);

        List<PipelineRunEntity> runs = new ArrayList<>();

        int totalValid = 0;
        int totalRejected = 0;

        for (var file : files) {

            PipelineRunEntity run = pipelineRunService.start(file.getId(), file.getName(), "customers");

            try {
                var rows = sheetsSource.read(
                        file.getId(),
                        customerRange
                );

                var rawRecords = ingestionService.ingest(
                        rows,
                        file.getId(),
                        file.getName(),
                        "customers"
                );

                ValidationSummary summary = batchValidator.validate(rawRecords);

                var validCustomers = summary.validRecords().stream()
                        .map(transformer::transform)
                        .toList();

                validCustomers.forEach(customer ->
                        log.info("{}", customer)
                );

                customerRepository.saveAll(
                        validCustomers.stream()
                                .map(customer -> CustomerEntity.from(customer, run))
                                .toList()
                );

                for (RejectedRecord rejected : summary.rejectedRecords()) {
                    log.warn(
                            "Rejected record - file={} row={}: {}",
                            rejected.record().source().fileName(),
                            rejected.record().source().rowNumber(),
                            rejected.errors()
                    );
                }

                rejectedRecordRepository.saveAll(
                        summary.rejectedRecords().stream()
                                .map(rejected -> RejectedRecordEntity.from(rejected, run))
                                .toList()
                );

                int total = rawRecords.size();
                int success = summary.validRecords().size();
                int rejected = summary.rejectedRecords().size();

                log.info("- {} [{}]: {} valid, {} rejected", file.getName(), file.getId(), success, rejected);

                if (rejected == 0) {
                    pipelineRunService.complete(run, total, success);
                } else {
                    pipelineRunService.completeWithErrors(run, total, success, rejected);
                }

                totalValid += success;
                totalRejected += rejected;
            } catch (SchemaValidationException e) {
                log.error("- {} [{}]: failed to ingest: {}", file.getName(), file.getId(), e.getMessage());
                pipelineRunService.fail(run, ERROR_INVALID_SCHEMA, e.getMessage());
            } catch (IOException e) {
                log.error("- {} [{}]: failed to ingest: {}", file.getName(), file.getId(), e.getMessage());
                pipelineRunService.fail(run, ERROR_SOURCE_READ_ERROR, e.getMessage());
            } catch (Exception e) {
                log.error("- {} [{}]: failed to ingest: {}", file.getName(), file.getId(), e.getMessage());
                pipelineRunService.fail(run, ERROR_UNKNOWN, e.getMessage());
            }

            runs.add(run);
        }

        log.info("Ingestion complete: {} valid, {} rejected", totalValid, totalRejected);

        return runs;
    }
}
