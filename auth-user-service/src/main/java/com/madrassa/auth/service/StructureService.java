package com.madrassa.auth.service;

import com.madrassa.auth.dto.StructureResponse;
import com.madrassa.auth.dto.StructureStatusRequest;
import com.madrassa.auth.dto.UserMapper;
import com.madrassa.auth.entity.BeneficiaryStructure;
import com.madrassa.auth.entity.User;
import com.madrassa.auth.exception.BadRequestException;
import com.madrassa.auth.exception.ConflictException;
import com.madrassa.auth.exception.NotFoundException;
import com.madrassa.auth.messaging.StructureEventPublisher;
import com.madrassa.auth.repository.BeneficiaryStructureRepository;
import com.madrassa.auth.repository.UserRepository;
import com.madrassa.common.enums.ValidationStatus;
import com.madrassa.common.event.StructureValidatedEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class StructureService {

    private final BeneficiaryStructureRepository structureRepository;
    private final UserRepository userRepository;
    private final StructureEventPublisher eventPublisher;

    public StructureService(BeneficiaryStructureRepository structureRepository, UserRepository userRepository,
                            StructureEventPublisher eventPublisher) {
        this.structureRepository = structureRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public Page<StructureResponse> list(ValidationStatus status, Pageable pageable) {
        Page<BeneficiaryStructure> page = status == null
                ? structureRepository.findAll(pageable)
                : structureRepository.findByValidationStatus(status, pageable);
        return page.map(UserMapper::toResponse);
    }

    /**
     * CU-25 / RF-04 : l'admin approuve ou rejette (avec motif) une structure PENDING,
     * puis l'evenement {@code structure.validated} est publie sur Kafka.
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
}
