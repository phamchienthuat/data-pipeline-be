package com.codewithme.datapipelinebe.persistence.entity;

import com.codewithme.datapipelinebe.ingestion.validation.RejectedRecord;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "rejected_record")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RejectedRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String externalCustomerId;
    private String fullName;
    private String email;
    private String phone;
    private String country;
    private String dateOfBirth;
    private String createdAt;

    private Integer rowNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pipeline_run_id", nullable = false)
    private PipelineRunEntity pipelineRun;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "rejected_record_error",
            joinColumns = @JoinColumn(name = "rejected_record_id")
    )
    private List<ValidationErrorEmbeddable> errors = new ArrayList<>();

    public static RejectedRecordEntity from(RejectedRecord rejected, PipelineRunEntity pipelineRun) {

        var raw = rejected.record();

        RejectedRecordEntity entity = new RejectedRecordEntity();

        entity.setExternalCustomerId(raw.customerId());
        entity.setFullName(raw.fullName());
        entity.setEmail(raw.email());
        entity.setPhone(raw.phone());
        entity.setCountry(raw.country());
        entity.setDateOfBirth(raw.dateOfBirth());
        entity.setCreatedAt(raw.createdAt());
        entity.setRowNumber(raw.source().rowNumber());
        entity.setPipelineRun(pipelineRun);
        entity.setErrors(
                rejected.errors().stream()
                        .map(ValidationErrorEmbeddable::from)
                        .toList()
        );

        return entity;
    }
}
