package com.fotoya.backend.dto;

import com.fotoya.backend.model.OrderItem;

import java.math.BigDecimal;

public class OrderItemResponseDto {

    private Long id;
    private Long photoId;
    private String photoTitle;
    private BigDecimal unitPrice;
    private String watermarkedUrl;

    public OrderItemResponseDto() {
    }

    public static OrderItemResponseDto fromEntity(OrderItem item) {
        OrderItemResponseDto dto = new OrderItemResponseDto();
        dto.setId(item.getId());
        if (item.getPhoto() != null) {
            dto.setPhotoId(item.getPhoto().getId());
            dto.setWatermarkedUrl(item.getPhoto().getWatermarkedUrl());
        }
        dto.setPhotoTitle(item.getPhotoTitle());
        dto.setUnitPrice(item.getUnitPrice());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getPhotoId() {
        return photoId;
    }

    public void setPhotoId(Long photoId) {
        this.photoId = photoId;
    }

    public String getPhotoTitle() {
        return photoTitle;
    }

    public void setPhotoTitle(String photoTitle) {
        this.photoTitle = photoTitle;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public String getWatermarkedUrl() {
        return watermarkedUrl;
    }

    public void setWatermarkedUrl(String watermarkedUrl) {
        this.watermarkedUrl = watermarkedUrl;
    }
}
