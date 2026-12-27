package com.madrassa.media.dto;

import com.madrassa.media.model.MediaFile;
import com.madrassa.media.model.MediaType;

import java.time.LocalDateTime;
import java.util.UUID;

public record MediaFileResponse(
        String id,
        UUID structureId,
        MediaType type,
        String originalName,
        String contentType,
        long size,
        boolean primaryImage,
        LocalDateTime uploadedAt,
        String downloadUrl) {

    public static MediaFileResponse from(MediaFile m) {
        return new MediaFileResponse(
                m.getId(),
                m.getStructureId(),
                m.getType(),
                m.getOriginalName(),
                m.getContentType(),
                m.getSize(),
                m.isPrimaryImage(),
                m.getUploadedAt(),
                "/api/media/files/" + m.getId());
    }
}
