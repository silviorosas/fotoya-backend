package com.fotoya.backend.dto;

import com.fotoya.backend.model.Album;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class AlbumResponseDto {

    private Long id;
    private String title;
    private String description;
    private String photographerName;
    private String accessCode;
    private String shareUrl;
    private BigDecimal defaultPhotoPrice;
    private String coverPhotoUrl;
    private int photoCount;
    private boolean hasPin;
    private List<PhotoResponseDto> photos = new ArrayList<>();
    private LocalDateTime createdAt;

    public AlbumResponseDto() {
    }

    public static AlbumResponseDto fromEntity(Album album, boolean includePhotos) {
        AlbumResponseDto dto = new AlbumResponseDto();
        dto.setId(album.getId());
        dto.setTitle(album.getTitle());
        dto.setDescription(album.getDescription());
        dto.setPhotographerName(album.getPhotographerName());
        dto.setAccessCode(album.getAccessCode());
        dto.setShareUrl("/galeria/" + album.getAccessCode());
        dto.setDefaultPhotoPrice(album.getDefaultPhotoPrice());
        dto.setCoverPhotoUrl(album.getCoverPhotoUrl());
        dto.setPhotoCount(album.getPhotos() != null ? album.getPhotos().size() : 0);
        dto.setHasPin(album.getPin() != null && !album.getPin().isBlank());
        dto.setCreatedAt(album.getCreatedAt());

        if (includePhotos && album.getPhotos() != null) {
            dto.setPhotos(album.getPhotos().stream()
                    .map(PhotoResponseDto::fromEntity)
                    .collect(Collectors.toList()));
        }
        return dto;
    }

    /**
     * Construye el DTO inyectando directamente una lista de PhotoResponseDto ya calculada.
     * Usado cuando JPA no puede refrescar la colección dentro de la misma transacción
     * (caché de primer nivel), evitando el bug de photoCount:0 / photos:[].
     */
    public static AlbumResponseDto fromEntityWithPhotoDtos(Album album, List<PhotoResponseDto> photoDtos) {
        AlbumResponseDto dto = new AlbumResponseDto();
        dto.setId(album.getId());
        dto.setTitle(album.getTitle());
        dto.setDescription(album.getDescription());
        dto.setPhotographerName(album.getPhotographerName());
        dto.setAccessCode(album.getAccessCode());
        dto.setShareUrl("/galeria/" + album.getAccessCode());
        dto.setDefaultPhotoPrice(album.getDefaultPhotoPrice());
        dto.setCoverPhotoUrl(album.getCoverPhotoUrl());
        dto.setHasPin(album.getPin() != null && !album.getPin().isBlank());
        dto.setCreatedAt(album.getCreatedAt());

        List<PhotoResponseDto> safeList = (photoDtos != null) ? photoDtos : new ArrayList<>();
        if ((dto.getCoverPhotoUrl() == null || dto.getCoverPhotoUrl().isBlank()) && !safeList.isEmpty()) {
            dto.setCoverPhotoUrl(safeList.get(0).getWatermarkedUrl());
        }
        dto.setPhotos(safeList);
        dto.setPhotoCount(safeList.size());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getPhotographerName() {
        return photographerName;
    }

    public void setPhotographerName(String photographerName) {
        this.photographerName = photographerName;
    }

    public String getAccessCode() {
        return accessCode;
    }

    public void setAccessCode(String accessCode) {
        this.accessCode = accessCode;
    }

    public String getShareUrl() {
        return shareUrl;
    }

    public void setShareUrl(String shareUrl) {
        this.shareUrl = shareUrl;
    }

    public BigDecimal getDefaultPhotoPrice() {
        return defaultPhotoPrice;
    }

    public void setDefaultPhotoPrice(BigDecimal defaultPhotoPrice) {
        this.defaultPhotoPrice = defaultPhotoPrice;
    }

    public String getCoverPhotoUrl() {
        return coverPhotoUrl;
    }

    public void setCoverPhotoUrl(String coverPhotoUrl) {
        this.coverPhotoUrl = coverPhotoUrl;
    }

    public int getPhotoCount() {
        return photoCount;
    }

    public void setPhotoCount(int photoCount) {
        this.photoCount = photoCount;
    }

    public boolean isHasPin() {
        return hasPin;
    }

    public void setHasPin(boolean hasPin) {
        this.hasPin = hasPin;
    }

    public List<PhotoResponseDto> getPhotos() {
        return photos;
    }

    public void setPhotos(List<PhotoResponseDto> photos) {
        this.photos = photos;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
