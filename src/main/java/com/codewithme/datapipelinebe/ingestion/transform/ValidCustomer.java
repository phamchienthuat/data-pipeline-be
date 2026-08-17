package com.codewithme.datapipelinebe.ingestion.transform;

import com.codewithme.datapipelinebe.ingestion.raw.SourceMetadata;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ValidCustomer(

        SourceMetadata source,

        String customerId,
        String fullName,
        String email,
        String phone,
        String country,
        LocalDate dateOfBirth,
        LocalDateTime createdAt

) {
}
