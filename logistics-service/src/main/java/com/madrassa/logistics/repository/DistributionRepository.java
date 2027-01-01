package com.madrassa.logistics.repository;

import com.madrassa.logistics.entity.Distribution;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface DistributionRepository extends JpaRepository<Distribution, UUID> {

    Page<Distribution> findByBeneficiaryStructureId(UUID beneficiaryStructureId, Pageable pageable);

    @Query("select coalesce(sum(d.allocatedQuantity), 0) from Distribution d where d.donationId = :donationId")
    int sumAllocatedByDonationId(@Param("donationId") UUID donationId);

    @Query("select count(d) from Distribution d where d.donationId = :donationId and d.receptionConfirmation is null")
    long countUnconfirmedByDonationId(@Param("donationId") UUID donationId);
}
