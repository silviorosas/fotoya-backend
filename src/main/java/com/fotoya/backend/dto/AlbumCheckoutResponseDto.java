package com.fotoya.backend.dto;

import com.fotoya.backend.model.OrderStatus;

import java.math.BigDecimal;

/**
 * DTO de respuesta para el checkout de un álbum completo.
 * Extiende la información del checkout normal con el desglose del descuento aplicado.
 */
public class AlbumCheckoutResponseDto extends CheckoutResponseDto {

    private String albumTitle;
    private String accessCode;
    private int photoCount;
    private BigDecimal subtotal;
    private BigDecimal discountPercent;
    private BigDecimal discountAmount;

    public AlbumCheckoutResponseDto() {
    }

    public AlbumCheckoutResponseDto(Long orderId, String orderNumber, BigDecimal totalAmount, OrderStatus status,
                                    String preferenceId, String checkoutUrl, String sandboxCheckoutUrl, int itemCount,
                                    String albumTitle, String accessCode, int photoCount,
                                    BigDecimal subtotal, BigDecimal discountPercent, BigDecimal discountAmount) {
        super(orderId, orderNumber, totalAmount, status, preferenceId, checkoutUrl, sandboxCheckoutUrl, itemCount);
        this.albumTitle = albumTitle;
        this.accessCode = accessCode;
        this.photoCount = photoCount;
        this.subtotal = subtotal;
        this.discountPercent = discountPercent;
        this.discountAmount = discountAmount;
    }

    public String getAlbumTitle() {
        return albumTitle;
    }

    public void setAlbumTitle(String albumTitle) {
        this.albumTitle = albumTitle;
    }

    public String getAccessCode() {
        return accessCode;
    }

    public void setAccessCode(String accessCode) {
        this.accessCode = accessCode;
    }

    public int getPhotoCount() {
        return photoCount;
    }

    public void setPhotoCount(int photoCount) {
        this.photoCount = photoCount;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = subtotal;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent;
    }

    public void setDiscountPercent(BigDecimal discountPercent) {
        this.discountPercent = discountPercent;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
    }
}
