package com.fotoya.backend.service.impl;

import com.fotoya.backend.dto.AlbumCheckoutRequestDto;
import com.fotoya.backend.dto.AlbumCheckoutResponseDto;
import com.fotoya.backend.dto.CheckoutRequestDto;
import com.fotoya.backend.dto.CheckoutResponseDto;
import com.fotoya.backend.dto.DownloadDetailsResponseDto;
import com.fotoya.backend.dto.OrderResponseDto;
import com.fotoya.backend.exception.FileUploadException;
import com.fotoya.backend.exception.PaymentException;
import com.fotoya.backend.exception.ResourceNotFoundException;
import com.fotoya.backend.model.Album;
import com.fotoya.backend.model.Order;
import com.fotoya.backend.model.OrderItem;
import com.fotoya.backend.model.OrderStatus;
import com.fotoya.backend.model.Photo;
import com.fotoya.backend.repository.AlbumRepository;
import com.fotoya.backend.repository.OrderRepository;
import com.fotoya.backend.repository.PhotoRepository;
import com.fotoya.backend.service.CloudinaryService;
import com.fotoya.backend.service.MercadoPagoService;
import com.fotoya.backend.service.OrderService;
import com.mercadopago.resources.preference.Preference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);
    private static final BigDecimal DEFAULT_FALLBACK_PHOTO_PRICE = new BigDecimal("1000.00");
    private static final int DOWNLOAD_EXPIRATION_HOURS = 48;
    private static final BigDecimal ALBUM_DISCOUNT_PERCENT = new BigDecimal("10");

    private final OrderRepository orderRepository;
    private final PhotoRepository photoRepository;
    private final AlbumRepository albumRepository;
    private final MercadoPagoService mercadoPagoService;
    private final CloudinaryService cloudinaryService;
    private final HttpClient httpClient;

    @Value("${mercadopago.currency-id:ARS}")
    private String expectedCurrencyId;

    public OrderServiceImpl(OrderRepository orderRepository, PhotoRepository photoRepository,
                            AlbumRepository albumRepository, MercadoPagoService mercadoPagoService,
                            CloudinaryService cloudinaryService) {
        this.orderRepository = orderRepository;
        this.photoRepository = photoRepository;
        this.albumRepository = albumRepository;
        this.mercadoPagoService = mercadoPagoService;
        this.cloudinaryService = cloudinaryService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    @Override
    @Transactional
    public CheckoutResponseDto processCheckout(CheckoutRequestDto requestDto) {
        log.info("Iniciando proceso de checkout para comprador: '{}' con {} fotos seleccionadas",
                requestDto.getBuyerEmail(), requestDto.getPhotoIds().size());

        // 1. Eliminar duplicados si el cliente envió el mismo ID más de una vez
        List<Long> distinctPhotoIds = requestDto.getPhotoIds().stream().distinct().collect(Collectors.toList());

        // 2. Buscar todas las fotos en la base de datos
        List<Photo> photos = photoRepository.findAllById(distinctPhotoIds);
        if (photos.size() != distinctPhotoIds.size()) {
            Set<Long> foundIds = photos.stream().map(Photo::getId).collect(Collectors.toSet());
            List<Long> missingIds = distinctPhotoIds.stream().filter(id -> !foundIds.contains(id)).collect(Collectors.toList());
            throw new ResourceNotFoundException("No se encontraron las siguientes fotos seleccionadas: " + missingIds);
        }

        // 3. Generar número de orden único legible
        String orderNumber = generateOrderNumber();

        // 4. Calcular precios y preparar items
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>();

        for (Photo photo : photos) {
            BigDecimal price = (photo.getPrice() != null && photo.getPrice().compareTo(BigDecimal.ZERO) > 0)
                    ? photo.getPrice()
                    : (photo.getAlbum() != null && photo.getAlbum().getDefaultPhotoPrice() != null)
                        ? photo.getAlbum().getDefaultPhotoPrice()
                        : DEFAULT_FALLBACK_PHOTO_PRICE;

            if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("La fotografía '" + photo.getTitle() + "' no posee un precio válido mayor a cero.");
            }

            totalAmount = totalAmount.add(price);
            items.add(new OrderItem(photo, photo.getTitle(), price));
        }

        if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El total de la orden debe ser mayor a cero.");
        }

        // 5. Construir y persistir la entidad Order inicial
        Order order = new Order(
                orderNumber,
                requestDto.getBuyerEmail().trim().toLowerCase(),
                requestDto.getBuyerName() != null ? requestDto.getBuyerName().trim() : null,
                totalAmount
        );

        for (OrderItem item : items) {
            order.addItem(item);
        }

        Order savedOrder = orderRepository.save(order);
        log.info("Orden '{}' creada en estado PENDING con ID: {}", orderNumber, savedOrder.getId());

        // 6. Generar la preferencia de pago en Mercado Pago
        Preference preference = mercadoPagoService.createPaymentPreference(savedOrder, savedOrder.getItems());

        // 7. Guardar el preferenceId retornado por Mercado Pago
        savedOrder.setMercadopagoPreferenceId(preference.getId());
        orderRepository.save(savedOrder);

        // 8. Retornar el DTO con el link de pago para el frontend
        return new CheckoutResponseDto(
                savedOrder.getId(),
                savedOrder.getOrderNumber(),
                savedOrder.getTotalAmount(),
                savedOrder.getStatus(),
                preference.getId(),
                preference.getInitPoint(),
                preference.getSandboxInitPoint(),
                savedOrder.getItems().size()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponseDto getOrderById(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Orden no encontrada con ID: " + id));
        return OrderResponseDto.fromEntity(order);
    }

    @Override
    @Transactional
    public OrderResponseDto getOrderByOrderNumber(String orderNumber) {
        String cleanIdentifier = orderNumber != null ? orderNumber.trim() : "";

        // 1. Intentar buscar por número de orden directo (ej: ORD-20261109-ABC123)
        Optional<Order> orderOpt = orderRepository.findByOrderNumber(cleanIdentifier);

        // 2. Si no se encontró, intentar buscar por ID de pago de Mercado Pago
        if (orderOpt.isEmpty()) {
            orderOpt = orderRepository.findByMercadopagoPaymentId(cleanIdentifier);
        }

        // 3. Si aún no se encontró y es numérico (ID de pago MP), verificar en tiempo real con Mercado Pago
        if (orderOpt.isEmpty() && cleanIdentifier.matches("^\\d+$")) {
            try {
                Long paymentId = Long.parseLong(cleanIdentifier);
                com.mercadopago.resources.payment.Payment payment = mercadoPagoService.getPaymentById(paymentId);
                if (payment != null && payment.getExternalReference() != null) {
                    String actualOrderNumber = payment.getExternalReference().trim();
                    if ("approved".equalsIgnoreCase(payment.getStatus())) {
                        return markOrderAsPaid(
                                actualOrderNumber,
                                cleanIdentifier,
                                payment.getTransactionAmount(),
                                payment.getCurrencyId()
                        );
                    } else {
                        return getOrderByOrderNumber(actualOrderNumber);
                    }
                }
            } catch (Exception e) {
                log.warn("No se pudo autoverificar pago MP para '{}': {}", cleanIdentifier, e.getMessage());
            }
        }

        Order order = orderOpt.orElseThrow(() ->
                new ResourceNotFoundException("Orden no encontrada con número o ID de pago: " + orderNumber));
        return OrderResponseDto.fromEntity(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponseDto> getOrdersByBuyerEmail(String buyerEmail) {
        return orderRepository.findByBuyerEmailIgnoreCaseOrderByCreatedAtDesc(buyerEmail.trim()).stream()
                .map(OrderResponseDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public OrderResponseDto markOrderAsPaid(String orderNumber, String mpPaymentId) {
        return markOrderAsPaidInternal(orderNumber, mpPaymentId, null, null, false);
    }

    @Override
    @Transactional
    public OrderResponseDto markOrderAsPaid(String orderNumber, String mpPaymentId, BigDecimal paidAmount, String paidCurrency) {
        return markOrderAsPaidInternal(orderNumber, mpPaymentId, paidAmount, paidCurrency, true);
    }

    private OrderResponseDto markOrderAsPaidInternal(String orderNumber, String mpPaymentId,
                                                     BigDecimal paidAmount, String paidCurrency,
                                                     boolean validatePaymentDetails) {
        log.info("Marcando orden '{}' como PAID tras confirmación de pago MP: {}", orderNumber, mpPaymentId);

        Order order = orderRepository.findByOrderNumber(orderNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Orden no encontrada con número: " + orderNumber));

        if (validatePaymentDetails) {
            if (paidAmount == null || paidAmount.compareTo(order.getTotalAmount()) < 0) {
                log.warn("SEGURIDAD PAGO RECHAZADO: Orden '{}' esperaba {} {} pero Mercado Pago reportó monto={}",
                        orderNumber, order.getTotalAmount(), expectedCurrencyId, paidAmount);
                throw new PaymentException("El monto abonado en Mercado Pago es inferior al total de la orden.");
            }
            String expectedCurr = (expectedCurrencyId != null && !expectedCurrencyId.isBlank()) ? expectedCurrencyId.trim() : "ARS";
            if (paidCurrency == null || !expectedCurr.equalsIgnoreCase(paidCurrency.trim())) {
                log.warn("SEGURIDAD MONEDA RECHAZADA: Orden '{}' esperaba moneda '{}' pero Mercado Pago reportó '{}'",
                        orderNumber, expectedCurr, paidCurrency);
                throw new PaymentException("La moneda del pago (" + paidCurrency + ") no coincide con la moneda de la orden (" + expectedCurr + ").");
            }
        }

        if (order.getStatus() != OrderStatus.APPROVED) {
            order.setStatus(OrderStatus.APPROVED);
            order.setMercadopagoPaymentId(mpPaymentId);

            // Genera token seguro de descarga de 32 caracteres hexadecimales
            String downloadToken = UUID.randomUUID().toString().replace("-", "");
            order.setDownloadToken(downloadToken);
            order.setDownloadExpiresAt(LocalDateTime.now().plusHours(DOWNLOAD_EXPIRATION_HOURS));

            Order saved = orderRepository.save(order);
            log.info("Orden '{}' marcada como APPROVED. Token generado: '{}', vence: {}",
                    orderNumber, maskToken(downloadToken), saved.getDownloadExpiresAt());
            return OrderResponseDto.fromEntity(saved);
        }

        return OrderResponseDto.fromEntity(order);
    }

    @Override
    @Transactional
    public OrderResponseDto markOrderAsFailed(String orderNumber, String mpPaymentId, String failureStatus) {
        log.warn("Marcando orden '{}' con estado de fallo '{}' para pago MP: {}", orderNumber, failureStatus, mpPaymentId);

        Order order = orderRepository.findByOrderNumber(orderNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Orden no encontrada con número: " + orderNumber));

        OrderStatus newStatus = "cancelled".equalsIgnoreCase(failureStatus) ? OrderStatus.CANCELLED : OrderStatus.REJECTED;
        order.setStatus(newStatus);
        order.setMercadopagoPaymentId(mpPaymentId);

        Order saved = orderRepository.save(order);
        return OrderResponseDto.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DownloadDetailsResponseDto getDownloadDetails(String downloadToken) {
        Order order = getValidApprovedOrder(downloadToken);

        DownloadDetailsResponseDto dto = new DownloadDetailsResponseDto();
        dto.setOrderNumber(order.getOrderNumber());
        dto.setBuyerEmail(maskEmail(order.getBuyerEmail()));
        dto.setBuyerName(maskName(order.getBuyerName()));
        dto.setTotalAmount(order.getTotalAmount());
        dto.setPhotoCount(order.getItems().size());
        dto.setDownloadExpiresAt(order.getDownloadExpiresAt());
        dto.setExpired(order.getDownloadExpiresAt() != null && LocalDateTime.now().isAfter(order.getDownloadExpiresAt()));
        dto.setDownloadFileUrl("/api/v1/orders/download/" + downloadToken);

        List<DownloadDetailsResponseDto.DownloadItemDto> items = order.getItems().stream().map(item -> {
            Photo p = item.getPhoto();
            return new DownloadDetailsResponseDto.DownloadItemDto(
                    p != null ? p.getId() : null,
                    item.getPhotoTitle(),
                    p != null ? p.getFormat() : "jpg",
                    p != null ? p.getFileSizeBytes() : null,
                    p != null ? p.getWidth() : null,
                    p != null ? p.getHeight() : null
            );
        }).collect(Collectors.toList());

        dto.setItems(items);
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadOrderFile(String downloadToken) {
        Order order = getValidApprovedOrder(downloadToken);

        List<OrderItem> items = order.getItems();
        if (items.isEmpty()) {
            throw new ResourceNotFoundException("La orden no contiene fotografías para descargar.");
        }

        // Si la orden contiene una sola foto, descargamos directamente la foto original
        if (items.size() == 1) {
            Photo photo = items.get(0).getPhoto();
            String downloadUrl = resolveSignedDownloadUrl(photo);
            log.info("Descargando foto original única para orden {}: {}", order.getOrderNumber(), downloadUrl);
            return fetchBytesFromUrl(downloadUrl);
        }

        // Si la orden contiene múltiples fotos, empaquetamos todas las fotos originales en un .ZIP
        log.info("Empaquetando {} fotografías originales en archivo .ZIP para orden {}", items.size(), order.getOrderNumber());
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            for (int i = 0; i < items.size(); i++) {
                OrderItem item = items.get(i);
                Photo photo = item.getPhoto();
                String downloadUrl = resolveSignedDownloadUrl(photo);
                byte[] photoBytes = fetchBytesFromUrl(downloadUrl);

                String filename = sanitizeFilename(item.getPhotoTitle(), i + 1, item.getPhoto().getFormat());
                ZipEntry entry = new ZipEntry(filename);
                zos.putNextEntry(entry);
                zos.write(photoBytes);
                zos.closeEntry();
            }
        } catch (IOException e) {
            log.error("Error al generar archivo .ZIP para la orden {}", order.getOrderNumber(), e);
            throw new FileUploadException("Error al empaquetar las fotos en ZIP: " + e.getMessage(), e);
        }

        return baos.toByteArray();
    }

    /**
     * Resuelve de forma segura la URL firmada para la descarga de la foto original.
     * Utiliza el API Secret de Cloudinary para autorizar la petición de la imagen sin marca de agua.
     */
    private String resolveSignedDownloadUrl(Photo photo) {
        if (photo != null && photo.getCloudinaryPublicId() != null && !photo.getCloudinaryPublicId().isBlank()) {
            return cloudinaryService.generateSignedOriginalUrl(photo.getCloudinaryPublicId());
        }
        return (photo != null) ? photo.getOriginalUrl() : null;
    }

    @Override
    @Transactional(readOnly = true)
    public String getDownloadFileName(String downloadToken) {
        Order order = getValidApprovedOrder(downloadToken);
        if (order.getItems().size() == 1) {
            OrderItem single = order.getItems().get(0);
            return sanitizeFilename(single.getPhotoTitle(), 1, single.getPhoto().getFormat());
        }
        return "FotoYa-" + order.getOrderNumber() + ".zip";
    }

    @Override
    @Transactional(readOnly = true)
    public String getDownloadContentType(String downloadToken) {
        Order order = getValidApprovedOrder(downloadToken);
        if (order.getItems().size() == 1) {
            String contentType = order.getItems().get(0).getPhoto().getContentType();
            return (contentType != null && !contentType.isBlank()) ? contentType : "image/jpeg";
        }
        return "application/zip";
    }

    private Order getValidApprovedOrder(String downloadToken) {
        if (downloadToken == null || downloadToken.isBlank()) {
            throw new IllegalArgumentException("El token de descarga es obligatorio.");
        }

        Order order = orderRepository.findByDownloadToken(downloadToken.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Enlace de descarga no encontrado o inválido."));

        if (order.getStatus() != OrderStatus.APPROVED) {
            throw new PaymentException("El pago de esta orden aún no ha sido acreditado. Estado actual: " + order.getStatus());
        }

        if (order.getDownloadExpiresAt() != null && LocalDateTime.now().isAfter(order.getDownloadExpiresAt())) {
            throw new PaymentException("El enlace de descarga ha expirado el " + order.getDownloadExpiresAt() +
                    ". Por favor, comunícate con el fotógrafo o soporte.");
        }

        return order;
    }

    @Override
    @Transactional
    public void streamOrderFile(String downloadToken, java.io.OutputStream outputStream, String ipAddress, String userAgent) {
        Order order = getValidApprovedOrder(downloadToken);

        if (order.getDownloadCount() >= order.getMaxDownloads()) {
            throw new PaymentException("Se ha alcanzado el límite máximo de " + order.getMaxDownloads() +
                    " descargas permitidas para este enlace. Contacte al fotógrafo.");
        }

        List<OrderItem> items = order.getItems();
        if (items.isEmpty()) {
            throw new ResourceNotFoundException("La orden no contiene fotografías para descargar.");
        }

        if (items.size() == 1) {
            // Streaming directo y eficiente sin buffers intermedios en memoria
            Photo photo = items.get(0).getPhoto();
            String downloadUrl = resolveSignedDownloadUrl(photo);
            log.info("Iniciando streaming directo de foto única para orden {}", order.getOrderNumber());
            streamUrlToOutput(downloadUrl, outputStream);
        } else {
            // Streaming al vuelo empaquetando en ZipOutputStream directamente hacia la respuesta HTTP
            log.info("Iniciando streaming ZIP al vuelo de {} fotos para orden {}", items.size(), order.getOrderNumber());
            try (ZipOutputStream zos = new ZipOutputStream(outputStream)) {
                for (int i = 0; i < items.size(); i++) {
                    OrderItem item = items.get(i);
                    Photo photo = item.getPhoto();
                    String downloadUrl = resolveSignedDownloadUrl(photo);

                    String filename = sanitizeFilename(item.getPhotoTitle(), i + 1, item.getPhoto().getFormat());
                    ZipEntry entry = new ZipEntry(filename);
                    zos.putNextEntry(entry);
                    streamUrlToOutput(downloadUrl, zos);
                    zos.closeEntry();
                    zos.flush();
                }
                zos.finish();
            } catch (IOException e) {
                log.error("Error durante el streaming del archivo ZIP para orden {}", order.getOrderNumber(), e);
                throw new FileUploadException("Error durante la transferencia del archivo ZIP: " + e.getMessage(), e);
            }
        }

        // Auditoría de descarga
        order.setDownloadCount(order.getDownloadCount() + 1);
        order.setLastDownloadIp(ipAddress);
        order.setLastDownloadUserAgent(userAgent != null && userAgent.length() > 300 ? userAgent.substring(0, 300) : userAgent);
        order.setLastDownloadedAt(LocalDateTime.now());
        orderRepository.save(order);

        log.info("Descarga #{} completada para orden {} desde IP {}",
                order.getDownloadCount(), order.getOrderNumber(), ipAddress);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponseDto> getAllOrdersForAdmin() {
        return orderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(OrderResponseDto::fromEntity)
                .collect(Collectors.toList());
    }

    private void streamUrlToOutput(String url, java.io.OutputStream out) {
        try {
            URI targetUri = URI.create(url);
            validateTargetUri(targetUri);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(targetUri)
                    .GET()
                    .build();

            HttpResponse<java.io.InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                try (java.io.InputStream is = response.body()) {
                    is.transferTo(out);
                }
            } else {
                throw new FileUploadException("Error al recuperar foto original de Cloudinary (HTTP " + response.statusCode() + ")");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FileUploadException("La transferencia de la imagen fue interrumpida: " + e.getMessage(), e);
        } catch (IOException e) {
            log.error("Error de I/O durante streaming de foto desde Cloudinary URL: {}", url, e);
            throw new FileUploadException("Error al transmitir la imagen original: " + e.getMessage(), e);
        }
    }

    private void validateTargetUri(URI targetUri) {
        String scheme = targetUri.getScheme();
        String host = targetUri.getHost();
        if (scheme == null || !scheme.equalsIgnoreCase("https")) {
            throw new FileUploadException("Protocolo no permitido para recuperación de imagen. Solo se admite HTTPS.");
        }
        if (host == null || (!host.equalsIgnoreCase("res.cloudinary.com") && !host.endsWith(".cloudinary.com"))) {
            throw new FileUploadException("Host no autorizado para la recuperación de imágenes (protección anti-SSRF).");
        }
    }

    private String maskEmail(String email) {
        if (email == null || email.isBlank()) return "Protegido";
        int atIndex = email.indexOf('@');
        if (atIndex <= 1) return "***" + email.substring(Math.max(0, atIndex));
        return email.substring(0, 1) + "***" + email.substring(atIndex);
    }

    private String maskName(String name) {
        if (name == null || name.isBlank()) return "Protegido";
        String[] parts = name.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty()) {
                sb.append(part.charAt(0)).append("*** ");
            }
        }
        return sb.toString().trim();
    }

    private String maskToken(String token) {
        if (token == null || token.isBlank()) return "***";
        return token.length() > 6 ? token.substring(0, 6) + "***" : "***";
    }

    private byte[] fetchBytesFromUrl(String url) {
        try {
            URI targetUri = URI.create(url);

            // Validación defensiva anti-SSRF: solo permitir conexiones HTTPS a dominios autorizados de Cloudinary
            String scheme = targetUri.getScheme();
            String host = targetUri.getHost();
            if (scheme == null || !scheme.equalsIgnoreCase("https")) {
                throw new FileUploadException("Protocolo no permitido para recuperación de imagen. Solo se admite HTTPS.");
            }
            if (host == null || (!host.equalsIgnoreCase("res.cloudinary.com") && !host.endsWith(".cloudinary.com"))) {
                throw new FileUploadException("Host no autorizado para la recuperación de imágenes (protección anti-SSRF).");
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(targetUri)
                    .GET()
                    .build();

            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return response.body();
            } else {
                throw new FileUploadException("Error al recuperar foto original de Cloudinary (HTTP " + response.statusCode() + ")");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FileUploadException("La descarga de la foto fue interrumpida: " + e.getMessage(), e);
        } catch (IOException e) {
            log.error("Error de I/O al descargar foto desde Cloudinary URL: {}", url, e);
            throw new FileUploadException("No se pudo obtener la imagen original desde Cloudinary: " + e.getMessage(), e);
        }
    }

    private String sanitizeFilename(String title, int index, String format) {
        String base = (title != null && !title.isBlank()) ? title.trim() : "foto";
        base = base.replaceAll("[^a-zA-Z0-9_-]", "_");
        String ext = (format != null && !format.isBlank()) ? format : "jpg";
        return index + "_" + base + "." + ext;
    }

    private String generateOrderNumber() {
        String datePrefix = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE); // YYYYMMDD
        String randomSuffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "ORD-" + datePrefix + "-" + randomSuffix;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CHECKOUT DE ÁLBUM COMPLETO (con 10% de descuento)
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public AlbumCheckoutResponseDto processAlbumCheckout(String accessCode, AlbumCheckoutRequestDto requestDto) {
        log.info("Iniciando checkout de álbum completo. accessCode='{}', comprador='{}'",
                accessCode, requestDto.getBuyerEmail());

        // 1. Buscar el álbum y validar que exista y tenga fotos
        Album album = albumRepository.findByAccessCode(accessCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Álbum no encontrado con código de acceso: " + accessCode));

        List<Photo> albumPhotos = album.getPhotos();
        if (albumPhotos == null || albumPhotos.isEmpty()) {
            throw new ResourceNotFoundException(
                    "El álbum '" + album.getTitle() + "' no tiene fotos disponibles para comprar.");
        }

        log.info("Álbum '{}' encontrado con {} fotos. Calculando precios...", album.getTitle(), albumPhotos.size());

        // 2. Calcular subtotal (mismo criterio de precios que processCheckout)
        String orderNumber = generateOrderNumber();
        BigDecimal subtotal = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>();

        for (Photo photo : albumPhotos) {
            BigDecimal price = (photo.getPrice() != null && photo.getPrice().compareTo(BigDecimal.ZERO) > 0)
                    ? photo.getPrice()
                    : (album.getDefaultPhotoPrice() != null)
                        ? album.getDefaultPhotoPrice()
                        : DEFAULT_FALLBACK_PHOTO_PRICE;

            subtotal = subtotal.add(price);
            items.add(new OrderItem(photo, photo.getTitle(), price));
        }

        // 3. Aplicar descuento del 10% sobre cada ítem y calcular totalAmount exacto consistente con Mercado Pago
        BigDecimal discountFactor = new BigDecimal("0.90"); // 100% - 10%
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (OrderItem item : items) {
            BigDecimal discountedPrice = item.getUnitPrice()
                    .multiply(discountFactor)
                    .setScale(2, RoundingMode.HALF_UP);
            item.setUnitPrice(discountedPrice);
            totalAmount = totalAmount.add(discountedPrice);
        }
        BigDecimal discountAmount = subtotal.subtract(totalAmount);

        log.info("Subtotal álbum: {} | Descuento 10%: {} | Total con descuento: {}",
                subtotal, discountAmount, totalAmount);

        // 4. Construir y persistir la entidad Order
        Order order = new Order(
                orderNumber,
                requestDto.getBuyerEmail().trim().toLowerCase(),
                requestDto.getBuyerName() != null ? requestDto.getBuyerName().trim() : null,
                totalAmount
        );

        for (OrderItem item : items) {
            order.addItem(item);
        }

        Order savedOrder = orderRepository.save(order);
        log.info("Orden de álbum '{}' creada en estado PENDING con ID: {}", orderNumber, savedOrder.getId());

        // 5. Generar preferencia en Mercado Pago (reutilizando la lógica existente)
        Preference preference = mercadoPagoService.createPaymentPreference(savedOrder, savedOrder.getItems());

        savedOrder.setMercadopagoPreferenceId(preference.getId());
        orderRepository.save(savedOrder);

        return new AlbumCheckoutResponseDto(
                savedOrder.getId(),
                savedOrder.getOrderNumber(),
                savedOrder.getTotalAmount(),
                savedOrder.getStatus(),
                preference.getId(),
                preference.getInitPoint(),
                preference.getSandboxInitPoint(),
                savedOrder.getItems().size(),
                album.getTitle(),
                album.getAccessCode(),
                albumPhotos.size(),
                subtotal,
                ALBUM_DISCOUNT_PERCENT,
                discountAmount
        );
    }
}

