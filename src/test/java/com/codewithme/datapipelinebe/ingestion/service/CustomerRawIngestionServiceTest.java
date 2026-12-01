package com.codewithme.datapipelinebe.ingestion.service;

import com.codewithme.datapipelinebe.ingestion.mapper.CustomerRawMapper;
import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;
import com.codewithme.datapipelinebe.ingestion.validation.CustomerSchemaValidator;
import com.codewithme.datapipelinebe.ingestion.validation.SchemaValidationException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerRawIngestionServiceTest {

    private static final List<Object> HEADER = List.of(
            "customer_id", "full_name", "email", "phone", "country", "date_of_birth", "created_at");

    private final CustomerRawIngestionService service =
            new CustomerRawIngestionService(new CustomerSchemaValidator(), new CustomerRawMapper());

    @Test
    void emptySheetGivesNoRecords() {
        assertThat(service.ingest(List.of(), "f1", "n", "customers")).isEmpty();
    }

    @Test
    void headerOnlyGivesNoRecords() {
        assertThat(service.ingest(List.of(HEADER), "f1", "n", "customers")).isEmpty();
    }

    @Test
    void mapsRowsWithSourceMetadataAndRowNumbers() {
        List<Object> row = List.of("C1", "A", "a@example.com", "+84912345678", "VN", "1990-01-01", "2024-01-01T10:00:00");

        List<CustomerRawRecord> records = service.ingest(List.of(HEADER, row, row), "f1", "n", "customers");

        assertThat(records).hasSize(2);
        assertThat(records.get(0).customerId()).isEqualTo("C1");
        assertThat(records.get(0).source().fileId()).isEqualTo("f1");
        assertThat(records.get(0).source().rowNumber()).isEqualTo(2);
        assertThat(records.get(1).source().rowNumber()).isEqualTo(3);
    }

    @Test
    void shortRowsAreMappedWithNullForMissingCells() {
        List<Object> shortRow = List.of("C1", "A");

        List<CustomerRawRecord> records = service.ingest(List.of(HEADER, shortRow), "f1", "n", "customers");

        assertThat(records).singleElement().satisfies(r -> {
            assertThat(r.email()).isNull();
            assertThat(r.createdAt()).isNull();
        });
    }

    @Test
    void nullCellBecomesNull() {
        List<Object> row = Arrays.asList("C1", "A", null, null, "VN", "1990-01-01", "2024-01-01T10:00:00");

        List<CustomerRawRecord> records = service.ingest(List.of(HEADER, row), "f1", "n", "customers");

        assertThat(records.getFirst().email()).isNull();
    }

    @Test
    void wrongHeaderThrowsSchemaValidationException() {
        List<List<Object>> rows = List.of(List.of("wrong", "header"));

        assertThatThrownBy(() -> service.ingest(rows, "f1", "n", "customers"))
                .isInstanceOf(SchemaValidationException.class);
    }
}
