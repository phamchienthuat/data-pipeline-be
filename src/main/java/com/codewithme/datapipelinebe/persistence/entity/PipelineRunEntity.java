package com.codewithme.datapipelinebe.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "pipeline_run")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PipelineRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String sourceFileId;

    @Column(nullable = false)
    private String sourceFileName;

    @Column(nullable = false)
    private String sheetName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PipelineRunStatus status;

    private Integer totalRecords;
    private Integer successRecords;
    private Integer rejectedRecords;

    @Column(nullable = false)
    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private String errorCode;

    @Column(columnDefinition = "text")
    private String errorMessage;
}
