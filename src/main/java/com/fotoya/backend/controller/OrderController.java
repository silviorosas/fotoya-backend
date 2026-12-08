package com.fotoya.backend.controller;

import com.fotoya.backend.dto.AlbumCheckoutRequestDto;
import com.fotoya.backend.dto.AlbumCheckoutResponseDto;
import com.fotoya.backend.dto.ApiResponseDto;
import com.fotoya.backend.dto.CheckoutRequestDto;
import com.fotoya.backend.dto.CheckoutResponseDto;
import com.fotoya.backend.dto.OrderResponseDto;
import com.fotoya.backend.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * Endpoint para procesar el carrito de compras y generar el Checkout Pro de Mercado Pago.
     * Recibe los photoIds y el correo del comprador.
     * Retorna el número de orden y la URL de pago de Mercado Pago (init_point).
     */
    @PostMapping("/checkout")
    public ResponseEntity<ApiResponseDto<CheckoutResponseDto>> processCheckout(
            @Valid @RequestBody CheckoutRequestDto requestDto) {

        CheckoutResponseDto checkoutResponse = orderService.processCheckout(requestDto);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.ok("Preferencia de pago creada con éxito en Mercado Pago. Redirigiendo al checkout.", checkoutResponse));
    }

    /**
     * Endpoint para comprar un álbum completo con 10% de descuento automático.
     * Toma todas las fotos del álbum indicado por accessCode sin necesidad de especificar photoIds.
     */
    @PostMapping("/checkout/album/{accessCode}")
    public ResponseEntity<ApiResponseDto<AlbumCheckoutResponseDto>> processAlbumCheckout(
            @PathVariable String accessCode,
            @Valid @RequestBody AlbumCheckoutRequestDto requestDto) {

        AlbumCheckoutResponseDto checkoutResponse = orderService.processAlbumCheckout(accessCode, requestDto);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.ok("Preferencia de pago para álbum creada con 10% de descuento. Redirigiendo al checkout.", checkoutResponse));
    }

    /**
     * Consulta el estado y detalle de una orden por su número de orden (ej: ORD-20261109-A8F123).
     * M-02 (Doble Factor Estricto en consulta de compras):
     * Exige obligatoriamente Email + orderNumber juntos. Si el email no coincide, rechaza con HTTP 403.
     */
    @GetMapping("/{orderNumber}")
    public ResponseEntity<ApiResponseDto<OrderResponseDto>> getOrderByOrderNumber(
            @PathVariable String orderNumber,
            @RequestParam(value = "email", required = false) String email) {

        if (email == null || email.isBlank()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponseDto.error("Acceso denegado: Se requiere el parámetro ?email=... del comprador para consultar la orden (Doble Factor)."));
        }

        OrderResponseDto order = orderService.getOrderByOrderNumber(orderNumber);

        if (order == null || !email.trim().equalsIgnoreCase(order.getBuyerEmail())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponseDto.error("Acceso denegado: El email proporcionado no coincide con el registrado en esta orden."));
        }

        // Validación positiva de 2 factores: entregamos los detalles oficiales
        if (order.getDownloadToken() != null && (order.getDownloadUrl() == null || order.getDownloadUrl().isBlank())) {
            order.setDownloadUrl("/api/v1/orders/download/" + order.getDownloadToken());
        }

        return ResponseEntity.ok(ApiResponseDto.ok("Orden encontrada", order));
    }

    /**
     * Consulta de orden por email del comprador exigiendo doble factor (?email=...&orderNumber=...).
     */
    @GetMapping("/buyer")
    public ResponseEntity<ApiResponseDto<OrderResponseDto>> getOrdersByBuyerEmail(
            @RequestParam("email") String email,
            @RequestParam("orderNumber") String orderNumber) {

        if (email == null || email.isBlank() || orderNumber == null || orderNumber.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDto.error("Se requieren conjuntamente los parámetros 'email' y 'orderNumber'."));
        }

        OrderResponseDto order = orderService.getOrderByOrderNumber(orderNumber);
        if (order == null || !email.trim().equalsIgnoreCase(order.getBuyerEmail())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponseDto.error("Acceso denegado: El email y número de orden no coinciden."));
        }

        return ResponseEntity.ok(ApiResponseDto.ok("Orden verificada con éxito", order));
    }

    /**
     * Panel de administración de ventas y órdenes (exclusivo para ROLE_PHOTOGRAPHER vía JWT).
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @GetMapping("/admin")
    public ResponseEntity<ApiResponseDto<List<OrderResponseDto>>> getAllOrdersForAdmin() {
        List<OrderResponseDto> orders = orderService.getAllOrdersForAdmin();
        return ResponseEntity.ok(ApiResponseDto.ok("Listado completo de órdenes para administración", orders));
    }
}
