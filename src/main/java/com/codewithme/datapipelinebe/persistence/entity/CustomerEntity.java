package com.codewithme.datapipelinebe.persistence.entity;

import com.codewithme.datapipelinebe.ingestion.transform.ValidCustomer;
import jakarta.persistence.Column;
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

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "customer")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CustomerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String externalCustomerId;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false)
    private String email;

    private String phone;

    @Column(nullable = false)
    private String country;

    @Column(nullable = false)
    private LocalDate dateOfBirth;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private Integer rowNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pipeline_run_id", nullable = false)
    private PipelineRunEntity pipelineRun;

    public static CustomerEntity from(ValidCustomer valid, PipelineRunEntity pipelineRun) {

        CustomerEntity entity = new CustomerEntity();

        entity.setExternalCustomerId(valid.customerId());
        entity.setFullName(valid.fullName());
        entity.setEmail(valid.email());
        entity.setPhone(valid.phone());
        entity.setCountry(valid.country());
        entity.setDateOfBirth(valid.dateOfBirth());
        entity.setCreatedAt(valid.createdAt());
        entity.setRowNumber(valid.source().rowNumber());
        entity.setPipelineRun(pipelineRun);

        return entity;
    }
}
