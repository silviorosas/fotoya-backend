package com.fotoya.backend.service.impl;

import com.cloudinary.Cloudinary;
import com.cloudinary.Transformation;
import com.cloudinary.transformation.TextLayer;
import com.cloudinary.utils.ObjectUtils;
import com.fotoya.backend.exception.FileUploadException;
import com.fotoya.backend.service.CloudinaryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@Service
public class CloudinaryServiceImpl implements CloudinaryService {

    private static final Logger log = LoggerFactory.getLogger(CloudinaryServiceImpl.class);

    private final Cloudinary cloudinary;

    @Value("${fotoya.watermark.text:FotoYa}")
    private String defaultWatermarkText;

    @Value("${fotoya.watermark.font-size:300}")
    private int defaultFontSize;

    @Value("${fotoya.watermark.opacity:55}")
    private int defaultOpacity;

    public CloudinaryServiceImpl(Cloudinary cloudinary) {
        this.cloudinary = cloudinary;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> uploadPhoto(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new FileUploadException("El archivo de imagen no puede estar vacío.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new FileUploadException("El archivo proporcionado no es una imagen válida (debe ser JPG, PNG, WEBP, etc.).");
        }

        try {
            log.info("Subiendo imagen '{}' de tamaño {} bytes a Cloudinary en folder '{}'...", 
                    file.getOriginalFilename(), file.getSize(), folder);

            Map<String, Object> params = ObjectUtils.asMap(
                    "folder", folder,
                    "resource_type", "image"
            );

            Map uploadResult = cloudinary.uploader().upload(file.getBytes(), params);
            log.info("Imagen subida con éxito. Public ID: {}", uploadResult.get("public_id"));
            return uploadResult;
        } catch (IOException e) {
            log.error("Error al subir archivo a Cloudinary", e);
            throw new FileUploadException("Error al comunicarse con Cloudinary: " + e.getMessage(), e);
        }
    }

    @Override
    public String generateWatermarkedUrl(String publicId) {
        return generateWatermarkedUrl(publicId, defaultWatermarkText, defaultFontSize, defaultOpacity);
    }

    @Override
    public String generateWatermarkedUrl(String publicId, String watermarkText, int fontSize, int opacity) {
        if (publicId == null || publicId.isBlank()) {
            throw new IllegalArgumentException("El publicId no puede ser nulo o vacío.");
        }

        // Construcción de la capa de texto con base de alta definición para evitar pixelado al escalar
        TextLayer textLayer = new TextLayer()
                .text(watermarkText)
                .fontFamily("Arial")
                .fontSize(fontSize)
                .fontWeight("bold");

        // Transformación: la marca de agua ocupa exactamente el 40% del ancho de la imagen (w_0.4, fl_relative, c_scale),
        // adaptándose de forma automática sin importar el tamaño o resolución de la foto original.
        Transformation<?> transformation = new Transformation<>()
                .overlay(textLayer)
                .width(0.40)
                .crop("scale")
                .flags("relative")
                .color("white")
                .opacity(opacity)
                .gravity("center");

        // SEGURIDAD CRÍTICA: Se firma criptográficamente (.signed(true)) con el api_secret.
        // Esto previene que un atacante borre los parámetros de marca de agua en la URL del navegador.
        // Con 'Strict Transformations' en Cloudinary, cualquier URL sin firma válida o adulterada es rechazada.
        return cloudinary.url()
                .secure(true)
                .signed(true)
                .transformation(transformation)
                .generate(publicId);
    }

    @Override
    public String generateSignedOriginalUrl(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            throw new IllegalArgumentException("El publicId no puede ser nulo o vacío.");
        }
        // Genera la URL con firma válida para el recurso original sin marca de agua,
        // permitiendo que únicamente el backend con sus credenciales pueda descargar el binario tras pagar.
        return cloudinary.url()
                .secure(true)
                .signed(true)
                .generate(publicId);
    }

    @Override
    public String generateEphemeralSignedOriginalUrl(String publicId, String format, int expirationSeconds) {
        if (publicId == null || publicId.isBlank()) {
            throw new IllegalArgumentException("El publicId no puede ser nulo o vacío.");
        }
        try {
            long expiresAt = (System.currentTimeMillis() / 1000L) + Math.max(expirationSeconds, 60);
            String fmt = (format != null && !format.isBlank()) ? format.toLowerCase().trim() : "jpg";
            return cloudinary.privateDownload(publicId, fmt, ObjectUtils.asMap("expires_at", expiresAt));
        } catch (Exception e) {
            log.warn("Excepción al generar privateDownloadUrl en Cloudinary: {}. Fallback a signed URL.", e.getMessage());
            return generateSignedOriginalUrl(publicId);
        }
    }

    @Override
    public void deletePhoto(String publicId) {
        try {
            cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
            log.info("Imagen eliminada de Cloudinary con public_id: {}", publicId);
        } catch (IOException e) {
            log.error("Error al eliminar imagen de Cloudinary: {}", publicId, e);
            throw new FileUploadException("Error al eliminar imagen de Cloudinary: " + e.getMessage(), e);
        }
    }
}
