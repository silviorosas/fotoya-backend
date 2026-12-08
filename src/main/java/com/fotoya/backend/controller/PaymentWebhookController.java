package com.fotoya.backend.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fotoya.backend.dto.ApiResponseDto;
import com.fotoya.backend.dto.OrderResponseDto;
import com.fotoya.backend.service.MercadoPagoService;
import com.fotoya.backend.service.OrderService;
import com.mercadopago.resources.payment.Payment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentWebhookController {

    private static final Logger log = LoggerFactory.getLogger(PaymentWebhookController.class);

    private final MercadoPagoService mercadoPagoService;
    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    @Value("${mercadopago.webhook.secret:}")
    private String webhookSecret;

    public PaymentWebhookController(MercadoPagoService mercadoPagoService, OrderService orderService, ObjectMapper objectMapper) {
        this.mercadoPagoService = mercadoPagoService;
        this.orderService = orderService;
        this.objectMapper = objectMapper;
    }

    /**
     * Endpoint Webhook oficial que recibe las notificaciones de Mercado Pago (IPN y Webhook v2).
     * Valida de forma defensiva la firma HMAC-SHA256 (cuando el secreto está configurado)
     * y responde con confirmación neutra para evitar fugas de tokens en la respuesta.
     */
    @RequestMapping(value = "/webhook", method = {RequestMethod.POST, RequestMethod.GET})
    public ResponseEntity<ApiResponseDto<Object>> receiveWebhook(
            @RequestHeader(value = "x-signature", required = false) String xSignature,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId,
            @RequestParam(value = "topic", required = false) String topic,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "id", required = false) String queryId,
            @RequestParam(value = "data.id", required = false) String dataId,
            @RequestBody(required = false) String rawBody) {

        log.info("Webhook recibido. topic='{}', type='{}', id='{}', data.id='{}', rawBody={}",
                topic, type, queryId, dataId, rawBody);

        Map<String, Object> bodyMap = parseJsonBodyIfPresent(rawBody);

        String resolvedType = (type != null && !type.isBlank()) ? type : topic;
        String resolvedPaymentIdStr = resolvePaymentId(queryId, dataId, bodyMap);

        // Validación de seguridad HMAC-SHA256 si hay un secreto de webhook configurado en producción
        if (webhookSecret != null && !webhookSecret.isBlank()) {
            if (!isValidMercadoPagoSignature(xSignature, xRequestId, resolvedPaymentIdStr)) {
                log.warn("Rechazando webhook: firma HMAC-SHA256 inválida o ausente para id={}", resolvedPaymentIdStr);
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponseDto.error("Firma de webhook inválida o ausente."));
            }
        }

        if (resolvedPaymentIdStr != null && isPaymentNotification(resolvedType, bodyMap)) {
            try {
                Long paymentId = Long.parseLong(resolvedPaymentIdStr.trim());
                log.info("Consultando estado del pago {} en Mercado Pago...", paymentId);

                Payment payment = mercadoPagoService.getPaymentById(paymentId);
                String paymentStatus = payment.getStatus();
                String orderNumber = payment.getExternalReference();

                log.info("Pago {} verificado. Estado: '{}', Orden asociada: '{}'", paymentId, paymentStatus, orderNumber);

                if (orderNumber != null && !orderNumber.isBlank()) {
                    if ("approved".equalsIgnoreCase(paymentStatus)) {
                        OrderResponseDto creditedOrder = orderService.markOrderAsPaid(
                                orderNumber,
                                paymentId.toString(),
                                payment.getTransactionAmount(),
                                payment.getCurrencyId()
                        );
                        String maskedToken = creditedOrder.getDownloadToken() != null && creditedOrder.getDownloadToken().length() > 6
                                ? creditedOrder.getDownloadToken().substring(0, 6) + "***"
                                : "***";
                        log.info("¡Orden '{}' acreditada con éxito! Token generado internamente: {}",
                                orderNumber, maskedToken);
                    } else if ("rejected".equalsIgnoreCase(paymentStatus) || "cancelled".equalsIgnoreCase(paymentStatus)) {
                        orderService.markOrderAsFailed(orderNumber, paymentId.toString(), paymentStatus);
                        log.warn("Orden '{}' marcada con estado de pago '{}'", orderNumber, paymentStatus);
                    }
                }
            } catch (NumberFormatException e) {
                log.warn("ID de pago no numérico en webhook: {}", resolvedPaymentIdStr);
            } catch (Exception e) {
                log.error("Error al procesar notificación de pago en webhook: {}", e.getMessage(), e);
            }
        }

        // SEGURIDAD DEFENSIVA: Se retorna siempre un acuse de recibo neutro (HTTP 200 OK)
        // para confirmar recepción sin fugar tokens de descarga ni datos sensibles al originante
        return ResponseEntity.ok(ApiResponseDto.ok("Notificación procesada exitosamente", Map.of("status", "ok")));
    }

    /**
     * Endpoint de sincronización y verificación de pago con Mercado Pago.
     * Sincroniza el estado del pago con Mercado Pago y actualiza la orden en MySQL.
     * SEGURIDAD CRÍTICA (Anti-IDOR): Nunca expone tokens ni enlaces de descarga aquí.
     * La descarga se obtiene de forma segura a través de GET /api/v1/orders/{orderNumber}?email=...
     * Ejemplo: GET /api/v1/payments/verify/188733749042
     */
    @GetMapping("/verify/{paymentId}")
    public ResponseEntity<ApiResponseDto<Map<String, Object>>> verifyPaymentManually(@PathVariable Long paymentId) {
        log.info("Sincronización y verificación de pago ID: {}", paymentId);
        Payment payment = mercadoPagoService.getPaymentById(paymentId);
        String orderNumber = payment.getExternalReference();
        if (orderNumber == null || orderNumber.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponseDto.error("El pago no tiene una orden asociada en FotoYa."));
        }

        String paymentStatus = payment.getStatus();
        if ("approved".equalsIgnoreCase(paymentStatus)) {
            orderService.markOrderAsPaid(
                    orderNumber,
                    paymentId.toString(),
                    payment.getTransactionAmount(),
                    payment.getCurrencyId()
            );
            Map<String, Object> syncData = Map.of(
                    "status", "APPROVED",
                    "orderNumber", orderNumber,
                    "paymentId", paymentId.toString()
            );
            return ResponseEntity.ok(ApiResponseDto.ok("Pago acreditado y sincronizado con éxito.", syncData));
        } else {
            String normalizedStatus = ("cancelled".equalsIgnoreCase(paymentStatus) || "rejected".equalsIgnoreCase(paymentStatus))
                    ? paymentStatus.toUpperCase()
                    : "PENDING";
            if ("cancelled".equalsIgnoreCase(paymentStatus) || "rejected".equalsIgnoreCase(paymentStatus)) {
                orderService.markOrderAsFailed(orderNumber, paymentId.toString(), paymentStatus);
            }
            Map<String, Object> syncData = Map.of(
                    "status", normalizedStatus,
                    "orderNumber", orderNumber,
                    "paymentId", paymentId.toString()
            );
            return ResponseEntity.ok(ApiResponseDto.ok("Estado del pago sincronizado: " + paymentStatus, syncData));
        }
    }

    private Map<String, Object> parseJsonBodyIfPresent(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) {
            return null;
        }
        String trimmed = rawBody.trim();
        if (trimmed.startsWith("{")) {
            try {
                return objectMapper.readValue(trimmed, new TypeReference<Map<String, Object>>() {});
            } catch (Exception e) {
                log.debug("Cuerpo no es JSON estándar: {}", e.getMessage());
            }
        }
        return null;
    }

    private String resolvePaymentId(String queryId, String dataId, Map<String, Object> body) {
        if (dataId != null && !dataId.isBlank()) {
            return dataId;
        }
        if (queryId != null && !queryId.isBlank()) {
            return queryId;
        }
        if (body != null) {
            Object dataObj = body.get("data");
            if (dataObj instanceof Map<?, ?> dataMap) {
                Object idObj = dataMap.get("id");
                if (idObj != null) {
                    return idObj.toString();
                }
            }
            Object directId = body.get("id");
            if (directId != null) {
                return directId.toString();
            }
        }
        return null;
    }

    private boolean isPaymentNotification(String resolvedType, Map<String, Object> body) {
        // Si no se especificó tipo pero viene un ID numérico, asumimos que es una notificación de pago
        if (resolvedType == null || resolvedType.isBlank() || "payment".equalsIgnoreCase(resolvedType)) {
            return true;
        }
        if (body != null) {
            Object action = body.get("action");
            if (action != null && action.toString().toLowerCase().contains("payment")) {
                return true;
            }
            Object type = body.get("type");
            if (type != null && "payment".equalsIgnoreCase(type.toString())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Valida de manera criptográfica la firma HMAC-SHA256 del webhook de Mercado Pago
     * utilizando el secreto configurado en el panel de desarrolladores.
     * Implementa comparación en tiempo constante para evitar Timing Attacks.
     */
    private boolean isValidMercadoPagoSignature(String xSignature, String xRequestId, String dataId) {
        if (xSignature == null || xSignature.isBlank() || xRequestId == null || xRequestId.isBlank() || dataId == null || dataId.isBlank()) {
            return false;
        }

        try {
            String ts = null;
            String v1 = null;
            for (String part : xSignature.split(",")) {
                String[] kv = part.split("=", 2);
                if (kv.length == 2) {
                    if ("ts".equalsIgnoreCase(kv[0].trim())) {
                        ts = kv[1].trim();
                    } else if ("v1".equalsIgnoreCase(kv[0].trim())) {
                        v1 = kv[1].trim();
                    }
                }
            }

            if (ts == null || v1 == null) {
                return false;
            }

            // Validar timestamp contra ataques de repetición (tolerancia de 10 minutos = 600 segundos)
            long requestTs = Long.parseLong(ts);
            long currentTs = System.currentTimeMillis() / 1000L;
            if (Math.abs(currentTs - requestTs) > 600) {
                log.warn("Firma de webhook Mercado Pago expirada (desfase > 600s). ts: {}", ts);
                return false;
            }

            // Construcción del manifest según especificación oficial de Mercado Pago:
            // "id:[data.id];request-id:[x-request-id];ts:[ts];"
            String manifest = "id:" + dataId + ";request-id:" + xRequestId + ";ts:" + ts + ";";

            Mac hmac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            hmac.init(secretKey);
            byte[] hashBytes = hmac.doFinal(manifest.getBytes(StandardCharsets.UTF_8));

            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }
            String calculatedSignature = sb.toString();

            // Comparación en tiempo constante para mitigar ataques de temporización
            return MessageDigest.isEqual(
                    calculatedSignature.getBytes(StandardCharsets.UTF_8),
                    v1.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception e) {
            log.error("Error al validar firma criptográfica de Mercado Pago: {}", e.getMessage());
            return false;
        }
    }
}
