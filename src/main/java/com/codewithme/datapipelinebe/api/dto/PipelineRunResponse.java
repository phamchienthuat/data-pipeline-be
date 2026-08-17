package com.codewithme.datapipelinebe.api.dto;

import com.codewithme.datapipelinebe.persistence.entity.PipelineRunEntity;
import com.codewithme.datapipelinebe.persistence.entity.PipelineRunStatus;

import java.time.LocalDateTime;

public record PipelineRunResponse(

        Long id,
        String sourceFileId,
        String sourceFileName,
        String sheetName,
        PipelineRunStatus status,
        Integer totalRecords,
        Integer successRecords,
        Integer rejectedRecords,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        String errorCode,
        String errorMessage

) {

    public static PipelineRunResponse from(PipelineRunEntity entity) {
        return new PipelineRunResponse(
                entity.getId(),
                entity.getSourceFileId(),
                entity.getSourceFileName(),
                entity.getSheetName(),
                entity.getStatus(),
                entity.getTotalRecords(),
                entity.getSuccessRecords(),
                entity.getRejectedRecords(),
                entity.getStartedAt(),
                entity.getFinishedAt(),
                entity.getErrorCode(),
                entity.getErrorMessage()
        );
    }
}
