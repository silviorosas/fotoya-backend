package com.fotoya.backend.service.impl;

import com.fotoya.backend.exception.PaymentException;
import com.fotoya.backend.model.Order;
import com.fotoya.backend.model.OrderItem;
import com.fotoya.backend.service.MercadoPagoService;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.client.preference.PreferenceBackUrlsRequest;
import com.mercadopago.client.preference.PreferenceClient;
import com.mercadopago.client.preference.PreferenceItemRequest;
import com.mercadopago.client.preference.PreferenceRequest;
import com.mercadopago.exceptions.MPApiException;
import com.mercadopago.exceptions.MPException;
import com.mercadopago.resources.payment.Payment;
import com.mercadopago.resources.preference.Preference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class MercadoPagoServiceImpl implements MercadoPagoService {

    private static final Logger log = LoggerFactory.getLogger(MercadoPagoServiceImpl.class);

    @Value("${mercadopago.access-token}")
    private String accessToken;

    @Value("${mercadopago.back-urls.success}")
    private String successUrl;

    @Value("${mercadopago.back-urls.pending}")
    private String pendingUrl;

    @Value("${mercadopago.back-urls.failure}")
    private String failureUrl;

    @Value("${mercadopago.webhook-url}")
    private String webhookUrl;

    @Value("${mercadopago.currency-id:ARS}")
    private String currencyId;

    @Override
    public Preference createPaymentPreference(Order order, List<OrderItem> items) {
        log.info("Creando preferencia de Mercado Pago para orden '{}' con {} fotos. Total: {}",
                order.getOrderNumber(), items.size(), order.getTotalAmount());

        try {
            List<PreferenceItemRequest> itemRequests = new ArrayList<>();

            for (OrderItem item : items) {
                com.fotoya.backend.model.Photo photo = item.getPhoto();

                // 1. Título estructurado y descriptivo para el encabezado del comprobante ("Comprobante de [title]")
                String photoTitle = (item.getPhotoTitle() != null && !item.getPhotoTitle().isBlank())
                        ? item.getPhotoTitle().trim()
                        : "Fotografía Digital";

                String photographerName = resolvePhotographerName(photo);
                String albumName = resolveAlbumName(photo);

                // NUEVO TITLE: Formato limpio sin prefijos fijos (ej: "Foto de perro Baxter : Adrian Ross")
                StringBuilder titleBuilder = new StringBuilder();
                titleBuilder.append(photoTitle.replace('_', ' '));

                if (photographerName != null && !photographerName.isBlank()) {
                    titleBuilder.append(" : ").append(photographerName);
                }

                if (albumName != null && !albumName.isBlank()) {
                    titleBuilder.append(" (Álbum: ").append(albumName).append(")");
                }

                String fullTitle = titleBuilder.toString();
                if (fullTitle.length() > 250) {
                    fullTitle = fullTitle.substring(0, 247) + "...";
                }

                // 2. Descripción completa para el detalle del comprobante
                StringBuilder descBuilder = new StringBuilder();
                if (photo != null && photo.getDescription() != null && !photo.getDescription().isBlank()) {
                    descBuilder.append(photo.getDescription().trim()).append(". ");
                }
                descBuilder.append("Fotografía digital original en alta resolución sin marca de agua. Plataforma FotoYa.");

                String fullDescription = descBuilder.toString();
                if (fullDescription.length() > 250) {
                    fullDescription = fullDescription.substring(0, 247) + "...";
                }

                PreferenceItemRequest.PreferenceItemRequestBuilder itemBuilder = PreferenceItemRequest.builder()
                        .id(photo != null && photo.getId() != null ? photo.getId().toString() : "0")
                        .title(fullTitle)
                        .description(fullDescription)
                        .quantity(1)
                        .currencyId(currencyId)
                        .unitPrice(item.getUnitPrice());

                if (photo != null && photo.getWatermarkedUrl() != null) {
                    itemBuilder.pictureUrl(photo.getWatermarkedUrl());
                }

                itemRequests.add(itemBuilder.build());
            }

            PreferenceRequest.PreferenceRequestBuilder preferenceBuilder = PreferenceRequest.builder()
                    .items(itemRequests)
                    .statementDescriptor("FOTOYA")
                    .externalReference(order.getOrderNumber());

            // Asociar datos del pagador (comprador) a la preferencia
            if (order.getBuyerEmail() != null && !order.getBuyerEmail().isBlank()) {
                com.mercadopago.client.preference.PreferencePayerRequest.PreferencePayerRequestBuilder payerBuilder =
                        com.mercadopago.client.preference.PreferencePayerRequest.builder()
                                .email(order.getBuyerEmail().trim());
                if (order.getBuyerName() != null && !order.getBuyerName().isBlank()) {
                    payerBuilder.name(order.getBuyerName().trim());
                }
                preferenceBuilder.payer(payerBuilder.build());
            }

            if (successUrl != null && !successUrl.isBlank()) {
                String fullSuccess = successUrl + (successUrl.contains("?") ? "&" : "?") + "orderNumber=" + order.getOrderNumber();
                String fullPending = (pendingUrl != null && !pendingUrl.isBlank())
                        ? pendingUrl + (pendingUrl.contains("?") ? "&" : "?") + "orderNumber=" + order.getOrderNumber()
                        : fullSuccess;
                String fullFailure = (failureUrl != null && !failureUrl.isBlank())
                        ? failureUrl + (failureUrl.contains("?") ? "&" : "?") + "orderNumber=" + order.getOrderNumber()
                        : fullSuccess;

                PreferenceBackUrlsRequest backUrls = PreferenceBackUrlsRequest.builder()
                        .success(fullSuccess)
                        .pending(fullPending)
                        .failure(fullFailure)
                        .build();

                preferenceBuilder.backUrls(backUrls);

                // Mercado Pago solo admite 'auto_return' si las URLs son publicas (no localhost ni 127.0.0.1)
                boolean isLocal = successUrl.contains("localhost") || successUrl.contains("127.0.0.1");
                if (!isLocal) {
                    preferenceBuilder.autoReturn("approved");
                }
            }

            // Solo agrega notificationUrl si es una URL HTTP/HTTPS válida pública
            if (webhookUrl != null && !webhookUrl.isBlank() && !webhookUrl.contains("localhost")) {
                preferenceBuilder.notificationUrl(webhookUrl);
            }

            PreferenceRequest preferenceRequest = preferenceBuilder.build();

            PreferenceClient client = new PreferenceClient();
            Preference preference = client.create(preferenceRequest);

            log.info("Preferencia creada con éxito en Mercado Pago. PreferenceId: {}, InitPoint: {}",
                    preference.getId(), preference.getInitPoint());

            return preference;

        } catch (MPApiException e) {
            String errorDetail = e.getApiResponse() != null ? e.getApiResponse().getContent() : e.getMessage();
            log.error("Error de API Mercado Pago al crear preferencia: {}", errorDetail, e);
            throw new PaymentException("Mercado Pago rechazó la creación de la preferencia: " + errorDetail, e);
        } catch (MPException e) {
            log.error("Error de comunicación con SDK de Mercado Pago: {}", e.getMessage(), e);
            throw new PaymentException("Error de conexión con la pasarela de pago Mercado Pago: " + e.getMessage(), e);
        }
    }

    @Override
    public Payment getPaymentById(Long paymentId) {
        log.info("Consultando estado del pago en Mercado Pago con ID: {}", paymentId);
        try {
            PaymentClient client = new PaymentClient();
            return client.get(paymentId);
        } catch (MPApiException e) {
            String errorDetail = e.getApiResponse() != null ? e.getApiResponse().getContent() : e.getMessage();
            log.error("Error al consultar pago {} en Mercado Pago API: {}", paymentId, errorDetail, e);
            throw new PaymentException("Error al consultar pago en Mercado Pago: " + errorDetail, e);
        } catch (MPException e) {
            log.error("Error de comunicación al consultar pago {} en Mercado Pago: {}", paymentId, e.getMessage(), e);
            throw new PaymentException("Error de conexión al consultar pago en Mercado Pago: " + e.getMessage(), e);
        }
    }

    private String resolvePhotographerName(com.fotoya.backend.model.Photo photo) {
        if (photo == null) {
            return null;
        }
        try {
            if (photo.getPhotographerName() != null && !photo.getPhotographerName().isBlank()) {
                return photo.getPhotographerName().trim();
            }
            if (photo.getAlbum() != null && photo.getAlbum().getPhotographerName() != null && !photo.getAlbum().getPhotographerName().isBlank()) {
                return photo.getAlbum().getPhotographerName().trim();
            }
        } catch (Exception e) {
            log.debug("No se pudo obtener el fotógrafo de la foto: {}", e.getMessage());
        }
        return null;
    }

    private String resolveAlbumName(com.fotoya.backend.model.Photo photo) {
        if (photo == null) {
            return null;
        }
        try {
            if (photo.getAlbum() != null && photo.getAlbum().getTitle() != null && !photo.getAlbum().getTitle().isBlank()) {
                return photo.getAlbum().getTitle().trim();
            }
        } catch (Exception e) {
            log.debug("No se pudo obtener el álbum de la foto: {}", e.getMessage());
        }
        return null;
    }
}
