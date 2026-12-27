package com.madrassa.donation.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.madrassa.donation.paypal.PayPalCapture;
import com.madrassa.donation.paypal.PayPalClient;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayPalClientParsingTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void parseCapture_extractsCaptureDetails() throws Exception {
        String json = """
                {"id":"ORDER1","status":"COMPLETED","purchase_units":[{"payments":{"captures":[
                  {"id":"CAP1","status":"COMPLETED","amount":{"currency_code":"EUR","value":"20.00"}}]}}]}""";
        PayPalCapture c = PayPalClient.parseCapture(mapper.readTree(json));
        assertEquals("CAP1", c.captureId());
        assertEquals(new BigDecimal("20.00"), c.amount());
        assertEquals("EUR", c.currency());
        assertTrue(c.completed());
    }

    @Test
    void parseCapture_pendingCapture_isNotCompleted() throws Exception {
        String json = """
                {"status":"COMPLETED","purchase_units":[{"payments":{"captures":[
                  {"id":"CAP2","status":"PENDING","amount":{"currency_code":"USD","value":"5.00"}}]}}]}""";
        assertFalse(PayPalClient.parseCapture(mapper.readTree(json)).completed());
    }

    @Test
    void parseCapture_withoutCaptures_isNotCompleted() throws Exception {
        PayPalCapture c = PayPalClient.parseCapture(mapper.readTree("{\"status\":\"PAYER_ACTION_REQUIRED\"}"));
        assertFalse(c.completed());
    }
}