package com.madrassa.donation.repository;

import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.donation.entity.MaterialDonation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MaterialDonationRepository extends JpaRepository<MaterialDonation, UUID> {

    List<MaterialDonation> findByDonorIdOrderByCreatedAtDesc(UUID donorId);

    Page<MaterialDonation> findByDonorId(UUID donorId, Pageable pageable);

    Page<MaterialDonation> findByStatus(MaterialDonationStatus status, Pageable pageable);
}
