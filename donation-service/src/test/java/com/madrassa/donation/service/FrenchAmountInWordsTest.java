package com.madrassa.donation.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FrenchAmountInWordsTest {

    @Test
    void formatsEurosUsdAndMadCorrectly() {
        assertEquals("Vingt-cinq euros",
                FrenchAmountInWords.format(new BigDecimal("25.00"), "EUR"));
        assertEquals("Vingt-cinq euros et cinquante centimes",
                FrenchAmountInWords.format(new BigDecimal("25.50"), "EUR"));
        assertEquals("Un dollar américain et un cent",
                FrenchAmountInWords.format(new BigDecimal("1.01"), "USD"));
        assertEquals("Quatre-vingts euros",
                FrenchAmountInWords.format(new BigDecimal("80"), "EUR"));
        assertEquals("Deux cents dirhams marocains",
                FrenchAmountInWords.format(new BigDecimal("200"), "MAD"));
        assertEquals("Mille deux cent soixante et onze euros et quatre-vingt-quinze centimes",
                FrenchAmountInWords.format(new BigDecimal("1271.95"), "EUR"));
    }
}
