package com.fotoya.backend.service;

import com.fotoya.backend.dto.PhotoResponseDto;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

public interface PhotoService {

    /**
     * Sube una foto a Cloudinary, genera la URL con marca de agua 'FotoYa' y persiste los metadatos en MySQL.
     *
     * @param file Archivo de la fotografía.
     * @param title Título o nombre de la foto.
     * @param description Descripción de la toma/foto.
     * @param photographerName Nombre o alias del fotógrafo.
     * @return DTO con los detalles de la foto y la URL protegida con marca de agua para el frontend.
     */
    PhotoResponseDto uploadPhoto(MultipartFile file, String title, String description, String photographerName);

    /**
     * Sube una foto a Cloudinary asignándola opcionalmente a un álbum y con un precio determinado.
     *
     * @param file Archivo de la fotografía.
     * @param title Título de la foto.
     * @param description Descripción de la foto.
     * @param photographerName Nombre del fotógrafo.
     * @param price Precio individual de la foto.
     * @param albumAccessCode Código del álbum al que se asociará la foto (opcional).
     * @return DTO de la foto protegida con marca de agua.
     */
    PhotoResponseDto uploadPhoto(MultipartFile file, String title, String description, String photographerName, BigDecimal price, String albumAccessCode);

    // NUEVO PARA SUBIR MULTIPLES FOTOS: Contrato del servicio para subida masiva / batch de fotos a un álbum
    /**
     * Sube múltiples fotos en lote a Cloudinary y las asocia a un álbum existente.
     * Genera la marca de agua dinámica al 40% para cada una y persiste todos los registros en MySQL.
     *
     * @param files Lista de archivos de imagen a subir.
     * @param albumAccessCode Código único (slug) del álbum de destino.
     * @param titlePrefix Título base o prefijo opcional para las fotos.
     * @param description Descripción compartida opcional para las fotos.
     * @param photographerName Nombre del fotógrafo (si es nulo, hereda del álbum).
     * @param price Precio individual para las fotos (si es nulo, hereda del álbum).
     * @return Lista de DTOs con las fotos subidas y protegidas con marca de agua.
     */
    List<PhotoResponseDto> uploadPhotosBatch(List<MultipartFile> files, String albumAccessCode, String titlePrefix, String description, String photographerName, BigDecimal price);

    /**
     * Retorna todas las fotos con marca de agua para mostrar en la galería/feed del frontend.
     */
    List<PhotoResponseDto> getAllPhotos();

    /**
     * Retorna todas las fotos con marca de agua de un álbum determinado por su accessCode.
     */
    List<PhotoResponseDto> getPhotosByAlbumAccessCode(String albumAccessCode);

    /**
     * Retorna una foto específica con marca de agua por su ID.
     */
    PhotoResponseDto getPhotoById(Long id);

    /**
     * Retorna las fotos de un fotógrafo específico.
     */
    List<PhotoResponseDto> getPhotosByPhotographer(String photographerName);

    /**
     * Retorna la URL original (sin marca de agua). Pensado para entrega posterior a la compra/autorización.
     */
    String getOriginalPhotoUrl(Long id);

    /**
     * Actualiza el precio individual de una foto.
     *
     * @param id Identificador de la foto.
     * @param newPrice Nuevo precio asignado.
     * @return DTO con la foto actualizada.
     */
    PhotoResponseDto updatePhotoPrice(Long id, BigDecimal newPrice);

    /**
     * Elimina la foto de la base de datos MySQL y de Cloudinary.
     */
    void deletePhoto(Long id);

    // NUEVO PARA BORRADO MULTIPLE: Borrado masivo / batch de fotos por sus IDs
    /**
     * Elimina una lista de fotos tanto de MySQL como de Cloudinary.
     * Si alguna de las fotos era portada de su álbum, actualiza automáticamente la portada.
     *
     * @param photoIds Lista de identificadores de las fotos a eliminar.
     */
    void deletePhotosBatch(List<Long> photoIds);
}
