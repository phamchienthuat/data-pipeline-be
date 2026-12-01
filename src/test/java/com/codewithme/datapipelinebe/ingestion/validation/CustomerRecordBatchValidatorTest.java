package com.codewithme.datapipelinebe.ingestion.validation;

import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;
import com.codewithme.datapipelinebe.ingestion.raw.SourceMetadata;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerRecordBatchValidatorTest {

    private final CustomerRecordBatchValidator batchValidator =
            new CustomerRecordBatchValidator(new CustomerRecordValidator());

    @Test
    void splitsValidAndRejectedRecords() {
        CustomerRawRecord good = new CustomerRawRecord(new SourceMetadata("f", "n", "s", 2),
                "C1", "A", "a@example.com", null, "VN", "1990-01-01", "2024-01-01T10:00:00");
        CustomerRawRecord bad = new CustomerRawRecord(new SourceMetadata("f", "n", "s", 3),
                "", "B", "b@example.com", null, "VN", "1990-01-01", "2024-01-01T10:00:00");

        ValidationSummary summary = batchValidator.validate(List.of(good, bad));

        assertThat(summary.validRecords()).containsExactly(good);
        assertThat(summary.rejectedRecords()).singleElement().satisfies(r -> {
            assertThat(r.record()).isEqualTo(bad);
            assertThat(r.errors()).extracting(ValidationError::field).containsExactly("customer_id");
        });
    }

    @Test
    void emptyInputGivesEmptySummary() {
        ValidationSummary summary = batchValidator.validate(List.of());

        assertThat(summary.validRecords()).isEmpty();
        assertThat(summary.rejectedRecords()).isEmpty();
    }
}
