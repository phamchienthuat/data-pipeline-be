package com.codewithme.datapipelinebe.api.controller;

import com.codewithme.datapipelinebe.api.dto.PipelineRunResponse;
import com.codewithme.datapipelinebe.api.dto.RejectedRecordResponse;
import com.codewithme.datapipelinebe.ingestion.service.PipelineTriggerService;
import com.codewithme.datapipelinebe.persistence.entity.PipelineRunEntity;
import com.codewithme.datapipelinebe.persistence.repository.PipelineRunRepository;
import com.codewithme.datapipelinebe.persistence.repository.RejectedRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/pipeline-runs")
@RequiredArgsConstructor
public class PipelineRunController {

    private final PipelineRunRepository pipelineRunRepository;
    private final RejectedRecordRepository rejectedRecordRepository;
    private final PipelineTriggerService pipelineTriggerService;

    @GetMapping
    public List<PipelineRunResponse> getAll() {
        return pipelineRunRepository.findAllByOrderByStartedAtDesc().stream()
                .map(PipelineRunResponse::from)
                .toList();
    }

    @PostMapping("/trigger")
    public List<PipelineRunResponse> trigger() throws IOException {
        return pipelineTriggerService.runIngestion().stream()
                .map(PipelineRunResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public PipelineRunResponse getById(@PathVariable Long id) {
        return PipelineRunResponse.from(findRunOrThrow(id));
    }

    @GetMapping("/{id}/rejected-records")
    public List<RejectedRecordResponse> getRejectedRecords(@PathVariable Long id) {
        findRunOrThrow(id);

        return rejectedRecordRepository.findByPipelineRunId(id).stream()
                .map(RejectedRecordResponse::from)
                .toList();
    }

    private PipelineRunEntity findRunOrThrow(Long id) {
        return pipelineRunRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Pipeline run not found: " + id
                ));
    }
}
