package com.fotoya.backend.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 64)
    private String orderNumber;

    @Column(name = "buyer_email", nullable = false, length = 150)
    private String buyerEmail;

    @Column(name = "buyer_name", length = 100)
    private String buyerName;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(name = "mp_preference_id", length = 100)
    private String mercadopagoPreferenceId;

    @Column(name = "mp_payment_id", length = 100)
    private String mercadopagoPaymentId;

    @Column(name = "download_token", unique = true, length = 64)
    private String downloadToken;

    @Column(name = "download_expires_at")
    private LocalDateTime downloadExpiresAt;

    @Column(name = "download_count", nullable = false)
    private Integer downloadCount = 0;

    @Column(name = "max_downloads", nullable = false)
    private Integer maxDownloads = 10;

    @Column(name = "last_download_ip", length = 60)
    private String lastDownloadIp;

    @Column(name = "last_download_user_agent", length = 300)
    private String lastDownloadUserAgent;

    @Column(name = "last_downloaded_at")
    private LocalDateTime lastDownloadedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Order() {
    }

    public Order(String orderNumber, String buyerEmail, String buyerName, BigDecimal totalAmount) {
        this.orderNumber = orderNumber;
        this.buyerEmail = buyerEmail;
        this.buyerName = buyerName;
        this.totalAmount = totalAmount;
        this.status = OrderStatus.PENDING;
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

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    public void removeItem(OrderItem item) {
        items.remove(item);
        item.setOrder(null);
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public String getMercadopagoPreferenceId() {
        return mercadopagoPreferenceId;
    }

    public void setMercadopagoPreferenceId(String mercadopagoPreferenceId) {
        this.mercadopagoPreferenceId = mercadopagoPreferenceId;
    }

    public String getMercadopagoPaymentId() {
        return mercadopagoPaymentId;
    }

    public void setMercadopagoPaymentId(String mercadopagoPaymentId) {
        this.mercadopagoPaymentId = mercadopagoPaymentId;
    }

    public String getDownloadToken() {
        return downloadToken;
    }

    public void setDownloadToken(String downloadToken) {
        this.downloadToken = downloadToken;
    }

    public LocalDateTime getDownloadExpiresAt() {
        return downloadExpiresAt;
    }

    public void setDownloadExpiresAt(LocalDateTime downloadExpiresAt) {
        this.downloadExpiresAt = downloadExpiresAt;
    }

    public Integer getDownloadCount() {
        return downloadCount != null ? downloadCount : 0;
    }

    public void setDownloadCount(Integer downloadCount) {
        this.downloadCount = downloadCount;
    }

    public Integer getMaxDownloads() {
        return maxDownloads != null ? maxDownloads : 10;
    }

    public void setMaxDownloads(Integer maxDownloads) {
        this.maxDownloads = maxDownloads;
    }

    public String getLastDownloadIp() {
        return lastDownloadIp;
    }

    public void setLastDownloadIp(String lastDownloadIp) {
        this.lastDownloadIp = lastDownloadIp;
    }

    public String getLastDownloadUserAgent() {
        return lastDownloadUserAgent;
    }

    public void setLastDownloadUserAgent(String lastDownloadUserAgent) {
        this.lastDownloadUserAgent = lastDownloadUserAgent;
    }

    public LocalDateTime getLastDownloadedAt() {
        return lastDownloadedAt;
    }

    public void setLastDownloadedAt(LocalDateTime lastDownloadedAt) {
        this.lastDownloadedAt = lastDownloadedAt;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public void setItems(List<OrderItem> items) {
        this.items = items;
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
