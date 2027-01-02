package com.madrassa.logistics.repository;

import com.madrassa.common.enums.CollectionStatus;
import com.madrassa.logistics.entity.CollectionOperation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CollectionOperationRepository extends JpaRepository<CollectionOperation, UUID> {

    Page<CollectionOperation> findByStatus(CollectionStatus status, Pageable pageable);

    @Query("""
            select count(c) > 0 from CollectionOperation c
            join c.donationIds d
            where d = :donationId and c.status <> com.madrassa.common.enums.CollectionStatus.CANCELLED
            """)
    boolean existsActiveCollectionForDonation(@Param("donationId") UUID donationId);

    @Query("""
            select distinct c from CollectionOperation c
            join c.donationIds d
            where d in :donationIds and c.status <> com.madrassa.common.enums.CollectionStatus.CANCELLED
            order by c.scheduledDate desc
            """)
    List<CollectionOperation> findActiveByDonationIds(@Param("donationIds") Collection<UUID> donationIds);
}
