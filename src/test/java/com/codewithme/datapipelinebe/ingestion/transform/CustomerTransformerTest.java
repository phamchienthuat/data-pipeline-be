package com.codewithme.datapipelinebe.ingestion.transform;

import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;
import com.codewithme.datapipelinebe.ingestion.raw.SourceMetadata;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerTransformerTest {

    private static final SourceMetadata SOURCE = new SourceMetadata("f1", "n", "customers", 2);

    private final CustomerTransformer transformer = new CustomerTransformer();

    @Test
    void trimsUppercasesCountryAndParsesDates() {
        CustomerRawRecord raw = new CustomerRawRecord(SOURCE,
                " C1 ", " Nguyen Van A ", " a@example.com ", " +84912345678 ", " vn ",
                " 1990-01-01 ", " 2024-01-01T10:30:00 ");

        ValidCustomer customer = transformer.transform(raw);

        assertThat(customer.source()).isEqualTo(SOURCE);
        assertThat(customer.customerId()).isEqualTo("C1");
        assertThat(customer.fullName()).isEqualTo("Nguyen Van A");
        assertThat(customer.email()).isEqualTo("a@example.com");
        assertThat(customer.phone()).isEqualTo("+84912345678");
        assertThat(customer.country()).isEqualTo("VN");
        assertThat(customer.dateOfBirth()).isEqualTo(LocalDate.of(1990, 1, 1));
        assertThat(customer.createdAt()).isEqualTo(LocalDateTime.of(2024, 1, 1, 10, 30));
    }

    @Test
    void blankOrNullPhoneBecomesNull() {
        CustomerRawRecord blank = new CustomerRawRecord(SOURCE,
                "C1", "A", "a@example.com", "   ", "VN", "1990-01-01", "2024-01-01T10:00:00");
        CustomerRawRecord nul = new CustomerRawRecord(SOURCE,
                "C1", "A", "a@example.com", null, "VN", "1990-01-01", "2024-01-01T10:00:00");

        assertThat(transformer.transform(blank).phone()).isNull();
        assertThat(transformer.transform(nul).phone()).isNull();
    }
}
