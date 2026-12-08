package com.fotoya.backend.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "photos")
public class Photo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "photographer_name", length = 100)
    private String photographerName;

    @Column(name = "original_url", nullable = false, length = 500)
    private String originalUrl;

    @Column(name = "watermarked_url", nullable = false, length = 750)
    private String watermarkedUrl;

    @Column(name = "cloudinary_public_id", nullable = false, length = 250)
    private String cloudinaryPublicId;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "content_type", length = 50)
    private String contentType;

    @Column(name = "image_format", length = 20)
    private String format;

    private Integer width;

    private Integer height;

    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "album_id")
    private Album album;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Photo() {
    }

    public Photo(String title, String description, String photographerName, String originalUrl,
                 String watermarkedUrl, String cloudinaryPublicId, Long fileSizeBytes,
                 String contentType, String format, Integer width, Integer height) {
        this(title, description, photographerName, originalUrl, watermarkedUrl, cloudinaryPublicId,
             fileSizeBytes, contentType, format, width, height, null, null);
    }

    public Photo(String title, String description, String photographerName, String originalUrl,
                 String watermarkedUrl, String cloudinaryPublicId, Long fileSizeBytes,
                 String contentType, String format, Integer width, Integer height,
                 BigDecimal price, Album album) {
        this.title = title;
        this.description = description;
        this.photographerName = photographerName;
        this.originalUrl = originalUrl;
        this.watermarkedUrl = watermarkedUrl;
        this.cloudinaryPublicId = cloudinaryPublicId;
        this.fileSizeBytes = fileSizeBytes;
        this.contentType = contentType;
        this.format = format;
        this.width = width;
        this.height = height;
        this.price = price;
        this.album = album;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    // Getters and Setters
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

    public String getOriginalUrl() {
        return originalUrl;
    }

    public void setOriginalUrl(String originalUrl) {
        this.originalUrl = originalUrl;
    }

    public String getWatermarkedUrl() {
        return watermarkedUrl;
    }

    public void setWatermarkedUrl(String watermarkedUrl) {
        this.watermarkedUrl = watermarkedUrl;
    }

    public String getCloudinaryPublicId() {
        return cloudinaryPublicId;
    }

    public void setCloudinaryPublicId(String cloudinaryPublicId) {
        this.cloudinaryPublicId = cloudinaryPublicId;
    }

    public Long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public void setFileSizeBytes(Long fileSizeBytes) {
        this.fileSizeBytes = fileSizeBytes;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public String getFormat() {
        return format;
    }

    public void setFormat(String format) {
        this.format = format;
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

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Album getAlbum() {
        return album;
    }

    public void setAlbum(Album album) {
        this.album = album;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
