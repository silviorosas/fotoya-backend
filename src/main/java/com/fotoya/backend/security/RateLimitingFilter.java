package com.fotoya.backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fotoya.backend.dto.ApiResponseDto;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final int MAX_BUCKETS_PER_CATEGORY = 10_000;

    private final ObjectMapper objectMapper;

    // Cache LRU acotado por IP y categoría para prevenir ataques OOM (agotamiento de RAM)
    private final Map<String, Bucket> authBuckets = createBoundedLruMap();
    private final Map<String, Bucket> checkoutDownloadBuckets = createBoundedLruMap();
    private final Map<String, Bucket> generalBuckets = createBoundedLruMap();

    private static Map<String, Bucket> createBoundedLruMap() {
        return Collections.synchronizedMap(new LinkedHashMap<>(128, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Bucket> eldest) {
                return size() > MAX_BUCKETS_PER_CATEGORY;
            }
        });
    }

    public RateLimitingFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // Skip CORS pre-flight requests
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String clientIp = resolveClientIp(request);

        Bucket targetBucket = null;

        // Categorize request according to security rules
        if (path.contains("/api/v1/auth") || path.contains("/unlock")) {
            // Strict: max 5 requests per minute
            targetBucket = getOrCreateBucket(authBuckets, clientIp, 5, Duration.ofMinutes(1));
        } else if (path.contains("/api/v1/orders/checkout") || path.contains("/download")) {
            // Checkout & Download: max 15 requests per minute
            targetBucket = getOrCreateBucket(checkoutDownloadBuckets, clientIp, 15, Duration.ofMinutes(1));
        } else if (path.startsWith("/api/")) {
            // General public endpoints: max 60 requests per minute
            targetBucket = getOrCreateBucket(generalBuckets, clientIp, 60, Duration.ofMinutes(1));
        }

        if (targetBucket != null) {
            if (!targetBucket.tryConsume(1)) {
                sendRateLimitExceededResponse(response);
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private Bucket getOrCreateBucket(Map<String, Bucket> cache, String clientIp, int capacity, Duration duration) {
        synchronized (cache) {
            Bucket existing = cache.get(clientIp);
            if (existing != null) {
                return existing;
            }
            Bucket created = createBucket(capacity, duration);
            cache.put(clientIp, created);
            return created;
        }
    }

    private Bucket createBucket(int capacity, Duration duration) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(capacity)
                .refillGreedy(capacity, duration)
                .build();
        return Bucket.builder().addLimit(limit).build();
    }

    private String resolveClientIp(HttpServletRequest request) {
        // No confiar en X-Forwarded-For crudo (previene IP spoofing para evadir rate limit).
        // Detrás de proxies confiables (ej. Render), Spring Boot con forward-headers-strategy=native
        // resuelve de forma segura getRemoteAddr().
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr != null && !remoteAddr.isBlank()) ? remoteAddr : "unknown";
    }

    private void sendRateLimitExceededResponse(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Retry-After", "60");

        ApiResponseDto<Void> apiResponse = ApiResponseDto.error(
                "Límite de peticiones excedido (HTTP 429 Too Many Requests). Por favor espera un momento antes de reintentar."
        );

        response.getWriter().write(objectMapper.writeValueAsString(apiResponse));
    }
}
