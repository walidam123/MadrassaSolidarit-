package com.madrassa.analytics.repository;

import com.madrassa.analytics.entity.DailyMetricSnapshot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailyMetricSnapshotRepository extends JpaRepository<DailyMetricSnapshot, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from DailyMetricSnapshot s where s.snapshotDate = :date and s.region = :region and s.categoryName = :category")
    Optional<DailyMetricSnapshot> findForUpdate(@Param("date") LocalDate date,
                                                @Param("region") String region,
                                                @Param("category") String category);

    List<DailyMetricSnapshot> findTop30ByOrderBySnapshotDateAsc();

    List<DailyMetricSnapshot> findAllByOrderBySnapshotDateDesc();

    @Query("select coalesce(sum(s.totalPaypalAmount), 0) from DailyMetricSnapshot s")
    BigDecimal sumTotalPaypalAmount();

    @Query("select coalesce(sum(s.totalMaterialUnits), 0) from DailyMetricSnapshot s")
    long sumTotalMaterialUnits();
}
