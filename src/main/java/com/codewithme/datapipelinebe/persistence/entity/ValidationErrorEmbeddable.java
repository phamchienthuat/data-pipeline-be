package com.codewithme.datapipelinebe.persistence.entity;

import com.codewithme.datapipelinebe.ingestion.validation.ValidationError;
import com.codewithme.datapipelinebe.ingestion.validation.ValidationErrorCode;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ValidationErrorEmbeddable {

    private String field;

    @Enumerated(EnumType.STRING)
    private ValidationErrorCode code;

    private String message;

    public static ValidationErrorEmbeddable from(ValidationError error) {
        return new ValidationErrorEmbeddable(
                error.field(),
                error.code(),
                error.message()
        );
    }
}
