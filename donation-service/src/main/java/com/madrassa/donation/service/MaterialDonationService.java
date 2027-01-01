package com.madrassa.donation.service;

import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.common.event.MaterialDonationUpdatedEvent;
import com.madrassa.donation.client.NeedInfo;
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

    /**
     * RF-11/RF-12 : proposition de don, liee a un besoin (verifie via Feign, categorie heritee du besoin)
     * ou don libre (categorie obligatoire).
     */
    @Transactional
    public MaterialDonationResponse propose(AuthenticatedUser donor, MaterialDonationRequest req) {
        UUID resolvedCategoryId = req.categoryId();
        if (req.needId() != null) {
            NeedInfo need = needVerification.requireDonatable(req.needId());
            if (need != null && need.categoryId() != null) {
                resolvedCategoryId = need.categoryId();
            }
        }
        if (resolvedCategoryId == null) {
            throw ApiException.badRequest("Veuillez sélectionner une catégorie pour un don libre.");
        }

        MaterialDonation donation = new MaterialDonation();
        donation.setDonorId(donor.userId());
        donation.setNeedId(req.needId());
        donation.setCategoryId(resolvedCategoryId);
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
    public MaterialDonationResponse getById(UUID id) {
        return MaterialDonationResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public Page<MaterialDonationResponse> listMine(UUID donorId, Pageable pageable) {
        return repository.findByDonorId(donorId, pageable).map(MaterialDonationResponse::from);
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
            throw ApiException.conflict("Seule une proposition en attente peut être acceptée.");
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
            throw ApiException.conflict("Seule une proposition en attente peut être refusée.");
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
            throw ApiException.conflict("Le don doit être accepté avant d'être inclus dans une collecte.");
        }
        MaterialDonationStatus old = donation.getStatus();
        donation.setStatus(MaterialDonationStatus.IN_COLLECTION);
        MaterialDonation saved = repository.save(donation);
        emitUpdated(saved, old, actorId);
        return MaterialDonationResponse.from(saved);
    }

    /** Appele par logistics-service lorsque la collecte est terminee (IN_COLLECTION -> COLLECTED). */
    @Transactional
    public MaterialDonationResponse markCollected(UUID id, UUID actorId) {
        MaterialDonation donation = find(id);
        if (donation.getStatus() == MaterialDonationStatus.COLLECTED) {
            return MaterialDonationResponse.from(donation);
        }
        if (donation.getStatus() != MaterialDonationStatus.IN_COLLECTION) {
            throw ApiException.conflict("Ce don n'est pas en cours de collecte.");
        }
        MaterialDonationStatus old = donation.getStatus();
        donation.setStatus(MaterialDonationStatus.COLLECTED);
        MaterialDonation saved = repository.save(donation);
        emitUpdated(saved, old, actorId);
        return MaterialDonationResponse.from(saved);
    }

    /** Appele par logistics-service lorsque la collecte est annulee (IN_COLLECTION -> ACCEPTED). */
    @Transactional
    public MaterialDonationResponse releaseFromCollection(UUID id, UUID actorId) {
        MaterialDonation donation = find(id);
        if (donation.getStatus() == MaterialDonationStatus.ACCEPTED) {
            return MaterialDonationResponse.from(donation);
        }
        if (donation.getStatus() != MaterialDonationStatus.IN_COLLECTION) {
            throw ApiException.conflict("Impossible de libérer ce don : il n'est pas en collecte.");
        }
        MaterialDonationStatus old = donation.getStatus();
        donation.setStatus(MaterialDonationStatus.ACCEPTED);
        MaterialDonation saved = repository.save(donation);
        emitUpdated(saved, old, actorId);
        return MaterialDonationResponse.from(saved);
    }

    /** Appele par logistics-service lors d'une affectation : deduit la quantite du stock disponible. */
    @Transactional
    public MaterialDonationResponse allocate(UUID id, int quantity) {
        MaterialDonation donation = find(id);
        try {
            donation.allocate(quantity);
        } catch (IllegalStateException e) {
            throw ApiException.conflict(e.getMessage());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest(e.getMessage());
        }
        return MaterialDonationResponse.from(repository.save(donation));
    }

    /** Compensation Saga : restitue au stock disponible une quantite si la distribution echoue. */
    @Transactional
    public MaterialDonationResponse deallocate(UUID id, int quantity) {
        MaterialDonation donation = find(id);
        donation.deallocate(quantity);
        return MaterialDonationResponse.from(repository.save(donation));
    }

    /** Passe le don a DISTRIBUTED une fois tout le stock alloue et confirme en reception. */
    @Transactional
    public MaterialDonationResponse markDistributed(UUID id, UUID actorId) {
        MaterialDonation donation = find(id);
        if (donation.getStatus() == MaterialDonationStatus.DISTRIBUTED) {
            return MaterialDonationResponse.from(donation);
        }
        MaterialDonationStatus old = donation.getStatus();
        donation.setStatus(MaterialDonationStatus.DISTRIBUTED);
        MaterialDonation saved = repository.save(donation);
        emitUpdated(saved, old, actorId);
        return MaterialDonationResponse.from(saved);
    }

    /** Consommateur Kafka de logistics.delivery.confirmed : suit la quantite livree et passe a DISTRIBUTED si complet. */
    @Transactional
    public void onDeliveryConfirmed(DeliveryConfirmedEvent event) {
        if (event.donationId() == null) {
            return;
        }
        repository.findById(event.donationId()).ifPresent(donation -> {
            if (donation.getStatus() == MaterialDonationStatus.DISTRIBUTED) {
                return;
            }
            int received = event.receivedQuantity() != null ? event.receivedQuantity() : 0;
            donation.setDeliveredQuantity(donation.safeDeliveredQuantity() + received);

            int accepted = donation.getAcceptedQuantity() != null ? donation.getAcceptedQuantity() : 0;
            int allocated = donation.safeAllocatedQuantity();
            boolean fullyDistributed = (allocated == 0 && received > 0)
                    || (accepted > 0 && allocated >= accepted && donation.safeDeliveredQuantity() >= accepted);

            MaterialDonationStatus old = donation.getStatus();
            if (fullyDistributed) {
                donation.setStatus(MaterialDonationStatus.DISTRIBUTED);
            }
            MaterialDonation saved = repository.save(donation);
            if (fullyDistributed && old != MaterialDonationStatus.DISTRIBUTED) {
                emitUpdated(saved, old, event.confirmedByUserId());
            }
        });
    }

    private MaterialDonation find(UUID id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Don matériel introuvable."));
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
