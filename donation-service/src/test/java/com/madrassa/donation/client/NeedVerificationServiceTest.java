package com.madrassa.donation.client;

import com.madrassa.common.enums.NeedStatus;
import com.madrassa.donation.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NeedVerificationServiceTest {

    @Mock
    private NeedClient needClient;
    @InjectMocks
    private NeedVerificationService service;

    private NeedInfo info(NeedStatus status, UUID id) {
        return new NeedInfo(id, status, true, BigDecimal.TEN, BigDecimal.TEN, 3);
    }

    @Test
    void openAndPartiallyCoveredNeeds_areDonatable() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        when(needClient.getNeed(a)).thenReturn(info(NeedStatus.OPEN, a));
        when(needClient.getNeed(b)).thenReturn(info(NeedStatus.PARTIALLY_COVERED, b));
        assertEquals(NeedStatus.OPEN, service.requireDonatable(a).status());
        assertEquals(NeedStatus.PARTIALLY_COVERED, service.requireDonatable(b).status());
    }

    @Test
    void satisfiedClosedCancelledNeeds_areRejectedWithConflict() {
        for (NeedStatus status : new NeedStatus[]{NeedStatus.SATISFIED, NeedStatus.CLOSED, NeedStatus.CANCELLED}) {
            UUID id = UUID.randomUUID();
            when(needClient.getNeed(id)).thenReturn(info(status, id));
            ApiException ex = assertThrows(ApiException.class, () -> service.requireDonatable(id));
            assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        }
    }
}