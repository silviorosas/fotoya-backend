package com.fotoya.backend.service;

import com.fotoya.backend.dto.AlbumCreateRequestDto;
import com.fotoya.backend.dto.AlbumResponseDto;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

public interface AlbumService {

    /**
     * Crea un nuevo álbum para el fotógrafo con código de acceso único para compartir.
     */
    AlbumResponseDto createAlbum(AlbumCreateRequestDto requestDto);

    /**
     * Crea un álbum y sube múltiples fotos en un único paso.
     * Valida que el nombre del álbum sea único. Las fotos se titulan automáticamente
     * con el nombre del álbum y un número secuencial (ej: Fiesta_Retro1, Fiesta_Retro2, etc).
     */
    AlbumResponseDto createAlbumWithPhotos(String title, String description, String photographerName, BigDecimal defaultPhotoPrice, List<MultipartFile> files);

    /**
     * Crea un álbum con PIN de seguridad opcional y sube múltiples fotos en un único paso.
     */
    AlbumResponseDto createAlbumWithPhotos(String title, String description, String photographerName, BigDecimal defaultPhotoPrice, String pin, List<MultipartFile> files);

    /**
     * Obtiene el álbum por su código único de acceso o por su nombre de álbum.
     * Incluye todas las fotos con la marca de agua 'FotoYa'.
     */
    AlbumResponseDto getAlbumByAccessCode(String identifier);

    /**
     * Actualiza el precio por defecto del álbum y el de todas las fotos que contiene.
     */
    AlbumResponseDto updateAlbumPrice(String identifier, BigDecimal newPrice);

    /**
     * Configura o elimina el PIN de seguridad de un álbum (para el fotógrafo).
     * Si newPin es nulo o vacío, el álbum queda libre sin clave.
     */
    AlbumResponseDto updateAlbumPin(String identifier, String newPin);

    /**
     * Busca álbumes que contengan el texto indicado en su título.
     */
    List<AlbumResponseDto> searchAlbumsByTitle(String title);

    /**
     * Obtiene todos los álbumes creados por un fotógrafo.
     */
    List<AlbumResponseDto> getAlbumsByPhotographer(String photographerName);

    /**
     * Obtiene todos los álbumes registrados en la plataforma.
     */
    List<AlbumResponseDto> getAllAlbums();

    /**
     * Elimina un álbum por su ID.
     */
    void deleteAlbum(Long id);

    /**
     * Agrega una o varias fotos a un álbum ya existente, identificado por su ID numérico.
     * Continúa la numeración secuencial según las fotos ya existentes en el álbum.
     * Si no se envía precio, hereda el defaultPhotoPrice del álbum.
     * Retorna el AlbumResponseDto actualizado con el nuevo photoCount total.
     */
    AlbumResponseDto addPhotosToAlbum(Long albumId, List<MultipartFile> files, BigDecimal price, String description, String photographerName);

    /**
     * Consulta pública de álbum por su código de acceso (omitiendo IDs numéricos internos).
     * Si el álbum tiene PIN y no está desbloqueado, se marca como bloqueado.
     */
    com.fotoya.backend.dto.AlbumPublicResponseDto getPublicAlbumByAccessCode(String accessCode);

    /**
     * Desbloquea un álbum protegido por PIN y retorna el DTO público con sus fotos.
     */
    com.fotoya.backend.dto.AlbumPublicResponseDto unlockAlbum(String accessCode, String pin);
}
