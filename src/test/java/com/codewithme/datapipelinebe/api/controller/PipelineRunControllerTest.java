package com.codewithme.datapipelinebe.api.controller;

import com.codewithme.datapipelinebe.ingestion.service.PipelineTriggerService;
import com.codewithme.datapipelinebe.persistence.entity.PipelineRunEntity;
import com.codewithme.datapipelinebe.persistence.entity.PipelineRunStatus;
import com.codewithme.datapipelinebe.persistence.repository.PipelineRunRepository;
import com.codewithme.datapipelinebe.persistence.repository.RejectedRecordRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP-layer test for {@link PipelineRunController}, going through the real Spring
 * MVC dispatcher (unlike PipelineTriggerServiceTest, which calls the service directly).
 * Guards against route path/method regressions and PipelineRunResponse::from mapping
 * bugs on the POST /api/pipeline-runs/trigger endpoint that a service-only test cannot
 * catch.
 */
@WebMvcTest(PipelineRunController.class)
class PipelineRunControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PipelineRunRepository pipelineRunRepository;

    @MockitoBean
    private RejectedRecordRepository rejectedRecordRepository;

    @MockitoBean
    private PipelineTriggerService pipelineTriggerService;

    @Test
    void triggerEndpoint_returnsOkWithMappedPipelineRunResponses() throws Exception {
        PipelineRunEntity run = new PipelineRunEntity();
        run.setId(1L);
        run.setSourceFileId("file-1");
        run.setSourceFileName("customers_2026_01_01.gsheet");
        run.setSheetName("customers");
        run.setStatus(PipelineRunStatus.COMPLETED);
        run.setTotalRecords(2);
        run.setSuccessRecords(2);
        run.setRejectedRecords(0);
        run.setStartedAt(LocalDateTime.of(2026, 1, 1, 0, 0, 0));
        run.setFinishedAt(LocalDateTime.of(2026, 1, 1, 0, 1, 0));

        when(pipelineTriggerService.runIngestion()).thenReturn(List.of(run));

        mockMvc.perform(post("/api/pipeline-runs/trigger"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].sourceFileId").value("file-1"))
                .andExpect(jsonPath("$[0].sourceFileName").value("customers_2026_01_01.gsheet"))
                .andExpect(jsonPath("$[0].sheetName").value("customers"))
                .andExpect(jsonPath("$[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$[0].totalRecords").value(2))
                .andExpect(jsonPath("$[0].successRecords").value(2))
                .andExpect(jsonPath("$[0].rejectedRecords").value(0))
                .andExpect(jsonPath("$[0].startedAt").value("2026-01-01T00:00:00"))
                .andExpect(jsonPath("$[0].finishedAt").value("2026-01-01T00:01:00"));
    }

    @Test
    void triggerEndpoint_noMatchingSheets_returnsOkWithEmptyList() throws Exception {
        when(pipelineTriggerService.runIngestion()).thenReturn(List.of());

        mockMvc.perform(post("/api/pipeline-runs/trigger"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
