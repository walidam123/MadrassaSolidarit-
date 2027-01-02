package com.madrassa.auth.service;

import com.madrassa.auth.client.MediaClient;
import com.madrassa.auth.client.MediaSummary;
import com.madrassa.auth.dto.StructureResponse;
import com.madrassa.auth.dto.StructureStatusRequest;
import com.madrassa.auth.dto.UpdateStructureRequest;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StructureServiceTest {

    @Mock
    private BeneficiaryStructureRepository structureRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private StructureEventPublisher eventPublisher;
    @Mock
    private MediaClient mediaClient;

    @InjectMocks
    private StructureService structureService;

    private final UUID structureId = UUID.randomUUID();
    private final UUID adminId = UUID.randomUUID();
    private BeneficiaryStructure structure;
    private User owner;

    @BeforeEach
    void setUp() {
        structure = new BeneficiaryStructure();
        structure.setId(structureId);
        structure.setName("Ecole Atlas");
        structure.setType(StructureType.SCHOOL);
        structure.setValidationStatus(ValidationStatus.PENDING);

        owner = new User();
        owner.setId(UUID.randomUUID());
        owner.setEmail("omar@ecole.ma");
    }

    @Test
    void approve_setsApproved_andPublishesEvent() {
        when(structureRepository.findById(structureId)).thenReturn(Optional.of(structure));
        when(mediaClient.summary(structureId)).thenReturn(new MediaSummary(2, 1));
        when(userRepository.findByStructureId(structureId)).thenReturn(Optional.of(owner));

        StructureResponse res = structureService.updateStatus(
                structureId, new StructureStatusRequest(ValidationStatus.APPROVED, null), adminId);

        assertEquals(ValidationStatus.APPROVED, res.validationStatus());
        assertEquals(ValidationStatus.APPROVED, structure.getValidationStatus());
        verify(structureRepository).save(structure);

        ArgumentCaptor<StructureValidatedEvent> captor = ArgumentCaptor.forClass(StructureValidatedEvent.class);
        verify(eventPublisher).publish(captor.capture());
        StructureValidatedEvent event = captor.getValue();
        assertNotNull(event.eventId());
        assertEquals(structureId, event.structureId());
        assertEquals(owner.getId(), event.userId());
        assertEquals("omar@ecole.ma", event.contactEmail());
        assertEquals(ValidationStatus.APPROVED, event.status());
        assertEquals(adminId, event.adminId());
        assertNull(event.rejectionReason());
    }

    @Test
    void reject_withReason_setsRejected_andPublishesEvent() {
        when(structureRepository.findById(structureId)).thenReturn(Optional.of(structure));
        when(userRepository.findByStructureId(structureId)).thenReturn(Optional.of(owner));

        StructureResponse res = structureService.updateStatus(
                structureId, new StructureStatusRequest(ValidationStatus.REJECTED, "Justificatif illisible"), adminId);

        assertEquals(ValidationStatus.REJECTED, res.validationStatus());
        assertEquals("Justificatif illisible", res.rejectionReason());

        ArgumentCaptor<StructureValidatedEvent> captor = ArgumentCaptor.forClass(StructureValidatedEvent.class);
        verify(eventPublisher).publish(captor.capture());
        assertEquals(ValidationStatus.REJECTED, captor.getValue().status());
        assertEquals("Justificatif illisible", captor.getValue().rejectionReason());
    }

    @Test
    void reject_withoutReason_isBadRequest() {
        assertThrows(BadRequestException.class, () -> structureService.updateStatus(
                structureId, new StructureStatusRequest(ValidationStatus.REJECTED, "  "), adminId));
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void targetStatusPending_isBadRequest() {
        assertThrows(BadRequestException.class, () -> structureService.updateStatus(
                structureId, new StructureStatusRequest(ValidationStatus.PENDING, null), adminId));
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void unknownStructure_isNotFound() {
        when(structureRepository.findById(structureId)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> structureService.updateStatus(
                structureId, new StructureStatusRequest(ValidationStatus.APPROVED, null), adminId));
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void alreadyProcessedStructure_isConflict() {
        structure.approve();
        when(structureRepository.findById(structureId)).thenReturn(Optional.of(structure));

        assertThrows(ConflictException.class, () -> structureService.updateStatus(
                structureId, new StructureStatusRequest(ValidationStatus.REJECTED, "trop tard"), adminId));
        verify(structureRepository, never()).save(any());
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void approve_withoutPdfDocument_isConflict() {
        when(structureRepository.findById(structureId)).thenReturn(Optional.of(structure));
        when(mediaClient.summary(structureId)).thenReturn(new MediaSummary(3, 0));

        assertThrows(ConflictException.class, () -> structureService.updateStatus(
                structureId, new StructureStatusRequest(ValidationStatus.APPROVED, null), adminId));
        assertEquals(ValidationStatus.PENDING, structure.getValidationStatus());
        verify(eventPublisher, never()).publish(any());
    }

    private User ownerWithStructure() {
        owner.setStructure(structure);
        when(structureRepository.save(any(BeneficiaryStructure.class))).thenAnswer(inv -> inv.getArgument(0));
        return owner;
    }

    @Test
    void updateByOwner_changingNameOfApprovedStructure_triggersRevalidation() {
        structure.approve();
        StructureResponse res = structureService.updateByOwner(ownerWithStructure(), new UpdateStructureRequest(
                "Ecole Atlas II", StructureType.SCHOOL, "Souss-Massa", null, "Agadir", null, "desc"));
        assertEquals(ValidationStatus.PENDING, res.validationStatus());
        assertEquals("Ecole Atlas II", res.name());
    }

    @Test
    void updateByOwner_changingOnlyFreeFields_keepsApprovedStatus() {
        structure.approve();
        StructureResponse res = structureService.updateByOwner(ownerWithStructure(), new UpdateStructureRequest(
                "Ecole Atlas", StructureType.SCHOOL, "Souss-Massa", "Agadir-Ida", "Agadir", "Rue 5", "Nouvelle description"));
        assertEquals(ValidationStatus.APPROVED, res.validationStatus());
        assertEquals("Nouvelle description", res.description());
    }

    @Test
    void requestRevalidation_rejectedStructure_isResubmitted() {
        structure.reject("illisible");
        StructureResponse res = structureService.requestRevalidation(ownerWithStructure());
        assertEquals(ValidationStatus.PENDING, res.validationStatus());
        assertNull(res.rejectionReason());
    }

    @Test
    void getPublicApproved_returnsPublicFieldsAndHidesDocumentUrl() {
        structure.approve();
        structure.setAddress("12 Avenue Mohammed V");
        structure.setCity("Agadir");
        structure.setLatitude(30.4278);
        structure.setLongitude(-9.5981);
        structure.setDocumentUrl("https://private/doc.pdf");
        when(structureRepository.findByIdAndValidationStatus(structureId, ValidationStatus.APPROVED))
                .thenReturn(Optional.of(structure));

        StructureResponse res = structureService.getPublicApproved(structureId);

        assertEquals("12 Avenue Mohammed V", res.address());
        assertEquals(30.4278, res.latitude());
        assertEquals(-9.5981, res.longitude());
        assertNull(res.documentUrl());
        assertNull(res.rejectionReason());
    }

    @Test
    void getPublicApproved_pendingStructure_throwsNotFound() {
        when(structureRepository.findByIdAndValidationStatus(structureId, ValidationStatus.APPROVED))
                .thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> structureService.getPublicApproved(structureId));
    }
}
