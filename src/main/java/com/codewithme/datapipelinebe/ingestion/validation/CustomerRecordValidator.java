package com.codewithme.datapipelinebe.ingestion.validation;

import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class CustomerRecordValidator {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^\\+?\\d{8,15}$");

    private static final Set<String> VALID_COUNTRY_CODES =
            new HashSet<>(Arrays.asList(Locale.getISOCountries()));

    public ValidationResult validate(CustomerRawRecord record) {

        List<ValidationError> errors = new ArrayList<>();

        validateCustomerId(record.customerId(), errors);
        validateFullName(record.fullName(), errors);
        validateEmail(record.email(), errors);
        validatePhone(record.phone(), errors);
        validateCountry(record.country(), errors);
        validateDateOfBirth(record.dateOfBirth(), errors);
        validateCreatedAt(record.createdAt(), errors);

        return errors.isEmpty()
                ? ValidationResult.success()
                : ValidationResult.failure(errors);
    }

    private void validateCustomerId(String value, List<ValidationError> errors) {
        if (isBlank(value)) {
            errors.add(new ValidationError("customer_id", ValidationErrorCode.REQUIRED, "is required"));
        }
    }

    private void validateFullName(String value, List<ValidationError> errors) {
        if (isBlank(value)) {
            errors.add(new ValidationError("full_name", ValidationErrorCode.REQUIRED, "is required"));
        }
    }

    private void validateEmail(String value, List<ValidationError> errors) {
        if (isBlank(value)) {
            errors.add(new ValidationError("email", ValidationErrorCode.REQUIRED, "is required"));
            return;
        }

        if (!EMAIL_PATTERN.matcher(value.trim()).matches()) {
            errors.add(new ValidationError("email", ValidationErrorCode.INVALID_FORMAT, "has invalid format"));
        }
    }

    private void validatePhone(String value, List<ValidationError> errors) {
        if (isBlank(value)) {
            return;
        }

        if (!PHONE_PATTERN.matcher(value.trim()).matches()) {
            errors.add(new ValidationError("phone", ValidationErrorCode.INVALID_FORMAT, "has invalid format"));
        }
    }

    private void validateCountry(String value, List<ValidationError> errors) {
        if (isBlank(value)) {
            errors.add(new ValidationError("country", ValidationErrorCode.REQUIRED, "is required"));
            return;
        }

        if (!VALID_COUNTRY_CODES.contains(value.trim().toUpperCase())) {
            errors.add(new ValidationError("country", ValidationErrorCode.INVALID_VALUE, "is not a valid country code"));
        }
    }

    private void validateDateOfBirth(String value, List<ValidationError> errors) {
        if (isBlank(value)) {
            errors.add(new ValidationError("date_of_birth", ValidationErrorCode.REQUIRED, "is required"));
            return;
        }

        LocalDate dateOfBirth;
        try {
            dateOfBirth = LocalDate.parse(value.trim(), DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException e) {
            errors.add(new ValidationError("date_of_birth", ValidationErrorCode.INVALID_FORMAT, "must be in yyyy-MM-dd format"));
            return;
        }

        if (dateOfBirth.isAfter(LocalDate.now())) {
            errors.add(new ValidationError("date_of_birth", ValidationErrorCode.FUTURE_DATE, "must not be in the future"));
        }
    }

    private void validateCreatedAt(String value, List<ValidationError> errors) {
        if (isBlank(value)) {
            errors.add(new ValidationError("created_at", ValidationErrorCode.REQUIRED, "is required"));
            return;
        }

        try {
            DateTimeFormatter.ISO_LOCAL_DATE_TIME.parse(value.trim());
        } catch (DateTimeParseException e) {
            errors.add(new ValidationError("created_at", ValidationErrorCode.INVALID_FORMAT, "must be a valid ISO datetime"));
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
