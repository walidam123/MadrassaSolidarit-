package com.madrassa.need.repository;

import com.madrassa.need.entity.Need;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface NeedRepository extends JpaRepository<Need, UUID>, JpaSpecificationExecutor<Need> {

    /** Verrou pessimiste : serialise les mises a jour concurrentes de couverture (evenements Kafka). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Need n where n.id = :id")
    Optional<Need> findByIdForUpdate(@Param("id") UUID id);

    long countByCategoryId(UUID categoryId);
}
