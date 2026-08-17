package com.codewithme.datapipelinebe.ingestion.validation;

public class SchemaValidationException extends RuntimeException {

    public SchemaValidationException(String message) {
        super(message);
    }
}
