package com.madrassa.auth.repository;

import com.madrassa.auth.entity.BeneficiaryStructure;
import com.madrassa.common.enums.ValidationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BeneficiaryStructureRepository extends JpaRepository<BeneficiaryStructure, UUID> {

    Page<BeneficiaryStructure> findByValidationStatus(ValidationStatus status, Pageable pageable);
}
