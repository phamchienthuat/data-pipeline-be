package com.codewithme.datapipelinebe.ingestion.raw;

public record CustomerRawRecord(

        SourceMetadata source,

        String customerId,
        String fullName,
        String email,
        String phone,
        String country,
        String dateOfBirth,
        String createdAt

) {
}