package com.codewithme.datapipelinebe.ingestion.validation;

import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;
import com.codewithme.datapipelinebe.ingestion.raw.SourceMetadata;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerRecordValidatorTest {

    private static final SourceMetadata SOURCE = new SourceMetadata("f1", "customers_2026_01_01", "customers", 2);

    private final CustomerRecordValidator validator = new CustomerRecordValidator();

    private CustomerRawRecord record(String customerId, String fullName, String email, String phone,
                                     String country, String dob, String createdAt) {
        return new CustomerRawRecord(SOURCE, customerId, fullName, email, phone, country, dob, createdAt);
    }

    private CustomerRawRecord valid() {
        return record("C1", "Nguyen Van A", "a@example.com", "+84912345678", "VN", "1990-01-01", "2024-01-01T10:00:00");
    }

    @Test
    void validRecordPasses() {
        ValidationResult result = validator.validate(valid());

        assertThat(result.valid()).isTrue();
        assertThat(result.errors()).isEmpty();
    }

    @Test
    void phoneIsOptional() {
        ValidationResult result = validator.validate(
                record("C1", "A", "a@example.com", null, "VN", "1990-01-01", "2024-01-01T10:00:00"));

        assertThat(result.valid()).isTrue();
    }

    @Test
    void blankRequiredFieldsAreRejectedWithRequired() {
        ValidationResult result = validator.validate(record(" ", "", null, null, " ", "", null));

        assertThat(result.valid()).isFalse();
        assertThat(result.errors())
                .extracting(ValidationError::field, ValidationError::code)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("customer_id", ValidationErrorCode.REQUIRED),
                        org.assertj.core.groups.Tuple.tuple("full_name", ValidationErrorCode.REQUIRED),
                        org.assertj.core.groups.Tuple.tuple("email", ValidationErrorCode.REQUIRED),
                        org.assertj.core.groups.Tuple.tuple("country", ValidationErrorCode.REQUIRED),
                        org.assertj.core.groups.Tuple.tuple("date_of_birth", ValidationErrorCode.REQUIRED),
                        org.assertj.core.groups.Tuple.tuple("created_at", ValidationErrorCode.REQUIRED));
    }

    @Test
    void invalidEmailIsRejected() {
        ValidationResult result = validator.validate(
                record("C1", "A", "not-an-email", null, "VN", "1990-01-01", "2024-01-01T10:00:00"));

        assertThat(result.errors()).singleElement().satisfies(e -> {
            assertThat(e.field()).isEqualTo("email");
            assertThat(e.code()).isEqualTo(ValidationErrorCode.INVALID_FORMAT);
        });
    }

    @Test
    void invalidPhoneIsRejected() {
        ValidationResult result = validator.validate(
                record("C1", "A", "a@example.com", "12ab", "VN", "1990-01-01", "2024-01-01T10:00:00"));

        assertThat(result.errors()).singleElement().satisfies(e -> {
            assertThat(e.field()).isEqualTo("phone");
            assertThat(e.code()).isEqualTo(ValidationErrorCode.INVALID_FORMAT);
        });
    }

    @Test
    void unknownCountryIsRejectedAndLowercaseAccepted() {
        ValidationResult bad = validator.validate(
                record("C1", "A", "a@example.com", null, "ZZ", "1990-01-01", "2024-01-01T10:00:00"));
        ValidationResult lower = validator.validate(
                record("C1", "A", "a@example.com", null, "vn", "1990-01-01", "2024-01-01T10:00:00"));

        assertThat(bad.errors()).singleElement().satisfies(e -> {
            assertThat(e.field()).isEqualTo("country");
            assertThat(e.code()).isEqualTo(ValidationErrorCode.INVALID_VALUE);
        });
        assertThat(lower.valid()).isTrue();
    }

    @Test
    void dateOfBirthWithWrongFormatOrInFutureIsRejected() {
        ValidationResult wrongFormat = validator.validate(
                record("C1", "A", "a@example.com", null, "VN", "01/01/1990", "2024-01-01T10:00:00"));
        ValidationResult future = validator.validate(
                record("C1", "A", "a@example.com", null, "VN",
                        LocalDate.now().plusDays(1).toString(), "2024-01-01T10:00:00"));

        assertThat(wrongFormat.errors()).singleElement()
                .extracting(ValidationError::code).isEqualTo(ValidationErrorCode.INVALID_FORMAT);
        assertThat(future.errors()).singleElement()
                .extracting(ValidationError::code).isEqualTo(ValidationErrorCode.FUTURE_DATE);
    }

    @Test
    void createdAtMustBeIsoDateTime() {
        ValidationResult result = validator.validate(
                record("C1", "A", "a@example.com", null, "VN", "1990-01-01", "2024-01-01"));

        assertThat(result.errors()).singleElement().satisfies(e -> {
            assertThat(e.field()).isEqualTo("created_at");
            assertThat(e.code()).isEqualTo(ValidationErrorCode.INVALID_FORMAT);
        });
    }
}
