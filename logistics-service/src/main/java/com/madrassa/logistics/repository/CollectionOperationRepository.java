package com.madrassa.logistics.repository;

import com.madrassa.common.enums.CollectionStatus;
import com.madrassa.logistics.entity.CollectionOperation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CollectionOperationRepository extends JpaRepository<CollectionOperation, UUID> {

    Page<CollectionOperation> findByStatus(CollectionStatus status, Pageable pageable);
}
