package com.madrassa.need.repository;

import com.madrassa.common.enums.NeedStatus;
import com.madrassa.common.enums.PriorityLevel;
import com.madrassa.need.entity.Need;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Filtrage multicritere dynamique (RF-07) : seuls les criteres renseignes sont appliques. */
public final class NeedSpecifications {

    private NeedSpecifications() {
    }

    public static Specification<Need> withFilters(UUID categoryId, String region, String province,
                                                  NeedStatus status, PriorityLevel priority,
                                                  Boolean acceptsFinancial, String keyword) {
        return withFilters(null, categoryId, region, province, status, priority, acceptsFinancial, keyword);
    }

    public static Specification<Need> withFilters(UUID structureId, UUID categoryId, String region, String province,
                                                  NeedStatus status, PriorityLevel priority,
                                                  Boolean acceptsFinancial, String keyword) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (structureId != null) {
                predicates.add(cb.equal(root.get("beneficiaryStructureId"), structureId));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (region != null && !region.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("region")), region.trim().toLowerCase()));
            }
            if (province != null && !province.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("province")), province.trim().toLowerCase()));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (acceptsFinancial != null) {
                predicates.add(cb.equal(root.get("acceptsFinancial"), acceptsFinancial));
            }
            if (keyword != null && !keyword.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("title")), "%" + keyword.trim().toLowerCase() + "%"));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
