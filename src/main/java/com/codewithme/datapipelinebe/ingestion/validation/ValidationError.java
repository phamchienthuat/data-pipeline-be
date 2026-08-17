package com.codewithme.datapipelinebe.ingestion.validation;

public record ValidationError(

        String field,
        ValidationErrorCode code,
        String message

) {
}
