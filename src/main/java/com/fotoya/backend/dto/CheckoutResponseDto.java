package com.fotoya.backend.dto;

import com.fotoya.backend.model.OrderStatus;

import java.math.BigDecimal;

public class CheckoutResponseDto {

    private Long orderId;
    private String orderNumber;
    private BigDecimal totalAmount;
    private OrderStatus status;
    private String preferenceId;
    private String checkoutUrl;
    private String sandboxCheckoutUrl;
    private int itemCount;

    public CheckoutResponseDto() {
    }

    public CheckoutResponseDto(Long orderId, String orderNumber, BigDecimal totalAmount, OrderStatus status,
                               String preferenceId, String checkoutUrl, String sandboxCheckoutUrl, int itemCount) {
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.totalAmount = totalAmount;
        this.status = status;
        this.preferenceId = preferenceId;
        this.checkoutUrl = checkoutUrl;
        this.sandboxCheckoutUrl = sandboxCheckoutUrl;
        this.itemCount = itemCount;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public String getPreferenceId() {
        return preferenceId;
    }

    public void setPreferenceId(String preferenceId) {
        this.preferenceId = preferenceId;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public void setCheckoutUrl(String checkoutUrl) {
        this.checkoutUrl = checkoutUrl;
    }

    public String getSandboxCheckoutUrl() {
        return sandboxCheckoutUrl;
    }

    public void setSandboxCheckoutUrl(String sandboxCheckoutUrl) {
        this.sandboxCheckoutUrl = sandboxCheckoutUrl;
    }

    public int getItemCount() {
        return itemCount;
    }

    public void setItemCount(int itemCount) {
        this.itemCount = itemCount;
    }
}
