package com.codewithme.datapipelinebe.ingestion.transform;

import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
public class CustomerTransformer {

    // caller must only pass records that already passed CustomerRecordValidator
    public ValidCustomer transform(CustomerRawRecord raw) {

        return new ValidCustomer(
                raw.source(),
                raw.customerId().trim(),
                raw.fullName().trim(),
                raw.email().trim(),
                trimToNull(raw.phone()),
                raw.country().trim().toUpperCase(),
                LocalDate.parse(raw.dateOfBirth().trim(), DateTimeFormatter.ISO_LOCAL_DATE),
                LocalDateTime.parse(raw.createdAt().trim(), DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        );
    }

    private String trimToNull(String value) {

        if (value == null) {
            return null;
        }

        String trimmed = value.trim();

        return trimmed.isEmpty() ? null : trimmed;
    }
}
