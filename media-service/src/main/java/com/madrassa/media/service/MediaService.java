package com.madrassa.media.service;

import com.madrassa.media.client.AuthStructureClient;
import com.madrassa.media.dto.MediaFileResponse;
import com.madrassa.media.dto.MediaSummaryResponse;
import com.madrassa.media.exception.ApiException;
import com.madrassa.media.model.MediaFile;
import com.madrassa.media.model.MediaType;
import com.madrassa.media.repository.MediaFileRepository;
import com.madrassa.media.security.AuthenticatedUser;
import com.mongodb.BasicDBObject;
import com.mongodb.DBObject;
import com.mongodb.client.gridfs.model.GridFSFile;
import org.bson.types.ObjectId;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class MediaService {

    public static final int MAX_IMAGES_PER_STRUCTURE = 6;
    public static final int MAX_DOCUMENTS_PER_STRUCTURE = 5;

    public record DownloadedMedia(MediaFile metadata, InputStreamResource resource) {
    }

    private final MediaFileRepository repository;
    private final GridFsTemplate gridFsTemplate;
    private final FileMagicValidator validator;
    private final AuthStructureClient authStructureClient;

    public MediaService(MediaFileRepository repository,
                        GridFsTemplate gridFsTemplate,
                        FileMagicValidator validator,
                        AuthStructureClient authStructureClient) {
        this.repository = repository;
        this.gridFsTemplate = gridFsTemplate;
        this.validator = validator;
        this.authStructureClient = authStructureClient;
    }

    public MediaFileResponse uploadImage(UUID structureId, MultipartFile file, AuthenticatedUser user) {
        assertOwnerOrAdmin(user, structureId);
        long existingCount = repository.countByStructureIdAndType(structureId, MediaType.IMAGE);
        if (existingCount >= MAX_IMAGES_PER_STRUCTURE) {
            throw ApiException.conflict("Limite atteinte : maximum " + MAX_IMAGES_PER_STRUCTURE + " photos par structure");
        }
        FileMagicValidator.ValidatedMedia valid = validator.validateImage(file);
        boolean primary = existingCount == 0;
        MediaFile saved = storeInGridFs(structureId, user.userId(), MediaType.IMAGE, valid, primary);
        return MediaFileResponse.from(saved);
    }

    public MediaFileResponse uploadDocument(UUID structureId, MultipartFile file, AuthenticatedUser user) {
        assertOwnerOrAdmin(user, structureId);
        long existingCount = repository.countByStructureIdAndType(structureId, MediaType.DOCUMENT);
        if (existingCount >= MAX_DOCUMENTS_PER_STRUCTURE) {
            throw ApiException.conflict("Limite atteinte : maximum " + MAX_DOCUMENTS_PER_STRUCTURE + " justificatifs PDF par structure");
        }
        FileMagicValidator.ValidatedMedia valid = validator.validatePdf(file);
        MediaFile saved = storeInGridFs(structureId, user.userId(), MediaType.DOCUMENT, valid, false);
        notifyRevalidationIfNeeded(user);
        return MediaFileResponse.from(saved);
    }

    public MediaFileResponse markPrimaryImage(String fileId, AuthenticatedUser user) {
        MediaFile target = findOrThrow(fileId);
        assertOwnerOrAdmin(user, target.getStructureId());
        if (target.getType() != MediaType.IMAGE) {
            throw ApiException.badRequest("Seule une image peut etre definie comme photo principale");
        }
        List<MediaFile> images = repository.findByStructureIdAndTypeOrderByPrimaryImageDescUploadedAtDesc(
                target.getStructureId(), MediaType.IMAGE);
        for (MediaFile img : images) {
            boolean shouldBePrimary = img.getId().equals(target.getId());
            if (img.isPrimaryImage() != shouldBePrimary) {
                img.setPrimaryImage(shouldBePrimary);
                repository.save(img);
            }
        }
        target.setPrimaryImage(true);
        return MediaFileResponse.from(target);
    }

    public List<MediaFileResponse> listForStructure(UUID structureId, AuthenticatedUser user) {
        boolean canSeePrivateDocs = user != null && user.canAccessStructurePrivateMedia(structureId);
        List<MediaFile> files = canSeePrivateDocs
                ? repository.findByStructureIdOrderByPrimaryImageDescUploadedAtDesc(structureId)
                : repository.findByStructureIdAndTypeOrderByPrimaryImageDescUploadedAtDesc(structureId, MediaType.IMAGE);
        return files.stream().map(MediaFileResponse::from).toList();
    }

    public MediaSummaryResponse summary(UUID structureId) {
        long images = repository.countByStructureIdAndType(structureId, MediaType.IMAGE);
        long docs = repository.countByStructureIdAndType(structureId, MediaType.DOCUMENT);
        return new MediaSummaryResponse(images, docs);
    }

    public DownloadedMedia download(String fileId, AuthenticatedUser user) {
        MediaFile media = findOrThrow(fileId);
        if (media.getType() == MediaType.DOCUMENT) {
            assertOwnerOrAdmin(user, media.getStructureId());
        }
        GridFSFile gridFsFile = gridFsTemplate.findOne(
                Query.query(Criteria.where("_id").is(toObjectId(media.getGridFsId()))));
        if (gridFsFile == null) {
            throw ApiException.notFound("Contenu binaire introuvable dans GridFS");
        }
        try {
            GridFsResource resource = gridFsTemplate.getResource(gridFsFile);
            return new DownloadedMedia(media, new InputStreamResource(resource.getInputStream()));
        } catch (IOException e) {
            throw ApiException.unavailable("Erreur de lecture du fichier depuis MongoDB GridFS");
        }
    }

    public void delete(String fileId, AuthenticatedUser user) {
        MediaFile media = findOrThrow(fileId);
        assertOwnerOrAdmin(user, media.getStructureId());

        gridFsTemplate.delete(Query.query(Criteria.where("_id").is(toObjectId(media.getGridFsId()))));
        repository.delete(media);

        if (media.getType() == MediaType.IMAGE && media.isPrimaryImage()) {
            List<MediaFile> remaining = repository.findByStructureIdAndTypeOrderByPrimaryImageDescUploadedAtDesc(
                    media.getStructureId(), MediaType.IMAGE);
            if (!remaining.isEmpty()) {
                MediaFile nextPrimary = remaining.get(0);
                nextPrimary.setPrimaryImage(true);
                repository.save(nextPrimary);
            }
        }
        if (media.getType() == MediaType.DOCUMENT) {
            notifyRevalidationIfNeeded(user);
        }
    }

    private MediaFile storeInGridFs(UUID structureId, UUID ownerUserId, MediaType type,
                                    FileMagicValidator.ValidatedMedia valid, boolean primaryImage) {
        DBObject meta = new BasicDBObject();
        meta.put("structureId", structureId.toString());
        meta.put("ownerUserId", ownerUserId.toString());
        meta.put("type", type.name());

        ObjectId gridId = gridFsTemplate.store(
                new ByteArrayInputStream(valid.bytes()),
                valid.safeFilename(),
                valid.detectedContentType(),
                meta);

        MediaFile entity = new MediaFile(
                UUID.randomUUID().toString(),
                structureId,
                ownerUserId,
                type,
                valid.safeFilename(),
                valid.detectedContentType(),
                valid.bytes().length,
                gridId.toHexString(),
                primaryImage,
                LocalDateTime.now());
        return repository.save(entity);
    }

    private void notifyRevalidationIfNeeded(AuthenticatedUser user) {
        if (user != null && "BENEFICIARY".equals(user.role()) && !"PENDING".equals(user.structureStatus())) {
            authStructureClient.requestRevalidation();
        }
    }

    private MediaFile findOrThrow(String id) {
        return repository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Fichier introuvable"));
    }

    private static void assertOwnerOrAdmin(AuthenticatedUser user, UUID structureId) {
        if (user == null) {
            throw ApiException.unauthorized("Authentification requise");
        }
        if (!user.canAccessStructurePrivateMedia(structureId)) {
            throw ApiException.forbidden("Acces refuse : seuls la structure proprietaire et un administrateur sont autorises");
        }
    }

    private static ObjectId toObjectId(String hex) {
        if (hex == null || !ObjectId.isValid(hex)) {
            throw ApiException.notFound("Identifiant GridFS invalide");
        }
        return new ObjectId(hex);
    }
}
