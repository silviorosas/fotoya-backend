package com.fotoya.backend.controller;

import com.fotoya.backend.dto.ApiResponseDto;
import com.fotoya.backend.dto.DownloadDetailsResponseDto;
import com.fotoya.backend.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/v1/orders/download")
public class DownloadController {

    private final OrderService orderService;

    public DownloadController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * Endpoint para consultar los detalles y metadatos del paquete de fotos antes de descargarlo.
     * Sanitizado: Máscara de email y nombre para no exponer datos PII del comprador (A-01).
     */
    @GetMapping("/{downloadToken}/details")
    public ResponseEntity<ApiResponseDto<DownloadDetailsResponseDto>> getDownloadDetails(
            @PathVariable String downloadToken) {

        DownloadDetailsResponseDto details = orderService.getDownloadDetails(downloadToken);
        return ResponseEntity.ok(ApiResponseDto.ok("Detalles de descarga obtenidos", details));
    }

    /**
     * Endpoint seguro para descargar las fotografías originales sin marca de agua.
     * StreamingResponseBody de alto rendimiento sin buffers intermedios en memoria RAM (C-02).
     * Transfiere directamente desde Cloudinary hacia la respuesta HTTP y registra auditoría.
     */
    @GetMapping("/{downloadToken}")
    public ResponseEntity<StreamingResponseBody> downloadOrderFile(
            @PathVariable String downloadToken,
            HttpServletRequest request) {

        String fileName = orderService.getDownloadFileName(downloadToken);
        String contentType = orderService.getDownloadContentType(downloadToken);
        String clientIp = resolveClientIp(request);
        String userAgent = request.getHeader("User-Agent");

        StreamingResponseBody stream = outputStream -> {
            orderService.streamOrderFile(downloadToken, outputStream, clientIp, userAgent);
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, must-revalidate")
                .contentType(MediaType.parseMediaType(contentType))
                .body(stream);
    }

    private String resolveClientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
