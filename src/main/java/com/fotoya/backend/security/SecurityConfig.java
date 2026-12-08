package com.fotoya.backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fotoya.backend.dto.ApiResponseDto;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    private final UserDetailsServiceImpl userDetailsService;
    private final JwtAuthenticationEntryPoint unauthorizedHandler;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RateLimitingFilter rateLimitingFilter;
    private final CorsConfigurationSource corsConfigurationSource;
    private final ObjectMapper objectMapper;

    public SecurityConfig(UserDetailsServiceImpl userDetailsService,
                          JwtAuthenticationEntryPoint unauthorizedHandler,
                          JwtAuthenticationFilter jwtAuthenticationFilter,
                          RateLimitingFilter rateLimitingFilter,
                          CorsConfigurationSource corsConfigurationSource,
                          ObjectMapper objectMapper) {
        this.userDetailsService = userDetailsService;
        this.unauthorizedHandler = unauthorizedHandler;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.rateLimitingFilter = rateLimitingFilter;
        this.corsConfigurationSource = corsConfigurationSource;
        this.objectMapper = objectMapper;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, accessDeniedException) -> {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            ApiResponseDto<Void> errorResponse = ApiResponseDto.error(
                    "Acceso denegado: Se requieren permisos de fotógrafo (ROLE_PHOTOGRAPHER)."
            );
            response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
        };
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(unauthorizedHandler)
                        .accessDeniedHandler(accessDeniedHandler())
                )
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 1. Peticiones previas de CORS
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // 2. Endpoints de autenticación: login público, registro solo para fotógrafo autenticado
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register").hasRole("PHOTOGRAPHER")

                        // 3. RUTAS PROTEGIDAS CRÍTICAS (deben evaluarse antes de cualquier comodín público)
                        // Panel administrativo de órdenes
                        .requestMatchers(HttpMethod.GET, "/api/v1/orders/admin", "/api/v1/orders/admin/**").hasRole("PHOTOGRAPHER")
                        // Catálogo y gestión de fotos (solo fotógrafo)
                        .requestMatchers("/api/v1/photos/**").hasRole("PHOTOGRAPHER")
                        // Listado general de álbumes y operaciones de escritura sobre álbumes
                        .requestMatchers(HttpMethod.GET, "/api/v1/albums").hasRole("PHOTOGRAPHER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/albums", "/api/v1/albums/with-photos", "/api/v1/albums/*/photos/**").hasRole("PHOTOGRAPHER")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/albums/**").hasRole("PHOTOGRAPHER")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/albums/**").hasRole("PHOTOGRAPHER")

                        // 4. RUTAS PÚBLICAS DE CLIENTES / INVITADOS
                        // Galería de invitados por código y desbloqueo por PIN
                        .requestMatchers(HttpMethod.GET, "/api/v1/albums/code/{accessCode}").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/albums/code/{accessCode}/unlock").permitAll()
                        // Checkout de compras público (Guest Checkout)
                        .requestMatchers(HttpMethod.POST, "/api/v1/orders/checkout").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/orders/checkout/album/**").permitAll()
                        // Consulta de orden con número de orden específico (ORD-...) y buyer
                        .requestMatchers(HttpMethod.GET, "/api/v1/orders/ORD-*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/orders/buyer").permitAll()
                        // Webhooks y sincronización de pasarela de pago
                        .requestMatchers("/api/v1/payments/webhook").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/payments/verify/**").permitAll()
                        // Descarga de fotos con token
                        .requestMatchers(HttpMethod.GET, "/api/v1/orders/download/**").permitAll()

                        // 5. Todo lo demás requiere rol PHOTOGRAPHER
                        .anyRequest().hasRole("PHOTOGRAPHER")
                );

        http.authenticationProvider(authenticationProvider());
        http.addFilterBefore(rateLimitingFilter, UsernamePasswordAuthenticationFilter.class);
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
