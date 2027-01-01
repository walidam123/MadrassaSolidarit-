package com.madrassa.logistics.service;

import com.madrassa.common.enums.CollectionStatus;
import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.logistics.client.AllocateQuantityRequest;
import com.madrassa.logistics.client.DonationClient;
import com.madrassa.logistics.client.DonationInfo;
import com.madrassa.logistics.dto.CollectionResponse;
import com.madrassa.logistics.dto.ConfirmReceptionRequest;
import com.madrassa.logistics.dto.CreateCollectionRequest;
import com.madrassa.logistics.dto.CreateDistributionRequest;
import com.madrassa.logistics.dto.DistributionResponse;
import com.madrassa.logistics.entity.CollectionOperation;
import com.madrassa.logistics.entity.Distribution;
import com.madrassa.logistics.entity.ReceptionConfirmation;
import com.madrassa.logistics.exception.ApiException;
import com.madrassa.logistics.messaging.DeliveryEventPublisher;
import com.madrassa.logistics.repository.CollectionOperationRepository;
import com.madrassa.logistics.repository.DistributionRepository;
import com.madrassa.logistics.repository.ReceptionConfirmationRepository;
import com.madrassa.logistics.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class LogisticsService {

    private static final Logger log = LoggerFactory.getLogger(LogisticsService.class);

    private final CollectionOperationRepository collectionRepository;
    private final DistributionRepository distributionRepository;
    private final ReceptionConfirmationRepository confirmationRepository;
    private final DonationClient donationClient;
    private final DeliveryEventPublisher eventPublisher;

    public LogisticsService(CollectionOperationRepository collectionRepository,
                            DistributionRepository distributionRepository,
                            ReceptionConfirmationRepository confirmationRepository,
                            DonationClient donationClient,
                            DeliveryEventPublisher eventPublisher) {
        this.collectionRepository = collectionRepository;
        this.distributionRepository = distributionRepository;
        this.confirmationRepository = confirmationRepository;
        this.donationClient = donationClient;
        this.eventPublisher = eventPublisher;
    }

    // -------------------- Collectes (RF-22 / CU-20) --------------------

    @Transactional
    public CollectionResponse planCollection(AuthenticatedUser coordinator, CreateCollectionRequest req) {
        List<UUID> marked = new ArrayList<>();
        try {
            for (UUID donationId : req.donationIds()) {
                try {
                    donationClient.markInCollection(donationId);
                    marked.add(donationId);
                } catch (RuntimeException ex) {
                    // En cas de timeout ou erreur 5xx, donation-service a peut-etre deja valide le statut IN_COLLECTION :
                    // on inclut le don dans la compensation Saga pour eviter tout don orphelin bloque en collecte.
                    if (!(ex instanceof ApiException apiEx) || apiEx.getStatus().is5xxServerError()) {
                        marked.add(donationId);
                    }
                    throw ex;
                }
            }
            CollectionOperation op = new CollectionOperation();
            op.setTitle(req.title().trim());
            op.setScheduledDate(req.scheduledDate());
            op.setPickupZone(req.pickupZone().trim());
            op.setCoordinatorId(coordinator.userId());
            op.setStatus(CollectionStatus.PLANNED);
            op.setDonationIds(req.donationIds());
            return CollectionResponse.from(collectionRepository.save(op));
        } catch (RuntimeException ex) {
            for (UUID id : marked) {
                try {
                    donationClient.releaseFromCollection(id);
                } catch (Exception compEx) {
                    log.warn("Compensation releaseFromCollection echouee pour le don {} : {}", id, compEx.getMessage());
                }
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public Page<CollectionResponse> listCollections(CollectionStatus status, Pageable pageable) {
        Page<CollectionOperation> page = status == null
                ? collectionRepository.findAll(pageable)
                : collectionRepository.findByStatus(status, pageable);
        return page.map(CollectionResponse::from);
    }

    @Transactional
    public CollectionResponse startCollection(UUID id) {
        CollectionOperation op = findCollection(id);
        try {
            op.startCollection();
        } catch (IllegalStateException e) {
            throw ApiException.conflict(e.getMessage());
        }
        return CollectionResponse.from(collectionRepository.save(op));
    }

    /** Termine la collecte et bascule tous ses dons materiels au statut COLLECTED. */
    @Transactional
    public CollectionResponse completeCollection(UUID id) {
        CollectionOperation op = findCollection(id);
        try {
            op.completeCollection();
        } catch (IllegalStateException e) {
            throw ApiException.conflict(e.getMessage());
        }
        CollectionOperation saved = collectionRepository.save(op);
        for (UUID donationId : saved.getDonationIds()) {
            donationClient.markCollected(donationId);
        }
        return CollectionResponse.from(saved);
    }

    /** Annule la collecte et remet ses dons materiels au statut ACCEPTED pour replanification. */
    @Transactional
    public CollectionResponse cancelCollection(UUID id) {
        CollectionOperation op = findCollection(id);
        try {
            op.cancelCollection();
        } catch (IllegalStateException e) {
            throw ApiException.conflict(e.getMessage());
        }
        CollectionOperation saved = collectionRepository.save(op);
        for (UUID donationId : saved.getDonationIds()) {
            donationClient.releaseFromCollection(donationId);
        }
        return CollectionResponse.from(saved);
    }

    private CollectionOperation findCollection(UUID id) {
        return collectionRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Opération de collecte introuvable."));
    }

    // -------------------- Distributions & Receptions (RF-23 / RF-24 / RG-08) --------------------

    /**
     * Affecte une quantite d'un don materiel COLLECTED a une structure beneficiaire :
     * verifie le statut COLLECTED, la quantite restante disponible, et deduit le stock sur donation-service.
     */
    @Transactional
    public DistributionResponse createDistribution(CreateDistributionRequest req) {
        String sourceType = req.sourceType() == null ? "MATERIAL_DONATION" : req.sourceType().trim().toUpperCase();
        if (!"MATERIAL_DONATION".equals(sourceType)) {
            throw ApiException.badRequest(
                    "L'affectation logistique s'applique uniquement aux dons matériels collectés.");
        }

        DonationInfo donation = donationClient.getById(req.donationId());
        if (donation.status() != MaterialDonationStatus.COLLECTED) {
            throw ApiException.conflict(
                    "Ce don doit d'abord être collecté avant de pouvoir être affecté à un établissement.");
        }

        int accepted = donation.acceptedQuantity() != null ? donation.acceptedQuantity() : 0;
        int alreadyAllocated = Math.max(
                donation.allocatedQuantity() != null ? donation.allocatedQuantity() : 0,
                distributionRepository.sumAllocatedByDonationId(req.donationId()));
        int remaining = Math.max(0, accepted - alreadyAllocated);
        if (req.allocatedQuantity() > remaining) {
            throw ApiException.badRequest(
                    "Quantité insuffisante : il ne reste que " + remaining + " unité(s) disponible(s) sur ce don.");
        }

        donationClient.allocate(req.donationId(), new AllocateQuantityRequest(req.allocatedQuantity()));

        try {
            Distribution dist = new Distribution();
            dist.setDonationId(req.donationId());
            dist.setNeedId(req.needId() != null ? req.needId() : donation.needId());
            dist.setBeneficiaryStructureId(req.beneficiaryStructureId());
            dist.setAllocatedQuantity(req.allocatedQuantity());
            dist.setSourceType(sourceType);
            dist.setDistributionDate(LocalDateTime.now());
            return DistributionResponse.from(distributionRepository.save(dist));
        } catch (RuntimeException ex) {
            try {
                donationClient.deallocate(req.donationId(), new AllocateQuantityRequest(req.allocatedQuantity()));
            } catch (Exception compEx) {
                log.warn("Compensation deallocate echouee pour le don {} : {}", req.donationId(), compEx.getMessage());
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public Page<DistributionResponse> listDistributions(AuthenticatedUser user, UUID structureId, Pageable pageable) {
        if ("BENEFICIARY".equals(user.role())) {
            if (user.structureId() == null) {
                throw ApiException.forbidden("Structure bénéficiaire non associée à votre compte.");
            }
            return distributionRepository.findByBeneficiaryStructureId(user.structureId(), pageable)
                    .map(DistributionResponse::from);
        }
        Page<Distribution> page = structureId == null
                ? distributionRepository.findAll(pageable)
                : distributionRepository.findByBeneficiaryStructureId(structureId, pageable);
        return page.map(DistributionResponse::from);
    }

    /**
     * RG-08 : seule la structure beneficiaire destinataire (ou un ADMIN en secours trace) peut confirmer
     * la reception. Emet l'evenement Kafka {@code logistics.delivery.confirmed}.
     */
    @Transactional
    public DistributionResponse confirmReception(UUID distributionId, AuthenticatedUser user,
                                                 ConfirmReceptionRequest req) {
        Distribution dist = distributionRepository.findById(distributionId)
                .orElseThrow(() -> ApiException.notFound("Distribution introuvable."));

        boolean isAdmin = "ADMIN".equals(user.role());
        boolean isOwnerBeneficiary = "BENEFICIARY".equals(user.role())
                && user.structureId() != null
                && user.structureId().equals(dist.getBeneficiaryStructureId());
        if (!isAdmin && !isOwnerBeneficiary) {
            throw ApiException.forbidden(
                    "Seul l'établissement destinataire peut confirmer la réception de ce lot.");
        }

        if (dist.isConfirmed() || confirmationRepository.existsByDistributionId(distributionId)) {
            throw ApiException.conflict("La réception de cette distribution a déjà été confirmée.");
        }
        if (req.receivedQuantity() > dist.getAllocatedQuantity()) {
            throw ApiException.badRequest("La quantité reçue (" + req.receivedQuantity()
                    + ") ne peut pas dépasser la quantité allouée (" + dist.getAllocatedQuantity() + ").");
        }

        ReceptionConfirmation confirmation = new ReceptionConfirmation();
        confirmation.setDistribution(dist);
        confirmation.setReceivedQuantity(req.receivedQuantity());
        confirmation.setReceivedAt(LocalDateTime.now());
        confirmation.setComment(req.comment());
        confirmation.setConfirmedByUserId(user.userId());
        dist.setReceptionConfirmation(confirmation);
        confirmationRepository.save(confirmation);

        // Si tout le stock du don est alloue et qu'il ne reste plus aucune distribution en attente de confirmation,
        // bascule le don materiel au statut DISTRIBUTED
        if (dist.getDonationId() != null
                && distributionRepository.countUnconfirmedByDonationId(dist.getDonationId()) == 0) {
            try {
                DonationInfo info = donationClient.getById(dist.getDonationId());
                if (info != null && info.remainingQuantity() != null && info.remainingQuantity() == 0) {
                    donationClient.markDistributed(dist.getDonationId());
                }
            } catch (Exception ignored) {
                // La consommation asynchrone Kafka prendra le relais
            }
        }

        eventPublisher.publishAfterCommit(new DeliveryConfirmedEvent(
                UUID.randomUUID(),
                dist.getId(),
                dist.getDonationId(),
                dist.getNeedId(),
                dist.getBeneficiaryStructureId(),
                confirmation.getReceivedQuantity(),
                confirmation.getConfirmedByUserId(),
                confirmation.getComment(),
                confirmation.getReceivedAt()));

        return DistributionResponse.from(dist);
    }
}
