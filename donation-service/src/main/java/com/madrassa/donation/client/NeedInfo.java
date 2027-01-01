package com.madrassa.donation.client;

import com.madrassa.common.enums.NeedStatus;

import java.math.BigDecimal;
import java.util.UUID;

/** Vue minimale d'un besoin renvoyee par need-service (GET /api/needs/{id}). */
public record NeedInfo(
        UUID id,
        NeedStatus status,
        boolean acceptsFinancial,
        BigDecimal targetAmount,
        BigDecimal remainingAmount,
        Integer remainingQuantity,
        String title,
        String beneficiaryStructureName,
        UUID categoryId) {

    public NeedInfo(UUID id, NeedStatus status, boolean acceptsFinancial,
                    BigDecimal targetAmount, BigDecimal remainingAmount, Integer remainingQuantity) {
        this(id, status, acceptsFinancial, targetAmount, remainingAmount, remainingQuantity, null, null, null);
    }

    public NeedInfo(UUID id, NeedStatus status, boolean acceptsFinancial,
                    BigDecimal targetAmount, BigDecimal remainingAmount, Integer remainingQuantity,
                    String title, String beneficiaryStructureName) {
        this(id, status, acceptsFinancial, targetAmount, remainingAmount, remainingQuantity,
                title, beneficiaryStructureName, null);
    }
}
