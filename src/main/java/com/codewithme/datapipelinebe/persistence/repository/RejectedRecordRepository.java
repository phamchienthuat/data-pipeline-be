package com.codewithme.datapipelinebe.persistence.repository;

import com.codewithme.datapipelinebe.persistence.entity.RejectedRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RejectedRecordRepository extends JpaRepository<RejectedRecordEntity, Long> {

    List<RejectedRecordEntity> findByPipelineRunId(Long pipelineRunId);
}
