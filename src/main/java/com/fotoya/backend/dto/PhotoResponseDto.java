package com.fotoya.backend.dto;

import com.fotoya.backend.model.Photo;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PhotoResponseDto {

    private Long id;
    private String title;
    private String description;
    private String photographerName;
    private String watermarkedUrl;
    private BigDecimal price;
    private Long albumId;
    private String albumAccessCode;
    private Integer width;
    private Integer height;
    private String format;
    private Long fileSizeBytes;
    private LocalDateTime createdAt;

    public PhotoResponseDto() {
    }

    public static PhotoResponseDto fromEntity(Photo photo) {
        PhotoResponseDto dto = new PhotoResponseDto();
        dto.setId(photo.getId());
        dto.setTitle(photo.getTitle());
        dto.setDescription(photo.getDescription());
        dto.setPhotographerName(photo.getPhotographerName());
        dto.setWatermarkedUrl(photo.getWatermarkedUrl());
        dto.setPrice(photo.getPrice());
        if (photo.getAlbum() != null) {
            dto.setAlbumId(photo.getAlbum().getId());
            dto.setAlbumAccessCode(photo.getAlbum().getAccessCode());
        }
        dto.setWidth(photo.getWidth());
        dto.setHeight(photo.getHeight());
        dto.setFormat(photo.getFormat());
        dto.setFileSizeBytes(photo.getFileSizeBytes());
        dto.setCreatedAt(photo.getCreatedAt());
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

    public String getWatermarkedUrl() {
        return watermarkedUrl;
    }

    public void setWatermarkedUrl(String watermarkedUrl) {
        this.watermarkedUrl = watermarkedUrl;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Long getAlbumId() {
        return albumId;
    }

    public void setAlbumId(Long albumId) {
        this.albumId = albumId;
    }

    public String getAlbumAccessCode() {
        return albumAccessCode;
    }

    public void setAlbumAccessCode(String albumAccessCode) {
        this.albumAccessCode = albumAccessCode;
    }

    public Integer getWidth() {
        return width;
    }

    public void setWidth(Integer width) {
        this.width = width;
    }

    public Integer getHeight() {
        return height;
    }

    public void setHeight(Integer height) {
        this.height = height;
    }

    public String getFormat() {
        return format;
    }

    public void setFormat(String format) {
        this.format = format;
    }

    public Long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public void setFileSizeBytes(Long fileSizeBytes) {
        this.fileSizeBytes = fileSizeBytes;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
