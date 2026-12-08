package com.fotoya.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public class AlbumCreateRequestDto {

    @NotBlank(message = "El título del álbum es obligatorio")
    @Size(max = 150, message = "El título no puede superar los 150 caracteres")
    private String title;

    private String description;

    @NotBlank(message = "El nombre del fotógrafo es obligatorio")
    @Size(max = 100, message = "El nombre del fotógrafo no puede superar los 100 caracteres")
    private String photographerName;

    @Size(max = 100, message = "El código de acceso no puede superar los 100 caracteres")
    private String accessCode;

    private BigDecimal defaultPhotoPrice;

    @Size(max = 50, message = "El PIN no puede superar los 50 caracteres")
    private String pin;

    public AlbumCreateRequestDto() {
    }

    public AlbumCreateRequestDto(String title, String description, String photographerName, String accessCode, BigDecimal defaultPhotoPrice) {
        this.title = title;
        this.description = description;
        this.photographerName = photographerName;
        this.accessCode = accessCode;
        this.defaultPhotoPrice = defaultPhotoPrice;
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

    public BigDecimal getDefaultPhotoPrice() {
        return defaultPhotoPrice;
    }

    public void setDefaultPhotoPrice(BigDecimal defaultPhotoPrice) {
        this.defaultPhotoPrice = defaultPhotoPrice;
    }

    public String getPin() {
        return pin;
    }

    public void setPin(String pin) {
        this.pin = pin;
    }
}
