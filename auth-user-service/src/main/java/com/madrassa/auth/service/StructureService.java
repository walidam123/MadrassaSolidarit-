package com.madrassa.auth.service;

import com.madrassa.auth.client.MediaClient;
import com.madrassa.auth.client.MediaSummary;
import com.madrassa.auth.dto.StructureResponse;
import com.madrassa.auth.dto.StructureStatusRequest;
import com.madrassa.auth.dto.UpdateStructureRequest;
import com.madrassa.auth.dto.UserMapper;
import com.madrassa.auth.entity.BeneficiaryStructure;
import com.madrassa.auth.entity.User;
import com.madrassa.auth.exception.BadRequestException;
import com.madrassa.auth.exception.ConflictException;
import com.madrassa.auth.exception.NotFoundException;
import com.madrassa.auth.messaging.StructureEventPublisher;
import com.madrassa.auth.repository.BeneficiaryStructureRepository;
import com.madrassa.auth.repository.UserRepository;
import com.madrassa.common.enums.StructureType;
import com.madrassa.common.enums.ValidationStatus;
import com.madrassa.common.event.StructureValidatedEvent;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class StructureService {

    private final BeneficiaryStructureRepository structureRepository;
    private final UserRepository userRepository;
    private final StructureEventPublisher eventPublisher;
    private final MediaClient mediaClient;

    public StructureService(BeneficiaryStructureRepository structureRepository, UserRepository userRepository,
                            StructureEventPublisher eventPublisher, MediaClient mediaClient) {
        this.structureRepository = structureRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
        this.mediaClient = mediaClient;
    }

    @Transactional(readOnly = true)
    public Page<StructureResponse> list(ValidationStatus status, Pageable pageable) {
        Page<BeneficiaryStructure> page = status == null
                ? structureRepository.findAll(pageable)
                : structureRepository.findByValidationStatus(status, pageable);
        return page.map(UserMapper::toResponse);
    }

    /** Annuaire public pagine des ecoles et associations validees (APPROVED uniquement). */
    @Transactional(readOnly = true)
    public Page<StructureResponse> listPublicApproved(String q, String region, StructureType type, Pageable pageable) {
        Specification<BeneficiaryStructure> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("validationStatus"), ValidationStatus.APPROVED));
            if (region != null && !region.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("region")), region.trim().toLowerCase()));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("name"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("city"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("province"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("region"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("address"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return structureRepository.findAll(spec, pageable).map(UserMapper::toPublicResponse);
    }

    /** Fiche publique detaillee d'une structure validee (APPROVED). */
    @Transactional(readOnly = true)
    public StructureResponse getPublicApproved(UUID structureId) {
        BeneficiaryStructure s = structureRepository
                .findByIdAndValidationStatus(structureId, ValidationStatus.APPROVED)
                .orElseThrow(() -> new NotFoundException("Établissement ou association introuvable."));
        return UserMapper.toPublicResponse(s);
    }

    /**
     * CU-25 / RF-04 : l'admin approuve ou rejette (avec motif) une structure PENDING,
     * puis l'evenement {@code structure.validated} est publie sur Kafka.
     * L'approbation exige au moins un justificatif PDF depose dans media-service.
     */
    @Transactional
    public StructureResponse updateStatus(UUID structureId, StructureStatusRequest req, UUID adminId) {
        ValidationStatus target = req.status();
        if (target != ValidationStatus.APPROVED && target != ValidationStatus.REJECTED) {
            throw new BadRequestException("Le statut cible doit etre APPROVED ou REJECTED");
        }
        if (target == ValidationStatus.REJECTED && (req.reason() == null || req.reason().isBlank())) {
            throw new BadRequestException("Un motif est obligatoire pour rejeter une structure");
        }

        BeneficiaryStructure structure = structureRepository.findById(structureId)
                .orElseThrow(() -> new NotFoundException("Structure introuvable"));
        if (structure.getValidationStatus() != ValidationStatus.PENDING) {
            throw new ConflictException("Cette structure a deja ete traitee (" + structure.getValidationStatus() + ")");
        }

        if (target == ValidationStatus.APPROVED) {
            MediaSummary media = mediaClient.summary(structureId);
            if (media == null || media.documentCount() < 1) {
                throw new ConflictException(
                        "Approbation impossible : la structure n'a depose aucun justificatif PDF");
            }
            structure.approve();
        } else {
            structure.reject(req.reason().trim());
        }
        structureRepository.save(structure);

        User owner = userRepository.findByStructureId(structureId).orElse(null);
        eventPublisher.publish(new StructureValidatedEvent(
                UUID.randomUUID(),
                structure.getId(),
                owner != null ? owner.getId() : null,
                structure.getName(),
                owner != null ? owner.getEmail() : null,
                structure.getValidationStatus(),
                structure.getRejectionReason(),
                adminId,
                LocalDateTime.now()));

        return UserMapper.toResponse(structure);
    }

    /**
     * CU-13 : mise a jour par la structure elle-meme. Les champs "legaux" (nom, type) d'une structure
     * deja validee declenchent une revalidation (retour a PENDING) ; les autres champs restent libres.
     */
    @Transactional
    public StructureResponse updateByOwner(User owner, UpdateStructureRequest req) {
        BeneficiaryStructure s = owner.getStructure();
        String newName = req.name().trim();
        boolean legalChange = !Objects.equals(s.getName(), newName) || s.getType() != req.type();

        s.setName(newName);
        s.setType(req.type());
        s.setRegion(req.region().trim());
        s.setProvince(req.province() != null && !req.province().isBlank() ? req.province().trim() : null);
        s.setCity(req.city().trim());
        s.setAddress(req.address() != null && !req.address().isBlank() ? req.address().trim() : null);
        s.setLatitude(req.latitude());
        s.setLongitude(req.longitude());
        s.setDescription(req.description() != null && !req.description().isBlank() ? req.description().trim() : null);

        if (legalChange && s.getValidationStatus() == ValidationStatus.APPROVED) {
            s.markPending();
        }
        return UserMapper.toResponse(structureRepository.save(s));
    }

    /**
     * Nouveau justificatif depose ou retire : une structure APPROVED repasse en revalidation et une
     * structure REJECTED est resoumise (PENDING). Sans effet sur une structure deja PENDING.
     */
    @Transactional
    public StructureResponse requestRevalidation(User owner) {
        BeneficiaryStructure s = owner.getStructure();
        if (s.getValidationStatus() != ValidationStatus.PENDING) {
            s.markPending();
            structureRepository.save(s);
        }
        return UserMapper.toResponse(s);
    }
}
