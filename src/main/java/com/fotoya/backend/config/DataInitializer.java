package com.fotoya.backend.config;

import com.fotoya.backend.model.User;
import com.fotoya.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() == 0) {
            log.info("Base de datos sin usuarios. Creando fotógrafo administrador inicial por defecto...");
            User defaultPhotographer = new User(
                    "fotografo",
                    "fotografo@fotoya.com",
                    passwordEncoder.encode("FotoYa2026!"),
                    "Fotógrafo Demo FotoYa",
                    "ROLE_PHOTOGRAPHER"
            );
            userRepository.save(defaultPhotographer);
            log.info("Fotógrafo inicial creado: username='fotografo', pass='FotoYa2026!', email='fotografo@fotoya.com'");
        }
    }
}
