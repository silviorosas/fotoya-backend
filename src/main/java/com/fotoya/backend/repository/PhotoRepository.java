package com.fotoya.backend.repository;

import com.fotoya.backend.model.Photo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PhotoRepository extends JpaRepository<Photo, Long> {

    /**
     * Obtiene todas las fotos ordenadas por fecha de creación descendente (más recientes primero).
     */
    List<Photo> findAllByOrderByCreatedAtDesc();

    /**
     * Busca fotos filtradas por el nombre del fotógrafo.
     */
    List<Photo> findByPhotographerNameIgnoreCaseOrderByCreatedAtDesc(String photographerName);

    /**
     * Obtiene todas las fotos pertenecientes a un álbum por su código de acceso.
     */
    List<Photo> findByAlbumAccessCodeOrderByCreatedAtDesc(String accessCode);

    /**
     * Obtiene todas las fotos pertenecientes a un álbum por su ID.
     */
    List<Photo> findByAlbumIdOrderByCreatedAtDesc(Long albumId);

    /**
     * Cuenta la cantidad de fotos asociadas a un álbum por su ID.
     */
    long countByAlbumId(Long albumId);
}
