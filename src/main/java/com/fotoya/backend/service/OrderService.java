package com.fotoya.backend.service;

import com.fotoya.backend.dto.AlbumCheckoutRequestDto;
import com.fotoya.backend.dto.AlbumCheckoutResponseDto;
import com.fotoya.backend.dto.CheckoutRequestDto;
import com.fotoya.backend.dto.CheckoutResponseDto;
import com.fotoya.backend.dto.DownloadDetailsResponseDto;
import com.fotoya.backend.dto.OrderResponseDto;

import java.math.BigDecimal;
import java.util.List;

public interface OrderService {

    /**
     * Procesa la compra de un álbum completo con 10% de descuento fijo sobre el subtotal.
     * Toma automáticamente todos los photoIds del álbum identificado por su accessCode.
     */
    AlbumCheckoutResponseDto processAlbumCheckout(String accessCode, AlbumCheckoutRequestDto requestDto);

    /**
     * Procesa la compra de un conjunto de fotos (carrito).
     * Valida precios en el backend, genera la orden en MySQL e invoca a Mercado Pago
     * para obtener la preferencia y el enlace de pago seguro (init_point).
     */
    CheckoutResponseDto processCheckout(CheckoutRequestDto requestDto);

    /**
     * Obtiene los detalles de una orden por su ID interno.
     */
    OrderResponseDto getOrderById(Long id);

    /**
     * Obtiene los detalles de una orden por su número de orden público (ej: ORD-20261109-XYZ123).
     */
    OrderResponseDto getOrderByOrderNumber(String orderNumber);

    /**
     * Lista todas las órdenes asociadas al correo de un comprador.
     */
    List<OrderResponseDto> getOrdersByBuyerEmail(String buyerEmail);

    /**
     * Marca una orden como aprobada tras recibir la confirmación de pago de Mercado Pago.
     * Genera el token criptográfico seguro de descarga y define el tiempo de expiración (48h).
     */
    OrderResponseDto markOrderAsPaid(String orderNumber, String mpPaymentId);

    /**
     * Marca una orden como aprobada validando estrictamente que el monto pagado sea >= totalAmount
     * y que la moneda coincida con la configurada en la plataforma.
     */
    OrderResponseDto markOrderAsPaid(String orderNumber, String mpPaymentId, BigDecimal paidAmount, String paidCurrency);

    /**
     * Marca una orden como rechazada o cancelada tras recibir notificación de Mercado Pago.
     */
    OrderResponseDto markOrderAsFailed(String orderNumber, String mpPaymentId, String failureStatus);

    /**
     * Obtiene los detalles y metadatos de las fotos listas para descargar mediante el token seguro.
     */
    DownloadDetailsResponseDto getDownloadDetails(String downloadToken);

    /**
     * Descarga el archivo de las fotos originales sin marca de agua (streaming de imagen individual o archivo .ZIP si son múltiples).
     */
    byte[] downloadOrderFile(String downloadToken);

    /**
     * Retorna el nombre de archivo sugerido para la descarga (ej: FotoYa-ORD-20261109-XYZ.zip o foto.jpg).
     */
    String getDownloadFileName(String downloadToken);

    /**
     * Retorna el MIME type del archivo a descargar (application/zip o image/jpeg).
     */
    String getDownloadContentType(String downloadToken);

    /**
     * Streaming directo y eficiente hacia el OutputStream de la respuesta HTTP, sin buffers intermedios en RAM.
     * Registra auditoría al completarse la transferencia.
     */
    void streamOrderFile(String downloadToken, java.io.OutputStream outputStream, String ipAddress, String userAgent);

    /**
     * Lista todas las órdenes para el panel de administración del fotógrafo autenticado.
     */
    List<OrderResponseDto> getAllOrdersForAdmin();
}
