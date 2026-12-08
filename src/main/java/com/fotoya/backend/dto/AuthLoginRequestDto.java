package com.fotoya.backend.dto;

import jakarta.validation.constraints.NotBlank;

public class AuthLoginRequestDto {

    @NotBlank(message = "El usuario o email es obligatorio")
    private String username;

    @NotBlank(message = "La contraseña es obligatoria")
    private String password;

    public AuthLoginRequestDto() {
    }

    public AuthLoginRequestDto(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
