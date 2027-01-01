package com.madrassa.media.repository;

import com.madrassa.media.model.MediaFile;
import com.madrassa.media.model.MediaOwnerType;
import com.madrassa.media.model.MediaType;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.UUID;

public interface MediaFileRepository extends MongoRepository<MediaFile, String> {

    List<MediaFile> findByStructureIdOrderByPrimaryImageDescUploadedAtDesc(UUID structureId);

    List<MediaFile> findByStructureIdAndTypeOrderByPrimaryImageDescUploadedAtDesc(UUID structureId, MediaType type);

    long countByStructureIdAndType(UUID structureId, MediaType type);

    List<MediaFile> findByOwnerTypeAndTargetIdOrderByPrimaryImageDescUploadedAtDesc(MediaOwnerType ownerType, UUID targetId);

    long countByOwnerTypeAndTargetId(MediaOwnerType ownerType, UUID targetId);
}
