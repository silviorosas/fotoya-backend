package com.fotoya.backend.service;

import com.fotoya.backend.dto.CheckoutRequestDto;
import com.fotoya.backend.dto.CheckoutResponseDto;
import com.fotoya.backend.exception.ResourceNotFoundException;
import com.fotoya.backend.model.Order;
import com.fotoya.backend.model.OrderStatus;
import com.fotoya.backend.model.Photo;
import com.fotoya.backend.repository.AlbumRepository;
import com.fotoya.backend.repository.OrderRepository;
import com.fotoya.backend.repository.PhotoRepository;
import com.fotoya.backend.service.CloudinaryService;
import com.fotoya.backend.service.MercadoPagoService;
import com.fotoya.backend.service.impl.OrderServiceImpl;
import com.mercadopago.resources.preference.Preference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PhotoRepository photoRepository;

    @Mock
    private AlbumRepository albumRepository;

    @Mock
    private MercadoPagoService mercadoPagoService;

    @Mock
    private CloudinaryService cloudinaryService;

    @InjectMocks
    private OrderServiceImpl orderService;

    @Test
    @DisplayName("Debe procesar el checkout, calcular el total y retornar la URL de pago de Mercado Pago")
    void shouldProcessCheckoutSuccessfully() {
        // Arrange
        Photo photo1 = new Photo();
        photo1.setId(10L);
        photo1.setTitle("Foto 10");
        photo1.setPrice(new BigDecimal("1500.00"));

        Photo photo2 = new Photo();
        photo2.setId(20L);
        photo2.setTitle("Foto 20");
        photo2.setPrice(new BigDecimal("2500.00"));

        List<Photo> foundPhotos = List.of(photo1, photo2);
        when(photoRepository.findAllById(List.of(10L, 20L))).thenReturn(foundPhotos);

        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            if (o.getId() == null) {
                o.setId(100L);
            }
            return o;
        });

        Preference mockPreference = mock(Preference.class);
        when(mockPreference.getId()).thenReturn("pref_123456");
        when(mockPreference.getInitPoint()).thenReturn("https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=pref_123456");
        when(mockPreference.getSandboxInitPoint()).thenReturn("https://sandbox.mercadopago.com.ar/checkout/v1/redirect?pref_id=pref_123456");

        when(mercadoPagoService.createPaymentPreference(any(Order.class), anyList())).thenReturn(mockPreference);

        CheckoutRequestDto request = new CheckoutRequestDto("cliente@gmail.com", "Mario Rossi", List.of(10L, 20L));

        // Act
        CheckoutResponseDto response = orderService.processCheckout(request);

        // Assert
        assertNotNull(response);
        assertEquals(100L, response.getOrderId());
        assertEquals(new BigDecimal("4000.00"), response.getTotalAmount());
        assertEquals(OrderStatus.PENDING, response.getStatus());
        assertEquals("pref_123456", response.getPreferenceId());
        assertEquals("https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=pref_123456", response.getCheckoutUrl());
        assertEquals(2, response.getItemCount());

        verify(orderRepository, atLeastOnce()).save(any(Order.class));
        verify(mercadoPagoService, times(1)).createPaymentPreference(any(Order.class), anyList());
    }

    @Test
    @DisplayName("Debe lanzar ResourceNotFoundException si alguna de las fotos solicitadas no existe")
    void shouldThrowExceptionWhenPhotoNotFound() {
        when(photoRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of());

        CheckoutRequestDto request = new CheckoutRequestDto("cliente@gmail.com", "Mario Rossi", List.of(1L, 2L));

        assertThrows(ResourceNotFoundException.class, () -> orderService.processCheckout(request));
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    @DisplayName("Debe marcar orden como PAID y generar el downloadToken")
    void shouldMarkOrderAsPaidAndGenerateToken() {
        Order pendingOrder = new Order("ORD-20261109-123456", "cliente@gmail.com", "Mario Rossi", new BigDecimal("3000.00"));
        pendingOrder.setId(100L);
        pendingOrder.setStatus(OrderStatus.PENDING);

        when(orderRepository.findByOrderNumber("ORD-20261109-123456")).thenReturn(java.util.Optional.of(pendingOrder));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = orderService.markOrderAsPaid("ORD-20261109-123456", "99887766");

        assertNotNull(response);
        assertEquals(OrderStatus.APPROVED, response.getStatus());
        assertNotNull(response.getDownloadToken());
        assertNotNull(response.getDownloadExpiresAt());

        verify(orderRepository, times(1)).save(pendingOrder);
    }

    @Test
    @DisplayName("Debe obtener los detalles de descarga si la orden está aprobada y el token vigente")
    void shouldGetDownloadDetailsWhenOrderIsApproved() {
        Order approvedOrder = new Order("ORD-20261109-123456", "cliente@gmail.com", "Mario Rossi", new BigDecimal("3000.00"));
        approvedOrder.setId(100L);
        approvedOrder.setStatus(OrderStatus.APPROVED);
        approvedOrder.setDownloadToken("token_valido_123");
        approvedOrder.setDownloadExpiresAt(java.time.LocalDateTime.now().plusHours(24));

        when(orderRepository.findByDownloadToken("token_valido_123")).thenReturn(java.util.Optional.of(approvedOrder));

        var details = orderService.getDownloadDetails("token_valido_123");

        assertNotNull(details);
        assertEquals("ORD-20261109-123456", details.getOrderNumber());
        assertFalse(details.isExpired());
        assertEquals("/api/v1/orders/download/token_valido_123", details.getDownloadFileUrl());
    }
}
