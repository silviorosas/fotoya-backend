package com.fotoya.backend.controller;

import com.fotoya.backend.dto.ApiResponseDto;
import com.fotoya.backend.dto.PhotoResponseDto;
import com.fotoya.backend.service.PhotoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/photos")
public class PhotoController {

    private final PhotoService photoService;

    public PhotoController(PhotoService photoService) {
        this.photoService = photoService;
    }

    /**
     * Endpoint para que el fotógrafo suba una foto con su descripción.
     * Guarda la imagen original en Cloudinary, calcula la marca de agua 'FotoYa',
     * y guarda la información en MySQL.
     *
     * Consumo: multipart/form-data
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<PhotoResponseDto>> uploadPhoto(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "photographerName", required = false) String photographerName,
            @RequestParam(value = "price", required = false) BigDecimal price,
            @RequestParam(value = "albumCode", required = false) String albumCode) {

        PhotoResponseDto responseDto = photoService.uploadPhoto(file, title, description, photographerName, price, albumCode);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.ok("Foto subida exitosamente con marca de agua 'FotoYa'", responseDto));
    }

    /**
     * Retorna el catálogo de fotos para el frontend.
     * Todas las URLs expuestas en este feed tienen la marca de agua 'FotoYa'.
     */
    @GetMapping
    public ResponseEntity<ApiResponseDto<List<PhotoResponseDto>>> getAllPhotos(
            @RequestParam(value = "photographer", required = false) String photographer,
            @RequestParam(value = "albumCode", required = false) String albumCode) {

        List<PhotoResponseDto> photos;
        if (albumCode != null && !albumCode.isBlank()) {
            photos = photoService.getPhotosByAlbumAccessCode(albumCode);
        } else if (photographer != null && !photographer.isBlank()) {
            photos = photoService.getPhotosByPhotographer(photographer);
        } else {
            photos = photoService.getAllPhotos();
        }

        return ResponseEntity.ok(ApiResponseDto.ok("Fotos obtenidas con éxito", photos));
    }

    /**
     * Obtiene el detalle de una foto individual (con marca de agua para visualización segura).
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<PhotoResponseDto>> getPhotoById(@PathVariable Long id) {
        PhotoResponseDto photo = photoService.getPhotoById(id);
        return ResponseEntity.ok(ApiResponseDto.ok("Foto encontrada", photo));
    }

    /**
     * Endpoint protegido (requiere ROLE_PHOTOGRAPHER vía JWT):
     * Obtiene una URL privada firmada efímera (válida por 5 minutos) de la foto original sin marca de agua.
     * Para compradores, la entrega oficial se realiza mediante /api/v1/orders/download/{downloadToken}.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @GetMapping("/{id}/original")
    public ResponseEntity<ApiResponseDto<String>> getOriginalPhotoUrl(@PathVariable Long id) {
        String originalUrl = photoService.getOriginalPhotoUrl(id);
        return ResponseEntity.ok(ApiResponseDto.ok("URL privada firmada temporal (5 minutos) generada con éxito", originalUrl));
    }

    /**
     * Endpoint para editar el precio de una foto individual.
     * Acepta el precio tanto por query param ?price=1500.00 como por body JSON {"price": 1500.00}.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @PatchMapping("/{id}/price")
    public ResponseEntity<ApiResponseDto<PhotoResponseDto>> updatePhotoPrice(
            @PathVariable Long id,
            @RequestParam(value = "price", required = false) BigDecimal priceParam,
            @RequestBody(required = false) java.util.Map<String, Object> body) {

        BigDecimal finalPrice = priceParam;
        if (finalPrice == null && body != null && body.containsKey("price")) {
            Object val = body.get("price");
            finalPrice = new BigDecimal(val.toString());
        }
        if (finalPrice == null) {
            throw new IllegalArgumentException("El precio es obligatorio (enviar vía ?price=... o en body JSON {\"price\": ...}).");
        }

        PhotoResponseDto updated = photoService.updatePhotoPrice(id, finalPrice);
        return ResponseEntity.ok(ApiResponseDto.ok("Precio de la foto actualizado exitosamente", updated));
    }

    /**
     * Elimina una foto tanto de la base de datos MySQL como de Cloudinary.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<Void>> deletePhoto(@PathVariable Long id) {
        photoService.deletePhoto(id);
        return ResponseEntity.ok(ApiResponseDto.ok("Foto eliminada correctamente", null));
    }

    // NUEVO PARA BORRADO MULTIPLE: Endpoint para eliminar múltiples fotos en una sola petición
    /**
     * Elimina una lista de fotos recibida en el body JSON [id1, id2, ...] tanto de MySQL como de Cloudinary.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @DeleteMapping("/batch")
    public ResponseEntity<ApiResponseDto<Void>> deletePhotosBatch(@RequestBody List<Long> ids) {
        photoService.deletePhotosBatch(ids);
        return ResponseEntity.ok(ApiResponseDto.ok("Fotos eliminadas correctamente", null));
    }
}
