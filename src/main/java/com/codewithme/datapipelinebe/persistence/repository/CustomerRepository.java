package com.codewithme.datapipelinebe.persistence.repository;

import com.codewithme.datapipelinebe.persistence.entity.CustomerEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<CustomerEntity, Long> {
}
