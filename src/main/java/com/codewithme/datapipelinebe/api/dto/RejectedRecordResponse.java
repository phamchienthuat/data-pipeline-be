package com.codewithme.datapipelinebe.api.dto;

import com.codewithme.datapipelinebe.persistence.entity.RejectedRecordEntity;

import java.util.List;

public record RejectedRecordResponse(

        Long id,
        Integer rowNumber,
        String externalCustomerId,
        String fullName,
        String email,
        String phone,
        String country,
        String dateOfBirth,
        String createdAt,
        List<ValidationErrorResponse> errors

) {

    public static RejectedRecordResponse from(RejectedRecordEntity entity) {
        return new RejectedRecordResponse(
                entity.getId(),
                entity.getRowNumber(),
                entity.getExternalCustomerId(),
                entity.getFullName(),
                entity.getEmail(),
                entity.getPhone(),
                entity.getCountry(),
                entity.getDateOfBirth(),
                entity.getCreatedAt(),
                entity.getErrors().stream()
                        .map(ValidationErrorResponse::from)
                        .toList()
        );
    }
}
