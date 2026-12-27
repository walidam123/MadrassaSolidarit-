package com.madrassa.logistics.repository;

import com.madrassa.logistics.entity.Distribution;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface DistributionRepository extends JpaRepository<Distribution, UUID> {

    Page<Distribution> findByBeneficiaryStructureId(UUID beneficiaryStructureId, Pageable pageable);
}
