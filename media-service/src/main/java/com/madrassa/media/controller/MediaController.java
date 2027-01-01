package com.madrassa.media.controller;

import com.madrassa.media.dto.MediaFileResponse;
import com.madrassa.media.dto.MediaSummaryResponse;
import com.madrassa.media.model.MediaFile;
import com.madrassa.media.model.MediaType;
import com.madrassa.media.security.AuthenticatedUser;
import com.madrassa.media.service.MediaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/media")
@Tag(name = "Medias & Justificatifs (GridFS)")
public class MediaController {

    private final MediaService mediaService;

    public MediaController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    @PostMapping(value = "/structures/{structureId}/images", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Depose une photo de structure (JPEG/PNG/WebP, max 5 Mo, max 6 photos)")
    public MediaFileResponse uploadImage(@PathVariable UUID structureId,
                                         @RequestPart("file") MultipartFile file,
                                         @AuthenticationPrincipal AuthenticatedUser user) {
        return mediaService.uploadImage(structureId, file, user);
    }

    @PostMapping(value = "/structures/{structureId}/documents", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Depose un justificatif PDF de structure (PDF authentique, max 10 Mo, max 5 fichiers)")
    public MediaFileResponse uploadDocument(@PathVariable UUID structureId,
                                            @RequestPart("file") MultipartFile file,
                                            @AuthenticationPrincipal AuthenticatedUser user) {
        return mediaService.uploadDocument(structureId, file, user);
    }

    @PostMapping(value = "/needs/{needId}/images", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Depose une image d'illustration pour un besoin scolaire (JPEG/PNG/WebP, max 5 Mo, max 3 images)")
    public MediaFileResponse uploadNeedImage(@PathVariable UUID needId,
                                             @RequestPart("file") MultipartFile file,
                                             @AuthenticationPrincipal AuthenticatedUser user) {
        return mediaService.uploadNeedImage(needId, file, user);
    }

    @GetMapping("/needs/{needId}")
    @Operation(summary = "Liste les images d'illustration d'un besoin scolaire (public)")
    public List<MediaFileResponse> listForNeed(@PathVariable UUID needId) {
        return mediaService.listForNeed(needId);
    }

    @PostMapping(value = "/donations/{donationId}/images", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Depose une photo pour un don materiel (JPEG/PNG/WebP, max 5 Mo, max 3 images)")
    public MediaFileResponse uploadDonationImage(@PathVariable UUID donationId,
                                                 @RequestPart("file") MultipartFile file,
                                                 @AuthenticationPrincipal AuthenticatedUser user) {
        return mediaService.uploadDonationImage(donationId, file, user);
    }

    @GetMapping("/donations/{donationId}")
    @Operation(summary = "Liste les photos d'un don materiel (public)")
    public List<MediaFileResponse> listForDonation(@PathVariable UUID donationId) {
        return mediaService.listForDonation(donationId);
    }

    @PatchMapping("/files/{id}/primary")
    @Operation(summary = "Definit une image comme photo principale de la structure")
    public MediaFileResponse markPrimary(@PathVariable String id,
                                         @AuthenticationPrincipal AuthenticatedUser user) {
        return mediaService.markPrimaryImage(id, user);
    }

    @GetMapping("/structures/{structureId}")
    @Operation(summary = "Liste les medias d'une structure (images publiques ; documents PDF visibles uniquement par le proprietaire et ADMIN)")
    public List<MediaFileResponse> listForStructure(@PathVariable UUID structureId,
                                                    @AuthenticationPrincipal AuthenticatedUser user) {
        return mediaService.listForStructure(structureId, user);
    }

    @GetMapping("/structures/{structureId}/summary")
    @Operation(summary = "Resume du nombre d'images et de justificatifs PDF d'une structure")
    public MediaSummaryResponse summary(@PathVariable UUID structureId) {
        return mediaService.summary(structureId);
    }

    @GetMapping("/files/{id}")
    @Operation(summary = "Telecharge ou affiche un media (image publique ; document PDF reserve au proprietaire et ADMIN)")
    public ResponseEntity<InputStreamResource> download(@PathVariable String id,
                                                        @AuthenticationPrincipal AuthenticatedUser user) {
        MediaService.DownloadedMedia downloaded = mediaService.download(id, user);
        MediaFile meta = downloaded.metadata();

        ContentDisposition disposition = ContentDisposition.inline()
                .filename(meta.getOriginalName(), StandardCharsets.UTF_8)
                .build();

        CacheControl cache = meta.getType() == MediaType.IMAGE
                ? CacheControl.maxAge(Duration.ofHours(1)).cachePublic()
                : CacheControl.noStore();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header(HttpHeaders.CONTENT_TYPE, meta.getContentType())
                .contentLength(meta.getSize())
                .cacheControl(cache)
                .body(downloaded.resource());
    }

    @DeleteMapping("/files/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprime une photo ou un justificatif PDF")
    public void delete(@PathVariable String id, @AuthenticationPrincipal AuthenticatedUser user) {
        mediaService.delete(id, user);
    }
}
