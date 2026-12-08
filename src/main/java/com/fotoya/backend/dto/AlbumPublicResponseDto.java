package com.fotoya.backend.dto;

import com.fotoya.backend.model.Album;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class AlbumPublicResponseDto {

    private String title;
    private String description;
    private String photographerName;
    private String accessCode;
    private String shareUrl;
    private BigDecimal defaultPhotoPrice;
    private String coverPhotoUrl;
    private int photoCount;
    private boolean isLocked;
    private List<PhotoPublicResponseDto> photos = new ArrayList<>();
    private LocalDateTime createdAt;

    public AlbumPublicResponseDto() {
    }

    public static AlbumPublicResponseDto fromEntity(Album album, boolean isLocked) {
        AlbumPublicResponseDto dto = new AlbumPublicResponseDto();
        dto.setTitle(album.getTitle());
        dto.setDescription(album.getDescription());
        dto.setPhotographerName(album.getPhotographerName());
        dto.setAccessCode(album.getAccessCode());
        dto.setShareUrl("/galeria/" + album.getAccessCode());
        dto.setDefaultPhotoPrice(album.getDefaultPhotoPrice());
        dto.setCoverPhotoUrl(album.getCoverPhotoUrl());
        dto.setPhotoCount(album.getPhotos() != null ? album.getPhotos().size() : 0);
        dto.setLocked(isLocked);
        dto.setCreatedAt(album.getCreatedAt());

        if (!isLocked && album.getPhotos() != null) {
            dto.setPhotos(album.getPhotos().stream()
                    .map(PhotoPublicResponseDto::fromEntity)
                    .collect(Collectors.toList()));
        } else {
            dto.setPhotos(new ArrayList<>());
        }

        return dto;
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

    public boolean isLocked() {
        return isLocked;
    }

    public void setLocked(boolean locked) {
        isLocked = locked;
    }

    public List<PhotoPublicResponseDto> getPhotos() {
        return photos;
    }

    public void setPhotos(List<PhotoPublicResponseDto> photos) {
        this.photos = photos;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
