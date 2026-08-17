package com.codewithme.datapipelinebe.ingestion.validation;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CustomerSchemaValidator {

    private static final List<String> EXPECTED_HEADER = List.of(
            "customer_id",
            "full_name",
            "email",
            "phone",
            "country",
            "date_of_birth",
            "created_at"
    );

    public void validate(List<Object> header) {

        List<String> actualHeader = header.stream()
                .map(cell -> cell == null ? null : cell.toString())
                .toList();

        if (!EXPECTED_HEADER.equals(actualHeader)) {
            throw new SchemaValidationException(
                    "Expected header " + EXPECTED_HEADER + " but got " + actualHeader
            );
        }
    }
}
