package com.fotoya.backend.controller;

import com.fotoya.backend.dto.ApiResponseDto;
import com.fotoya.backend.dto.AuthLoginRequestDto;
import com.fotoya.backend.dto.AuthRegisterRequestDto;
import com.fotoya.backend.dto.AuthResponseDto;
import com.fotoya.backend.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Registro de nuevo fotógrafo en la plataforma (requiere JWT de fotógrafo autenticado).
     * Retorna el token JWT listo para usar en peticiones subsiguientes.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @PostMapping("/register")
    public ResponseEntity<ApiResponseDto<AuthResponseDto>> register(@Valid @RequestBody AuthRegisterRequestDto request) {
        AuthResponseDto response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.ok("Fotógrafo registrado exitosamente", response));
    }

    /**
     * Inicio de sesión del fotógrafo.
     * Verifica credenciales y retorna el token JWT Bearer.
     */
    @PostMapping("/login")
    public ResponseEntity<ApiResponseDto<AuthResponseDto>> login(@Valid @RequestBody AuthLoginRequestDto request) {
        AuthResponseDto response = authService.login(request);
        return ResponseEntity.ok(ApiResponseDto.ok("Inicio de sesión exitoso", response));
    }
}
