package com.fotoya.backend.service.impl;

import com.fotoya.backend.dto.AuthLoginRequestDto;
import com.fotoya.backend.dto.AuthRegisterRequestDto;
import com.fotoya.backend.dto.AuthResponseDto;
import com.fotoya.backend.exception.AlbumConflictException;
import com.fotoya.backend.model.User;
import com.fotoya.backend.repository.UserRepository;
import com.fotoya.backend.security.JwtUtils;
import com.fotoya.backend.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;

    public AuthServiceImpl(UserRepository userRepository,
                           PasswordEncoder passwordEncoder,
                           AuthenticationManager authenticationManager,
                           JwtUtils jwtUtils) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
    }

    @Override
    @Transactional
    public AuthResponseDto register(AuthRegisterRequestDto request) {
        String cleanUsername = request.getUsername().trim().toLowerCase();
        String cleanEmail = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsername(cleanUsername)) {
            throw new AlbumConflictException("El nombre de usuario '" + cleanUsername + "' ya está registrado.");
        }
        if (userRepository.existsByEmail(cleanEmail)) {
            throw new AlbumConflictException("El correo '" + cleanEmail + "' ya está registrado.");
        }

        User newUser = new User(
                cleanUsername,
                cleanEmail,
                passwordEncoder.encode(request.getPassword()),
                request.getFullName() != null ? request.getFullName().trim() : cleanUsername,
                "ROLE_PHOTOGRAPHER"
        );

        User savedUser = userRepository.save(newUser);
        log.info("Nuevo fotógrafo registrado exitosamente: username='{}', email='{}'", savedUser.getUsername(), savedUser.getEmail());

        String token = jwtUtils.generateToken(savedUser.getUsername(), savedUser.getRole());

        return new AuthResponseDto(
                token,
                savedUser.getUsername(),
                savedUser.getEmail(),
                savedUser.getFullName(),
                savedUser.getRole(),
                jwtUtils.getJwtExpirationMs()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponseDto login(AuthLoginRequestDto request) {
        String identifier = request.getUsername().trim();

        // Check if user exists
        User user = userRepository.findByUsernameOrEmail(identifier, identifier)
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas. Usuario o contraseña incorrectos."));

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getUsername(), request.getPassword())
        );

        log.info("Inicio de sesión exitoso para fotógrafo: username='{}'", user.getUsername());

        String token = jwtUtils.generateToken(user.getUsername(), user.getRole());

        return new AuthResponseDto(
                token,
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                jwtUtils.getJwtExpirationMs()
        );
    }
}
