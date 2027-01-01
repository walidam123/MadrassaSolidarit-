package com.madrassa.media.service;

import com.madrassa.media.client.AuthStructureClient;
import com.madrassa.media.exception.ApiException;
import com.madrassa.media.model.MediaFile;
import com.madrassa.media.model.MediaOwnerType;
import com.madrassa.media.model.MediaType;
import com.madrassa.media.repository.MediaFileRepository;
import com.madrassa.media.security.AuthenticatedUser;
import com.mongodb.DBObject;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MediaServiceTest {

    @Mock
    private MediaFileRepository repository;
    @Mock
    private GridFsTemplate gridFsTemplate;
    @Mock
    private AuthStructureClient authStructureClient;

    private MediaService mediaService;

    private final UUID structureId = UUID.randomUUID();
    private final UUID ownerId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mediaService = new MediaService(repository, gridFsTemplate, new FileMagicValidator(), authStructureClient);
    }

    @Test
    void uploadDocumentByApprovedBeneficiaryTriggersRevalidation() {
        AuthenticatedUser owner = new AuthenticatedUser(ownerId, "BENEFICIARY", structureId, "APPROVED");
        byte[] pdf = "%PDF-1.7\ncontent".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "autorisation.pdf", "application/pdf", pdf);

        when(repository.countByStructureIdAndType(structureId, MediaType.DOCUMENT)).thenReturn(1L);
        when(gridFsTemplate.store(any(InputStream.class), anyString(), anyString(), any(DBObject.class)))
                .thenReturn(new ObjectId());
        when(repository.save(any(MediaFile.class))).thenAnswer(inv -> inv.getArgument(0));

        var resp = mediaService.uploadDocument(structureId, file, owner);

        assertThat(resp.type()).isEqualTo(MediaType.DOCUMENT);
        verify(authStructureClient).requestRevalidation();
    }

    @Test
    void anonymousAndOtherUsersCannotDownloadPrivatePdfDocument() {
        MediaFile doc = new MediaFile(
                "doc-1", structureId, ownerId, MediaType.DOCUMENT,
                "statuts.pdf", "application/pdf", 120, new ObjectId().toHexString(), false, LocalDateTime.now());
        when(repository.findById("doc-1")).thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> mediaService.download("doc-1", null))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        AuthenticatedUser donor = new AuthenticatedUser(UUID.randomUUID(), "DONOR", null, null);
        assertThatThrownBy(() -> mediaService.download("doc-1", donor))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);

        AuthenticatedUser otherBeneficiary = new AuthenticatedUser(UUID.randomUUID(), "BENEFICIARY", UUID.randomUUID(), "APPROVED");
        assertThatThrownBy(() -> mediaService.download("doc-1", otherBeneficiary))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void publicListOnlyExposesImagesWhileAdminSeesImagesAndDocuments() {
        MediaFile img = new MediaFile("img-1", structureId, ownerId, MediaType.IMAGE,
                "photo.jpg", "image/jpeg", 500, new ObjectId().toHexString(), true, LocalDateTime.now());
        MediaFile doc = new MediaFile("doc-1", structureId, ownerId, MediaType.DOCUMENT,
                "statuts.pdf", "application/pdf", 900, new ObjectId().toHexString(), false, LocalDateTime.now());

        when(repository.findByStructureIdAndTypeOrderByPrimaryImageDescUploadedAtDesc(structureId, MediaType.IMAGE))
                .thenReturn(List.of(img));
        when(repository.findByStructureIdOrderByPrimaryImageDescUploadedAtDesc(structureId))
                .thenReturn(List.of(img, doc));

        assertThat(mediaService.listForStructure(structureId, null)).hasSize(1);
        verify(repository, never()).findByStructureIdOrderByPrimaryImageDescUploadedAtDesc(structureId);

        AuthenticatedUser admin = new AuthenticatedUser(UUID.randomUUID(), "ADMIN", null, null);
        assertThat(mediaService.listForStructure(structureId, admin)).hasSize(2);
    }

    @Test
    void uploadNeedAndDonationImages_enforcesRolesAndStoresInGridFs() {
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
        MockMultipartFile img = new MockMultipartFile("file", "exemple.png", "image/png", png);
        UUID needId = UUID.randomUUID();
        UUID donationId = UUID.randomUUID();

        AuthenticatedUser donor = new AuthenticatedUser(UUID.randomUUID(), "DONOR", null, null);
        AuthenticatedUser beneficiary = new AuthenticatedUser(ownerId, "BENEFICIARY", structureId, "APPROVED");

        assertThatThrownBy(() -> mediaService.uploadNeedImage(needId, img, donor))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);

        when(repository.countByOwnerTypeAndTargetId(MediaOwnerType.NEED, needId)).thenReturn(0L);
        when(repository.countByOwnerTypeAndTargetId(MediaOwnerType.MATERIAL_DONATION, donationId)).thenReturn(0L);
        when(gridFsTemplate.store(any(InputStream.class), anyString(), anyString(), any(DBObject.class)))
                .thenReturn(new ObjectId());
        when(repository.save(any(MediaFile.class))).thenAnswer(inv -> inv.getArgument(0));

        var needImg = mediaService.uploadNeedImage(needId, img, beneficiary);
        assertThat(needImg.primaryImage()).isTrue();
        assertThat(needImg.type()).isEqualTo(MediaType.IMAGE);

        var donImg = mediaService.uploadDonationImage(donationId, img, donor);
        assertThat(donImg.primaryImage()).isTrue();
        assertThat(donImg.type()).isEqualTo(MediaType.IMAGE);
    }
}
