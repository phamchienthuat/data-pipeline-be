package com.codewithme.datapipelinebe.ingestion.validation;

import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class CustomerRecordBatchValidator {

    private final CustomerRecordValidator recordValidator;

    public ValidationSummary validate(List<CustomerRawRecord> records) {

        List<CustomerRawRecord> validRecords = new ArrayList<>();
        List<RejectedRecord> rejectedRecords = new ArrayList<>();

        for (CustomerRawRecord record : records) {

            ValidationResult result = recordValidator.validate(record);

            if (result.valid()) {
                validRecords.add(record);
            } else {
                rejectedRecords.add(new RejectedRecord(record, result.errors()));
            }
        }

        return new ValidationSummary(validRecords, rejectedRecords);
    }
}
