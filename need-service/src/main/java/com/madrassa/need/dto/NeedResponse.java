package com.madrassa.need.dto;

import com.madrassa.common.enums.NeedStatus;
import com.madrassa.common.enums.PriorityLevel;
import com.madrassa.need.entity.Need;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record NeedResponse(
        UUID id,
        UUID beneficiaryStructureId,
        String beneficiaryStructureName,
        UUID categoryId,
        String categoryName,
        String title,
        String description,
        Integer requiredQuantity,
        Integer coveredQuantity,
        Integer remainingQuantity,
        boolean acceptsFinancial,
        BigDecimal targetAmount,
        BigDecimal collectedAmount,
        BigDecimal remainingAmount,
        String region,
        String province,
        String city,
        PriorityLevel priority,
        NeedStatus status,
        LocalDateTime createdAt) {

    public static NeedResponse from(Need n) {
        return new NeedResponse(n.getId(), n.getBeneficiaryStructureId(), n.getBeneficiaryStructureName(),
                n.getCategory().getId(), n.getCategory().getName(), n.getTitle(), n.getDescription(),
                n.getRequiredQuantity(), n.getCoveredQuantity(), n.remainingQuantity(), n.isAcceptsFinancial(),
                n.getTargetAmount(), n.getCollectedAmount(), n.remainingAmount(), n.getRegion(), n.getProvince(),
                n.getCity(), n.getPriority(), n.getStatus(), n.getCreatedAt());
    }
}
