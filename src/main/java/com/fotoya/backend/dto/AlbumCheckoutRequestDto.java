package com.fotoya.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * DTO para la solicitud de compra de un álbum completo.
 * El comprador solo necesita su email y nombre; los photoIds se resuelven
 * internamente desde el álbum indicado en la URL.
 */
public class AlbumCheckoutRequestDto {

    @NotBlank(message = "El email del comprador es obligatorio")
    @Email(message = "El formato del email es inválido")
    private String buyerEmail;

    private String buyerName;

    public AlbumCheckoutRequestDto() {
    }

    public AlbumCheckoutRequestDto(String buyerEmail, String buyerName) {
        this.buyerEmail = buyerEmail;
        this.buyerName = buyerName;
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
}
