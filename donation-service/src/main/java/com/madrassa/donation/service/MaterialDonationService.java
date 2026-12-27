package com.madrassa.donation.service;

import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.common.event.MaterialDonationUpdatedEvent;
import com.madrassa.donation.client.NeedVerificationService;
import com.madrassa.donation.dto.MaterialDonationRequest;
import com.madrassa.donation.dto.MaterialDonationResponse;
import com.madrassa.donation.entity.MaterialDonation;
import com.madrassa.donation.exception.ApiException;
import com.madrassa.donation.messaging.MaterialEventPublisher;
import com.madrassa.donation.repository.MaterialDonationRepository;
import com.madrassa.donation.security.AuthenticatedUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class MaterialDonationService {

    private final MaterialDonationRepository repository;
    private final NeedVerificationService needVerification;
    private final MaterialEventPublisher eventPublisher;

    public MaterialDonationService(MaterialDonationRepository repository,
                                   NeedVerificationService needVerification,
                                   MaterialEventPublisher eventPublisher) {
        this.repository = repository;
        this.needVerification = needVerification;
        this.eventPublisher = eventPublisher;
    }

    /** RF-11/RF-12 : proposition de don, liee a un besoin (verifie via Feign) ou don libre. */
    @Transactional
    public MaterialDonationResponse propose(AuthenticatedUser donor, MaterialDonationRequest req) {
        if (req.needId() != null) {
            needVerification.requireDonatable(req.needId());
        }
        MaterialDonation donation = new MaterialDonation();
        donation.setDonorId(donor.userId());
        donation.setNeedId(req.needId());
        donation.setCategoryId(req.categoryId());
        donation.setDescription(req.description().trim());
        donation.setCondition(req.condition());
        donation.setProposedQuantity(req.proposedQuantity());
        donation.setPickupCity(req.pickupCity().trim());
        donation.setNotes(req.notes());
        donation.setStatus(MaterialDonationStatus.PROPOSED);
        MaterialDonation saved = repository.save(donation);
        emitUpdated(saved, null, donor.userId());
        return MaterialDonationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<MaterialDonationResponse> listMine(UUID donorId) {
        return repository.findByDonorIdOrderByCreatedAtDesc(donorId)
                .stream().map(MaterialDonationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Page<MaterialDonationResponse> listAll(MaterialDonationStatus status, Pageable pageable) {
        Page<MaterialDonation> page = status == null
                ? repository.findAll(pageable)
                : repository.findByStatus(status, pageable);
        return page.map(MaterialDonationResponse::from);
    }

    /** CU-19 / RG-02 : accepte une proposition (acceptedQuantity <= proposedQuantity) et publie donation.material.updated. */
    @Transactional
    public MaterialDonationResponse accept(UUID id, Integer acceptedQuantity, UUID actorId) {
        MaterialDonation donation = find(id);
        if (donation.getStatus() != MaterialDonationStatus.PROPOSED) {
            throw ApiException.conflict("Seul un don PROPOSED peut etre accepte (statut " + donation.getStatus() + ")");
        }
        MaterialDonationStatus old = donation.getStatus();
        try {
            donation.accept(acceptedQuantity);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest(e.getMessage());
        }
        MaterialDonation saved = repository.save(donation);
        emitUpdated(saved, old, actorId);
        return MaterialDonationResponse.from(saved);
    }

    /** CU-19 : refuse une proposition de don materiel. */
    @Transactional
    public MaterialDonationResponse reject(UUID id, UUID actorId) {
        MaterialDonation donation = find(id);
        if (donation.getStatus() != MaterialDonationStatus.PROPOSED) {
            throw ApiException.conflict("Seul un don PROPOSED peut etre refuse (statut " + donation.getStatus() + ")");
        }
        MaterialDonationStatus old = donation.getStatus();
        donation.reject();
        MaterialDonation saved = repository.save(donation);
        emitUpdated(saved, old, actorId);
        return MaterialDonationResponse.from(saved);
    }

    /** CU-20 : appele par logistics-service lors de la planification d'une collecte (ACCEPTED -> IN_COLLECTION). */
    @Transactional
    public MaterialDonationResponse markInCollection(UUID id, UUID actorId) {
        MaterialDonation donation = find(id);
        if (donation.getStatus() == MaterialDonationStatus.IN_COLLECTION) {
            return MaterialDonationResponse.from(donation);
        }
        if (donation.getStatus() != MaterialDonationStatus.ACCEPTED) {
            throw ApiException.conflict("Le don doit etre ACCEPTED pour passer en collecte (statut " + donation.getStatus() + ")");
        }
        MaterialDonationStatus old = donation.getStatus();
        donation.setStatus(MaterialDonationStatus.IN_COLLECTION);
        MaterialDonation saved = repository.save(donation);
        emitUpdated(saved, old, actorId);
        return MaterialDonationResponse.from(saved);
    }

    /** Consommateur Kafka de logistics.delivery.confirmed : passe le don materiel a DISTRIBUTED. */
    @Transactional
    public void onDeliveryConfirmed(DeliveryConfirmedEvent event) {
        if (event.donationId() == null) {
            return;
        }
        repository.findById(event.donationId()).ifPresent(donation -> {
            if (donation.getStatus() == MaterialDonationStatus.DISTRIBUTED) {
                return;
            }
            MaterialDonationStatus old = donation.getStatus();
            donation.setStatus(MaterialDonationStatus.DISTRIBUTED);
            MaterialDonation saved = repository.save(donation);
            emitUpdated(saved, old, event.confirmedByUserId());
        });
    }

    private MaterialDonation find(UUID id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Don materiel introuvable"));
    }

    private void emitUpdated(MaterialDonation d, MaterialDonationStatus oldStatus, UUID actorId) {
        if (eventPublisher == null || d.getId() == null) {
            return;
        }
        eventPublisher.publishAfterCommit(new MaterialDonationUpdatedEvent(
                UUID.randomUUID(), d.getId(), d.getDonorId(), d.getNeedId(), d.getCategoryId(),
                d.getProposedQuantity(), d.getAcceptedQuantity(), oldStatus, d.getStatus(),
                actorId, LocalDateTime.now()));
    }
}
