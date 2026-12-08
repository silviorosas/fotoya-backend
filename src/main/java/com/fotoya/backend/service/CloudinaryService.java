package com.fotoya.backend.service;

import org.springframework.web.multipart.MultipartFile;
import java.util.Map;

public interface CloudinaryService {

    /**
     * Sube un archivo de imagen a Cloudinary en el folder especificado.
     *
     * @param file Archivo multipart enviado por el cliente.
     * @param folder Carpeta destino en Cloudinary (ej: "fotoya/photos").
     * @return Map con los metadatos de la subida (public_id, secure_url, width, height, format, bytes).
     */
    Map<String, Object> uploadPhoto(MultipartFile file, String folder);

    /**
     * Genera la URL con marca de agua dinámica usando las transformaciones de Cloudinary.
     *
     * @param publicId El ID público de la foto en Cloudinary.
     * @return URL pública que aplica la marca de agua 'FotoYa'.
     */
    String generateWatermarkedUrl(String publicId);

    /**
     * Genera la URL con marca de agua personalizada.
     *
     * @param publicId El ID público de la foto en Cloudinary.
     * @param watermarkText Texto a mostrar como marca de agua (ej: 'FotoYa').
     * @param fontSize Tamaño de fuente.
     * @param opacity Opacidad (0 a 100).
     * @return URL pública con la marca de agua configurada.
     */
    String generateWatermarkedUrl(String publicId, String watermarkText, int fontSize, int opacity);

    /**
     * Genera la URL con firma criptográfica para la foto original limpia (sin marca de agua).
     * Solo debe ser utilizada internamente por el backend tras acreditarse el pago por Mercado Pago.
     *
     * @param publicId El ID público de la foto en Cloudinary.
     * @return URL firmada criptográficamente con api_secret para recuperación segura del binario original.
     */
    String generateSignedOriginalUrl(String publicId);

    /**
     * Genera una URL privada firmada con expiración corta (efímera, ej: 5 minutos / 300 segundos)
     * para que el fotógrafo autorizado pueda visualizar/descargar el original sin exponer URLs permanentes.
     *
     * @param publicId El ID público de la foto en Cloudinary.
     * @param format Formato de la imagen (jpg, png, etc.).
     * @param expirationSeconds Segundos de vigencia de la firma privada.
     * @return URL privada efímera firmada con expiración.
     */
    String generateEphemeralSignedOriginalUrl(String publicId, String format, int expirationSeconds);

    /**
     * Elimina una imagen de Cloudinary a partir de su public_id.
     *
     * @param publicId El identificador de Cloudinary.
     */
    void deletePhoto(String publicId);
}
