package com.madrassa.donation.repository;

import com.madrassa.donation.entity.PayPalDonation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PayPalDonationRepository extends JpaRepository<PayPalDonation, UUID> {

    Optional<PayPalDonation> findByPaypalOrderId(String paypalOrderId);

    Optional<PayPalDonation> findByPaypalCaptureId(String paypalCaptureId);

    java.util.List<PayPalDonation> findByDonorIdOrderByCreatedAtDesc(UUID donorId);

    /** Verrou pessimiste : serialise capture serveur et webhook sur la meme commande (idempotence). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from PayPalDonation d where d.paypalOrderId = :orderId")
    Optional<PayPalDonation> findByPaypalOrderIdForUpdate(@Param("orderId") String orderId);
}