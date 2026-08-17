package com.codewithme.datapipelinebe.api.dto;

import com.codewithme.datapipelinebe.ingestion.validation.ValidationErrorCode;
import com.codewithme.datapipelinebe.persistence.entity.ValidationErrorEmbeddable;

public record ValidationErrorResponse(

        String field,
        ValidationErrorCode code,
        String message

) {

    public static ValidationErrorResponse from(ValidationErrorEmbeddable embeddable) {
        return new ValidationErrorResponse(
                embeddable.getField(),
                embeddable.getCode(),
                embeddable.getMessage()
        );
    }
}
