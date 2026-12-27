package com.madrassa.donation.client;

import com.madrassa.common.enums.NeedStatus;
import com.madrassa.donation.exception.ApiException;
import org.springframework.stereotype.Service;

import java.util.UUID;

/** Verification synchrone (bloquante) : le besoin existe et est OPEN ou PARTIALLY_COVERED (CdCT). */
@Service
public class NeedVerificationService {

    private final NeedClient needClient;

    public NeedVerificationService(NeedClient needClient) {
        this.needClient = needClient;
    }

    public NeedInfo requireDonatable(UUID needId) {
        NeedInfo need = needClient.getNeed(needId);
        if (need.status() != NeedStatus.OPEN && need.status() != NeedStatus.PARTIALLY_COVERED) {
            throw ApiException.conflict("Le besoin n'accepte plus de dons (statut " + need.status() + ")");
        }
        return need;
    }
}