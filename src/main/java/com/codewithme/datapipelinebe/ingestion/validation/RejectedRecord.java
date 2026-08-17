package com.codewithme.datapipelinebe.ingestion.validation;

import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;

import java.util.List;

public record RejectedRecord(

        CustomerRawRecord record,
        List<ValidationError> errors

) {
}
