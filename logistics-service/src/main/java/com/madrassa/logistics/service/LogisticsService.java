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
import com.madrassa.logistics.dto.ReportDeliveryIssueRequest;
import com.madrassa.logistics.dto.ResolveDeliveryIssueRequest;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class LogisticsService {

    private static final Logger log = LoggerFactory.getLogger(LogisticsService.class);
    private static final Set<String> ALLOWED_ISSUE_TYPES = Set.of(
            "NOT_RECEIVED", "WRONG_QUANTITY", "DAMAGED_ITEMS", "WRONG_ITEMS", "OTHER");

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
        for (UUID donationId : req.donationIds()) {
            if (collectionRepository.existsActiveCollectionForDonation(donationId)) {
                throw ApiException.conflict(
                        "Un des dons sélectionnés est déjà rattaché à une tournée de collecte active.");
            }
        }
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
            dist.setDonationDescription(donation.description());
            dist.setDonationCondition(donation.condition() != null ? donation.condition().name() : null);
            dist.setDonationPickupCity(donation.pickupCity());
            dist.setDonationNotes(donation.notes());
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
        Page<Distribution> page;
        if ("BENEFICIARY".equals(user.role())) {
            if (user.structureId() == null) {
                throw ApiException.forbidden("Structure bénéficiaire non associée à votre compte.");
            }
            page = distributionRepository.findByBeneficiaryStructureId(user.structureId(), pageable);
        } else {
            page = structureId == null
                    ? distributionRepository.findAll(pageable)
                    : distributionRepository.findByBeneficiaryStructureId(structureId, pageable);
        }
        return enrichDistributions(page);
    }

    /** Enrichit la page courante (5 ou 10 elements) avec le nom de la collecte et les details du don si absents. */
    private Page<DistributionResponse> enrichDistributions(Page<Distribution> page) {
        if (page.isEmpty()) {
            return page.map(DistributionResponse::from);
        }
        Set<UUID> donationIds = new HashSet<>();
        for (Distribution d : page.getContent()) {
            if (d.getDonationId() != null) {
                donationIds.add(d.getDonationId());
            }
        }
        Map<UUID, String> collectionTitleByDonation = new HashMap<>();
        if (!donationIds.isEmpty()) {
            for (CollectionOperation col : collectionRepository.findActiveByDonationIds(donationIds)) {
                for (UUID did : col.getDonationIds()) {
                    collectionTitleByDonation.putIfAbsent(did, col.getTitle());
                }
            }
        }
        Map<UUID, DonationInfo> fetchedInfo = new HashMap<>();
        return page.map(d -> {
            String desc = d.getDonationDescription();
            String cond = d.getDonationCondition();
            String city = d.getDonationPickupCity();
            String notes = d.getDonationNotes();
            if (desc == null && d.getDonationId() != null) {
                DonationInfo info = fetchedInfo.computeIfAbsent(d.getDonationId(), id -> {
                    try {
                        return donationClient.getById(id);
                    } catch (Exception ex) {
                        log.debug("Enrichissement don {} indisponible : {}", id, ex.getMessage());
                        return null;
                    }
                });
                if (info != null) {
                    desc = info.description();
                    cond = info.condition() != null ? info.condition().name() : null;
                    city = info.pickupCity();
                    notes = info.notes();
                }
            }
            return DistributionResponse.from(d, desc, cond, city, notes,
                    collectionTitleByDonation.get(d.getDonationId()));
        });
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
        if (dist.hasIssueReported() && !dist.isIssueResolved()) {
            dist.setIssueResolved(Boolean.TRUE);
            dist.setIssueResolvedAt(LocalDateTime.now());
            if (dist.getIssueResolutionNote() == null || dist.getIssueResolutionNote().isBlank()) {
                dist.setIssueResolutionNote("Résolu suite à la confirmation de réception par l'établissement.");
            }
            distributionRepository.save(dist);
        }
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

    /**
     * Permet a la structure beneficiaire destinataire de signaler une non-reception ou une erreur sur le don recu
     * afin que le responsable logistique soit informe et puisse intervenir.
     */
    @Transactional
    public DistributionResponse reportDeliveryIssue(UUID distributionId, AuthenticatedUser user,
                                                    ReportDeliveryIssueRequest req) {
        Distribution dist = distributionRepository.findById(distributionId)
                .orElseThrow(() -> ApiException.notFound("Distribution introuvable."));

        boolean isAdmin = "ADMIN".equals(user.role());
        boolean isOwnerBeneficiary = "BENEFICIARY".equals(user.role())
                && user.structureId() != null
                && user.structureId().equals(dist.getBeneficiaryStructureId());
        if (!isAdmin && !isOwnerBeneficiary) {
            throw ApiException.forbidden(
                    "Seul l'établissement destinataire peut signaler une anomalie sur cette livraison.");
        }
        if (dist.isConfirmed()) {
            throw ApiException.conflict(
                    "Impossible de signaler une anomalie : la réception de ce lot a déjà été confirmée.");
        }

        String normalizedType = req.issueType().trim().toUpperCase();
        if (!ALLOWED_ISSUE_TYPES.contains(normalizedType)) {
            throw ApiException.badRequest("Type d'anomalie non reconnu.");
        }

        dist.setIssueReported(Boolean.TRUE);
        dist.setIssueType(normalizedType);
        dist.setIssueComment(req.comment().trim());
        dist.setIssueReportedAt(LocalDateTime.now());
        dist.setIssueReportedByUserId(user.userId());
        dist.setIssueResolved(Boolean.FALSE);
        dist.setIssueResolutionNote(null);
        dist.setIssueResolvedAt(null);
        return DistributionResponse.from(distributionRepository.save(dist));
    }

    /** Permet a l'agent logistique (ou ADMIN) de repondre et marquer comme traite un signalement de livraison. */
    @Transactional
    public DistributionResponse resolveDeliveryIssue(UUID distributionId, ResolveDeliveryIssueRequest req) {
        Distribution dist = distributionRepository.findById(distributionId)
                .orElseThrow(() -> ApiException.notFound("Distribution introuvable."));
        if (!dist.hasIssueReported()) {
            throw ApiException.conflict("Aucune anomalie n'est signalée sur cette livraison.");
        }
        dist.setIssueResolved(Boolean.TRUE);
        dist.setIssueResolvedAt(LocalDateTime.now());
        String note = req != null && req.resolutionNote() != null && !req.resolutionNote().isBlank()
                ? req.resolutionNote().trim()
                : "Anomalie prise en charge par l'équipe logistique.";
        dist.setIssueResolutionNote(note);
        return DistributionResponse.from(distributionRepository.save(dist));
    }
}
