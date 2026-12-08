package com.fotoya.backend.dto;

public class AlbumUnlockRequestDto {

    private String pin;

    public AlbumUnlockRequestDto() {
    }

    public AlbumUnlockRequestDto(String pin) {
        this.pin = pin;
    }

    public String getPin() {
        return pin;
    }

    public void setPin(String pin) {
        this.pin = pin;
    }
}
