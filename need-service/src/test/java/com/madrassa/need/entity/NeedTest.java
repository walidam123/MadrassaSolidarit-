package com.madrassa.need.entity;

import com.madrassa.common.enums.NeedStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NeedTest {

    private Need need;

    @BeforeEach
    void setUp() {
        need = new Need();
        need.setRequiredQuantity(10);
        need.setAcceptsFinancial(true);
        need.setTargetAmount(new BigDecimal("500"));
    }

    @Test
    void newNeed_isOpen() {
        need.updateCoverage();
        assertEquals(NeedStatus.OPEN, need.getStatus());
    }

    @Test
    void quantityAt100Percent_isSatisfied() {
        need.addCoveredQuantity(10);
        need.updateCoverage();
        assertEquals(NeedStatus.SATISFIED, need.getStatus());
        assertEquals(0, need.remainingQuantity());
    }

    @Test
    void amountAt100Percent_isSatisfied() {
        need.addCollectedAmount(new BigDecimal("500"));
        need.updateCoverage();
        assertEquals(NeedStatus.SATISFIED, need.getStatus());
        assertEquals(0, need.remainingAmount().signum());
    }

    @Test
    void partialCoverage_isPartiallyCovered() {
        need.addCoveredQuantity(3);
        need.updateCoverage();
        assertEquals(NeedStatus.PARTIALLY_COVERED, need.getStatus());
    }

    @Test
    void cancelledNeed_isNotReopenedByCoverage() {
        need.cancel();
        need.addCoveredQuantity(10);
        need.updateCoverage();
        assertEquals(NeedStatus.CANCELLED, need.getStatus());
    }

    @Test
    void nonFinancialNeed_hasNoRemainingAmount() {
        need.setAcceptsFinancial(false);
        assertNull(need.remainingAmount());
    }
}
