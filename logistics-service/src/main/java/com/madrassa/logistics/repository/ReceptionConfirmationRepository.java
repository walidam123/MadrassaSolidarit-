package com.madrassa.logistics.repository;

import com.madrassa.logistics.entity.ReceptionConfirmation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReceptionConfirmationRepository extends JpaRepository<ReceptionConfirmation, UUID> {

    Optional<ReceptionConfirmation> findByDistributionId(UUID distributionId);

    boolean existsByDistributionId(UUID distributionId);
}
