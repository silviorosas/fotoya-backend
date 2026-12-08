package com.fotoya.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class DownloadDetailsResponseDto {

    private String orderNumber;
    private String buyerEmail;
    private String buyerName;
    private BigDecimal totalAmount;
    private int photoCount;
    private LocalDateTime downloadExpiresAt;
    private boolean isExpired;
    private String downloadFileUrl;
    private List<DownloadItemDto> items = new ArrayList<>();

    public DownloadDetailsResponseDto() {
    }

    public static class DownloadItemDto {
        private Long photoId;
        private String title;
        private String format;
        private Long fileSizeBytes;
        private Integer width;
        private Integer height;

        public DownloadItemDto() {
        }

        public DownloadItemDto(Long photoId, String title, String format, Long fileSizeBytes, Integer width, Integer height) {
            this.photoId = photoId;
            this.title = title;
            this.format = format;
            this.fileSizeBytes = fileSizeBytes;
            this.width = width;
            this.height = height;
        }

        public Long getPhotoId() {
            return photoId;
        }

        public void setPhotoId(Long photoId) {
            this.photoId = photoId;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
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
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }

    public String getBuyerEmail() {
        return buyerEmail;
    }

    public void setBuyerEmail(String buyerEmail) {
        this.buyerEmail = buyerEmail;
    }

    public String getBuyerName() {
        return buyerName;
    }

    public void setBuyerName(String buyerName) {
        this.buyerName = buyerName;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public int getPhotoCount() {
        return photoCount;
    }

    public void setPhotoCount(int photoCount) {
        this.photoCount = photoCount;
    }

    public LocalDateTime getDownloadExpiresAt() {
        return downloadExpiresAt;
    }

    public void setDownloadExpiresAt(LocalDateTime downloadExpiresAt) {
        this.downloadExpiresAt = downloadExpiresAt;
    }

    public boolean isExpired() {
        return isExpired;
    }

    public void setExpired(boolean expired) {
        isExpired = expired;
    }

    public String getDownloadFileUrl() {
        return downloadFileUrl;
    }

    public void setDownloadFileUrl(String downloadFileUrl) {
        this.downloadFileUrl = downloadFileUrl;
    }

    public List<DownloadItemDto> getItems() {
        return items;
    }

    public void setItems(List<DownloadItemDto> items) {
        this.items = items;
    }
}
