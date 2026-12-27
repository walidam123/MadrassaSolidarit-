package com.madrassa.logistics.service;

import com.madrassa.common.enums.CollectionStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.logistics.client.DonationClient;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class LogisticsService {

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
            donationClient.markInCollection(donationId);
        }
        CollectionOperation op = new CollectionOperation();
        op.setTitle(req.title().trim());
        op.setScheduledDate(req.scheduledDate());
        op.setPickupZone(req.pickupZone().trim());
        op.setCoordinatorId(coordinator.userId());
        op.setStatus(CollectionStatus.PLANNED);
        op.setDonationIds(req.donationIds());
        return CollectionResponse.from(collectionRepository.save(op));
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

    @Transactional
    public CollectionResponse completeCollection(UUID id) {
        CollectionOperation op = findCollection(id);
        try {
            op.completeCollection();
        } catch (IllegalStateException e) {
            throw ApiException.conflict(e.getMessage());
        }
        return CollectionResponse.from(collectionRepository.save(op));
    }

    @Transactional
    public CollectionResponse cancelCollection(UUID id) {
        CollectionOperation op = findCollection(id);
        try {
            op.cancelCollection();
        } catch (IllegalStateException e) {
            throw ApiException.conflict(e.getMessage());
        }
        return CollectionResponse.from(collectionRepository.save(op));
    }

    private CollectionOperation findCollection(UUID id) {
        return collectionRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Operation de collecte introuvable"));
    }

    // -------------------- Distributions & Receptions (RF-23 / RF-24 / RG-08) --------------------

    @Transactional
    public DistributionResponse createDistribution(CreateDistributionRequest req) {
        Distribution dist = new Distribution();
        dist.setDonationId(req.donationId());
        dist.setNeedId(req.needId());
        dist.setBeneficiaryStructureId(req.beneficiaryStructureId());
        dist.setAllocatedQuantity(req.allocatedQuantity());
        dist.setSourceType(req.sourceType().trim().toUpperCase());
        dist.setDistributionDate(LocalDateTime.now());
        return DistributionResponse.from(distributionRepository.save(dist));
    }

    @Transactional(readOnly = true)
    public Page<DistributionResponse> listDistributions(AuthenticatedUser user, UUID structureId, Pageable pageable) {
        if ("BENEFICIARY".equals(user.role())) {
            if (user.structureId() == null) {
                throw ApiException.forbidden("Structure beneficiaire non associee au compte");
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
                .orElseThrow(() -> ApiException.notFound("Distribution introuvable"));

        boolean isAdmin = "ADMIN".equals(user.role());
        boolean isOwnerBeneficiary = "BENEFICIARY".equals(user.role())
                && user.structureId() != null
                && user.structureId().equals(dist.getBeneficiaryStructureId());
        if (!isAdmin && !isOwnerBeneficiary) {
            throw ApiException.forbidden("Seule la structure beneficiaire destinataire (ou un ADMIN) peut confirmer la reception");
        }

        if (dist.isConfirmed() || confirmationRepository.existsByDistributionId(distributionId)) {
            throw ApiException.conflict("La reception de cette distribution a deja ete confirmee");
        }
        if (req.receivedQuantity() > dist.getAllocatedQuantity()) {
            throw ApiException.badRequest("La quantite recue (" + req.receivedQuantity()
                    + ") ne peut pas depasser la quantite allouee (" + dist.getAllocatedQuantity() + ")");
        }

        ReceptionConfirmation confirmation = new ReceptionConfirmation();
        confirmation.setDistribution(dist);
        confirmation.setReceivedQuantity(req.receivedQuantity());
        confirmation.setReceivedAt(LocalDateTime.now());
        confirmation.setComment(req.comment());
        confirmation.setConfirmedByUserId(user.userId());
        dist.setReceptionConfirmation(confirmation);
        confirmationRepository.save(confirmation);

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
