package com.fotoya.backend.service;

import com.fotoya.backend.dto.AuthLoginRequestDto;
import com.fotoya.backend.dto.AuthRegisterRequestDto;
import com.fotoya.backend.dto.AuthResponseDto;

public interface AuthService {
    AuthResponseDto register(AuthRegisterRequestDto request);
    AuthResponseDto login(AuthLoginRequestDto request);
}
