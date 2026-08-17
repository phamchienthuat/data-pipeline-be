package com.codewithme.datapipelinebe.ingestion.validation;

import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;

import java.util.List;

public record ValidationSummary(

        List<CustomerRawRecord> validRecords,
        List<RejectedRecord> rejectedRecords

) {
}
