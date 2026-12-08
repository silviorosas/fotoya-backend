package com.fotoya.backend.repository;

import com.fotoya.backend.model.Album;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AlbumRepository extends JpaRepository<Album, Long> {

    /**
     * Busca un álbum a partir de su código único de acceso (usado para el enlace compartible).
     */
    Optional<Album> findByAccessCode(String accessCode);

    /**
     * Comprueba si ya existe un álbum con ese código de acceso.
     */
    boolean existsByAccessCode(String accessCode);

    /**
     * Comprueba si ya existe un álbum con ese título (ignorando mayúsculas y minúsculas).
     */
    boolean existsByTitleIgnoreCase(String title);

    /**
     * Busca un álbum a partir de su título exacto (ignorando mayúsculas y minúsculas).
     */
    Optional<Album> findByTitleIgnoreCase(String title);

    /**
     * Busca álbumes cuyo título contenga la palabra clave especificada.
     */
    List<Album> findByTitleContainingIgnoreCaseOrderByCreatedAtDesc(String title);

    /**
     * Lista los álbumes de un fotógrafo en específico, ordenados cronológicamente descendente.
     */
    List<Album> findByPhotographerNameIgnoreCaseOrderByCreatedAtDesc(String photographerName);

    /**
     * Lista todos los álbumes ordenados por fecha de creación descendente.
     */
    List<Album> findAllByOrderByCreatedAtDesc();
}
