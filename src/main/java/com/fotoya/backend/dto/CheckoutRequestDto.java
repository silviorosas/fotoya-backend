package com.fotoya.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public class CheckoutRequestDto {

    @NotBlank(message = "El email del comprador es obligatorio")
    @Email(message = "El formato del email es inválido")
    private String buyerEmail;

    private String buyerName;

    @NotEmpty(message = "Debes seleccionar al menos una foto para comprar")
    private List<Long> photoIds;

    public CheckoutRequestDto() {
    }

    public CheckoutRequestDto(String buyerEmail, String buyerName, List<Long> photoIds) {
        this.buyerEmail = buyerEmail;
        this.buyerName = buyerName;
        this.photoIds = photoIds;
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

    public List<Long> getPhotoIds() {
        return photoIds;
    }

    public void setPhotoIds(List<Long> photoIds) {
        this.photoIds = photoIds;
    }
}
