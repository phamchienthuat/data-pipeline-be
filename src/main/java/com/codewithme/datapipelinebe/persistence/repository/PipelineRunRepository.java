package com.codewithme.datapipelinebe.persistence.repository;

import com.codewithme.datapipelinebe.persistence.entity.PipelineRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PipelineRunRepository extends JpaRepository<PipelineRunEntity, Long> {

    List<PipelineRunEntity> findAllByOrderByStartedAtDesc();
}
