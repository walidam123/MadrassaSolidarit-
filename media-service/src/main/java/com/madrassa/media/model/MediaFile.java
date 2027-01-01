package com.madrassa.media.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.UUID;

@Document(collection = "media_files")
public class MediaFile {

    @Id
    private String id;

    @Indexed
    private MediaOwnerType ownerType = MediaOwnerType.STRUCTURE;

    @Indexed
    private UUID targetId;

    @Indexed
    private UUID structureId;

    private UUID ownerUserId;

    private MediaType type;

    private String originalName;

    private String contentType;

    private long size;

    private String gridFsId;

    private boolean primaryImage;

    private LocalDateTime uploadedAt;

    public MediaFile() {
    }

    public MediaFile(String id, UUID structureId, UUID ownerUserId, MediaType type,
                     String originalName, String contentType, long size,
                     String gridFsId, boolean primaryImage, LocalDateTime uploadedAt) {
        this(id, MediaOwnerType.STRUCTURE, structureId, structureId, ownerUserId, type,
                originalName, contentType, size, gridFsId, primaryImage, uploadedAt);
    }

    public MediaFile(String id, MediaOwnerType ownerType, UUID targetId, UUID structureId,
                     UUID ownerUserId, MediaType type, String originalName, String contentType,
                     long size, String gridFsId, boolean primaryImage, LocalDateTime uploadedAt) {
        this.id = id;
        this.ownerType = ownerType != null ? ownerType : MediaOwnerType.STRUCTURE;
        this.targetId = targetId != null ? targetId : structureId;
        this.structureId = structureId;
        this.ownerUserId = ownerUserId;
        this.type = type;
        this.originalName = originalName;
        this.contentType = contentType;
        this.size = size;
        this.gridFsId = gridFsId;
        this.primaryImage = primaryImage;
        this.uploadedAt = uploadedAt;
    }

    public MediaOwnerType resolvedOwnerType() {
        return ownerType != null ? ownerType : MediaOwnerType.STRUCTURE;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public MediaOwnerType getOwnerType() { return ownerType; }
    public void setOwnerType(MediaOwnerType ownerType) { this.ownerType = ownerType; }

    public UUID getTargetId() { return targetId; }
    public void setTargetId(UUID targetId) { this.targetId = targetId; }

    public UUID getStructureId() { return structureId; }
    public void setStructureId(UUID structureId) { this.structureId = structureId; }

    public UUID getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(UUID ownerUserId) { this.ownerUserId = ownerUserId; }

    public MediaType getType() { return type; }
    public void setType(MediaType type) { this.type = type; }

    public String getOriginalName() { return originalName; }
    public void setOriginalName(String originalName) { this.originalName = originalName; }

    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }

    public long getSize() { return size; }
    public void setSize(long size) { this.size = size; }

    public String getGridFsId() { return gridFsId; }
    public void setGridFsId(String gridFsId) { this.gridFsId = gridFsId; }

    public boolean isPrimaryImage() { return primaryImage; }
    public void setPrimaryImage(boolean primaryImage) { this.primaryImage = primaryImage; }

    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(LocalDateTime uploadedAt) { this.uploadedAt = uploadedAt; }
}
