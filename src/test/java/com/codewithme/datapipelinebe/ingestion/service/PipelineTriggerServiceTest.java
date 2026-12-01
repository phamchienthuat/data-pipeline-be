package com.codewithme.datapipelinebe.ingestion.service;

import com.codewithme.datapipelinebe.ingestion.mapper.CustomerRawMapper;
import com.codewithme.datapipelinebe.ingestion.transform.CustomerTransformer;
import com.codewithme.datapipelinebe.ingestion.validation.CustomerRecordBatchValidator;
import com.codewithme.datapipelinebe.ingestion.validation.CustomerRecordValidator;
import com.codewithme.datapipelinebe.ingestion.validation.CustomerSchemaValidator;
import com.codewithme.datapipelinebe.persistence.entity.PipelineRunEntity;
import com.codewithme.datapipelinebe.persistence.entity.PipelineRunStatus;
import com.codewithme.datapipelinebe.persistence.repository.CustomerRepository;
import com.codewithme.datapipelinebe.persistence.repository.PipelineRunRepository;
import com.codewithme.datapipelinebe.persistence.repository.RejectedRecordRepository;
import com.codewithme.datapipelinebe.persistence.service.PipelineRunService;
import com.codewithme.datapipelinebe.source.GoogleDriveSource;
import com.codewithme.datapipelinebe.source.GoogleSheetsSource;
import com.google.api.services.drive.model.File;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Covers the 5 scenarios in the I/O & Edge-Case Matrix of
 * spec-manual-pipeline-trigger.md, exercising the real ingestion/validation/
 * transform pipeline against mocked Google sources and repositories so the
 * orchestration behavior moved out of GoogleDriveRunner is verified to be
 * unchanged.
 */
@ExtendWith(MockitoExtension.class)
class PipelineTriggerServiceTest {

    private static final String FOLDER_ID = "folder-123";
    private static final String RANGE = "customers!A:G";

    @Mock
    private GoogleDriveSource driveSource;

    @Mock
    private GoogleSheetsSource sheetsSource;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private RejectedRecordRepository rejectedRecordRepository;

    @Mock
    private PipelineRunRepository pipelineRunRepository;

    private PipelineTriggerService service;

    @BeforeEach
    void setUp() {
        CustomerRawIngestionService ingestionService =
                new CustomerRawIngestionService(new CustomerSchemaValidator(), new CustomerRawMapper());
        CustomerRecordBatchValidator batchValidator =
                new CustomerRecordBatchValidator(new CustomerRecordValidator());
        CustomerTransformer transformer = new CustomerTransformer();
        PipelineRunService pipelineRunService = new PipelineRunService(pipelineRunRepository);

        Mockito.lenient().when(pipelineRunRepository.save(any(PipelineRunEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service = new PipelineTriggerService(
                driveSource,
                sheetsSource,
                ingestionService,
                batchValidator,
                transformer,
                customerRepository,
                rejectedRecordRepository,
                pipelineRunService
        );

        ReflectionTestUtils.setField(service, "folderId", FOLDER_ID);
        ReflectionTestUtils.setField(service, "customerRange", RANGE);
    }

    @Test
    void triggerSucceeds_returnsOneCompletedRunPerMatchingSheet() throws IOException {
        File file1 = driveFile("file-1", "customers_2026_01_01.gsheet");
        File file2 = driveFile("file-2", "customers_2026_01_02.gsheet");

        when(driveSource.listCustomerSheets(FOLDER_ID)).thenReturn(List.of(file1, file2));
        when(sheetsSource.read("file-1", RANGE)).thenReturn(validSheetRows());
        when(sheetsSource.read("file-2", RANGE)).thenReturn(validSheetRows());

        List<PipelineRunEntity> runs = service.runIngestion();

        assertThat(runs).hasSize(2);
        assertThat(runs).allSatisfy(run -> assertThat(run.getStatus())
                .isIn(PipelineRunStatus.COMPLETED, PipelineRunStatus.COMPLETED_WITH_ERRORS));
        verify(customerRepository, Mockito.times(2)).saveAll(any());
    }

    @Test
    void folderHasNoMatchingSheets_returnsEmptyList() throws IOException {
        when(driveSource.listCustomerSheets(FOLDER_ID)).thenReturn(List.of());

        List<PipelineRunEntity> runs = service.runIngestion();

        assertThat(runs).isEmpty();
        verifyNoInteractions(sheetsSource, customerRepository, rejectedRecordRepository);
    }

    @Test
    void sheetHasInvalidSchema_onlyThatRunFailsWhileOthersStillProcess() throws IOException {
        File badFile = driveFile("bad-file", "customers_2026_01_01.gsheet");
        File goodFile = driveFile("good-file", "customers_2026_01_02.gsheet");

        when(driveSource.listCustomerSheets(FOLDER_ID)).thenReturn(List.of(badFile, goodFile));
        when(sheetsSource.read("bad-file", RANGE)).thenReturn(
                List.of(List.of("wrong", "header"))
        );
        when(sheetsSource.read("good-file", RANGE)).thenReturn(validSheetRows());

        List<PipelineRunEntity> runs = service.runIngestion();

        assertThat(runs).hasSize(2);

        PipelineRunEntity badRun = runs.get(0);
        assertThat(badRun.getStatus()).isEqualTo(PipelineRunStatus.FAILED);
        assertThat(badRun.getErrorCode()).isEqualTo("INVALID_SCHEMA");

        PipelineRunEntity goodRun = runs.get(1);
        assertThat(goodRun.getStatus())
                .isIn(PipelineRunStatus.COMPLETED, PipelineRunStatus.COMPLETED_WITH_ERRORS);
    }

    @Test
    void sheetsSourceReadFails_marksRunFailedWithSourceReadError() throws IOException {
        File file = driveFile("file-1", "customers_2026_01_01.gsheet");

        when(driveSource.listCustomerSheets(FOLDER_ID)).thenReturn(List.of(file));
        when(sheetsSource.read("file-1", RANGE)).thenThrow(new IOException("boom"));

        List<PipelineRunEntity> runs = service.runIngestion();

        assertThat(runs).hasSize(1);
        assertThat(runs.get(0).getStatus()).isEqualTo(PipelineRunStatus.FAILED);
        assertThat(runs.get(0).getErrorCode()).isEqualTo("SOURCE_READ_ERROR");
    }

    @Test
    void constructingServiceDoesNotCallGoogleApis_onlyExplicitTriggerDoes() {
        // Guards against re-introducing an auto-run (e.g. CommandLineRunner):
        // simply building the service must never touch Drive/Sheets on its own.
        verifyNoInteractions(driveSource, sheetsSource);
    }

    private File driveFile(String id, String name) {
        File file = new File();
        file.setId(id);
        file.setName(name);
        return file;
    }

    private List<List<Object>> validSheetRows() {
        return List.of(
                List.of("customer_id", "full_name", "email", "phone", "country", "date_of_birth", "created_at"),
                List.of("C1", "Nguyen Van A", "a@example.com", "+84912345678", "VN", "1990-01-01", "2024-01-01T00:00:00")
        );
    }
}
