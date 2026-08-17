package com.codewithme.datapipelinebe.persistence.service;

import com.codewithme.datapipelinebe.persistence.entity.PipelineRunEntity;
import com.codewithme.datapipelinebe.persistence.entity.PipelineRunStatus;
import com.codewithme.datapipelinebe.persistence.repository.PipelineRunRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PipelineRunService {

    private final PipelineRunRepository pipelineRunRepository;

    public PipelineRunEntity start(String sourceFileId, String sourceFileName, String sheetName) {

        PipelineRunEntity run = new PipelineRunEntity();
        run.setSourceFileId(sourceFileId);
        run.setSourceFileName(sourceFileName);
        run.setSheetName(sheetName);
        run.setStatus(PipelineRunStatus.RUNNING);
        run.setStartedAt(LocalDateTime.now());

        return pipelineRunRepository.save(run);
    }

    public PipelineRunEntity complete(PipelineRunEntity run, int total, int success) {

        run.setTotalRecords(total);
        run.setSuccessRecords(success);
        run.setRejectedRecords(0);
        run.setStatus(PipelineRunStatus.COMPLETED);
        run.setFinishedAt(LocalDateTime.now());

        return pipelineRunRepository.save(run);
    }

    public PipelineRunEntity completeWithErrors(PipelineRunEntity run, int total, int success, int rejected) {

        run.setTotalRecords(total);
        run.setSuccessRecords(success);
        run.setRejectedRecords(rejected);
        run.setStatus(PipelineRunStatus.COMPLETED_WITH_ERRORS);
        run.setFinishedAt(LocalDateTime.now());

        return pipelineRunRepository.save(run);
    }

    public PipelineRunEntity fail(PipelineRunEntity run, String errorCode, String errorMessage) {

        run.setStatus(PipelineRunStatus.FAILED);
        run.setErrorCode(errorCode);
        run.setErrorMessage(errorMessage);
        run.setFinishedAt(LocalDateTime.now());

        return pipelineRunRepository.save(run);
    }
}
