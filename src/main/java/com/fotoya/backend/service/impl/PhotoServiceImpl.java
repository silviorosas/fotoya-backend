package com.fotoya.backend.service.impl;

import com.fotoya.backend.dto.PhotoResponseDto;
import com.fotoya.backend.exception.FileUploadException;
import com.fotoya.backend.exception.ResourceNotFoundException;
import com.fotoya.backend.model.Album;
import com.fotoya.backend.model.Photo;
import com.fotoya.backend.repository.AlbumRepository;
import com.fotoya.backend.repository.PhotoRepository;
import com.fotoya.backend.service.CloudinaryService;
import com.fotoya.backend.service.PhotoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PhotoServiceImpl implements PhotoService {

    private static final Logger log = LoggerFactory.getLogger(PhotoServiceImpl.class);
    private static final String CLOUDINARY_FOLDER = "fotoya/photos";

    private final PhotoRepository photoRepository;
    private final AlbumRepository albumRepository;
    private final CloudinaryService cloudinaryService;

    public PhotoServiceImpl(PhotoRepository photoRepository, AlbumRepository albumRepository, CloudinaryService cloudinaryService) {
        this.photoRepository = photoRepository;
        this.albumRepository = albumRepository;
        this.cloudinaryService = cloudinaryService;
    }

    @Override
    @Transactional
    public PhotoResponseDto uploadPhoto(MultipartFile file, String title, String description, String photographerName) {
        return uploadPhoto(file, title, description, photographerName, null, null);
    }

    @Override
    @Transactional
    public PhotoResponseDto uploadPhoto(MultipartFile file, String title, String description, String photographerName, BigDecimal price, String albumAccessCode) {
        log.info("Iniciando proceso de subida para foto: '{}', fotografo: '{}', album: '{}', precio: '{}'",
                title, photographerName, albumAccessCode, price);

        // Validación defensiva de seguridad: verificar extensión y firmas binarias (magic bytes)
        validateImageFile(file);

        Album associatedAlbum = null;
        if (albumAccessCode != null && !albumAccessCode.isBlank()) {
            associatedAlbum = findAlbumByIdentifier(albumAccessCode);
        }

        // Si el título viene vacío, usamos el nombre del álbum + secuencial o el nombre de archivo como fallback
        String resolvedTitle;
        if (title != null && !title.isBlank()) {
            resolvedTitle = title.trim();
        } else if (associatedAlbum != null && associatedAlbum.getId() != null) {
            long currentCount = photoRepository.countByAlbumId(associatedAlbum.getId());
            resolvedTitle = associatedAlbum.getTitle().trim().replaceAll("\\s+", "_") + (currentCount + 1);
        } else {
            resolvedTitle = (file.getOriginalFilename() != null ? file.getOriginalFilename() : "Sin título");
        }

        // Si no se proporcionó fotógrafo explícito pero sí un álbum, usamos el fotógrafo del álbum
        String resolvedPhotographer = (photographerName != null && !photographerName.isBlank())
                ? photographerName.trim()
                : (associatedAlbum != null ? associatedAlbum.getPhotographerName() : "Fotógrafo anónimo");

        // Si el precio viene nulo pero el álbum tiene precio por defecto, heredamos el precio del álbum
        BigDecimal resolvedPrice = price;
        if (resolvedPrice != null && resolvedPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El precio de la foto debe ser mayor a cero.");
        }
        if (resolvedPrice == null && associatedAlbum != null) {
            resolvedPrice = associatedAlbum.getDefaultPhotoPrice();
        }

        // 1. Subir la imagen original en alta definición a Cloudinary
        Map<String, Object> uploadResult = cloudinaryService.uploadPhoto(file, CLOUDINARY_FOLDER);

        String publicId = (String) uploadResult.get("public_id");
        String originalUrl = (String) uploadResult.get("secure_url");
        String format = (String) uploadResult.get("format");
        Integer width = uploadResult.get("width") instanceof Number ? ((Number) uploadResult.get("width")).intValue() : null;
        Integer height = uploadResult.get("height") instanceof Number ? ((Number) uploadResult.get("height")).intValue() : null;
        Long bytes = uploadResult.get("bytes") instanceof Number ? ((Number) uploadResult.get("bytes")).longValue() : file.getSize();

        // 2. Generar dinámicamente la URL con la marca de agua 'FotoYa' (40% de ancho de la imagen)
        String watermarkedUrl = cloudinaryService.generateWatermarkedUrl(publicId);

        // 3. Crear y persistir la entidad en MySQL
        Photo photo = new Photo(
                resolvedTitle,
                description,
                resolvedPhotographer,
                originalUrl,
                watermarkedUrl,
                publicId,
                bytes,
                file.getContentType(),
                format,
                width,
                height,
                resolvedPrice,
                associatedAlbum
        );

        Photo savedPhoto = photoRepository.save(photo);
        log.info("Foto persistida exitosamente en MySQL con ID: {}", savedPhoto.getId());

        // Sincronizar relación bidireccional en memoria
        if (associatedAlbum != null) {
            associatedAlbum.addPhoto(savedPhoto);
        }

        // Si el álbum aún no tiene portada, asignamos la primera foto subida como portada
        if (associatedAlbum != null && (associatedAlbum.getCoverPhotoUrl() == null || associatedAlbum.getCoverPhotoUrl().isBlank())) {
            associatedAlbum.setCoverPhotoUrl(watermarkedUrl);
            albumRepository.save(associatedAlbum);
        }

        // 4. Retornar el DTO con la URL protegida con la marca de agua para el frontend
        return PhotoResponseDto.fromEntity(savedPhoto);
    }

    // NUEVO PARA SUBIR MULTIPLES FOTOS: Implementación de la lógica de subida masiva / batch para álbumes
    @Override
    @Transactional
    public List<PhotoResponseDto> uploadPhotosBatch(List<MultipartFile> files, String albumAccessCode, String titlePrefix, String description, String photographerName, BigDecimal price) {
        log.info("Iniciando subida masiva de {} fotos para el álbum: '{}'",
                files != null ? files.size() : 0, albumAccessCode);

        if (files == null || files.isEmpty()) {
            throw new FileUploadException("Debes seleccionar al menos un archivo para subir al álbum.");
        }

        Album associatedAlbum = null;
        if (albumAccessCode != null && !albumAccessCode.isBlank()) {
            associatedAlbum = findAlbumByIdentifier(albumAccessCode);
        }

        String resolvedPhotographer = (photographerName != null && !photographerName.isBlank())
                ? photographerName.trim()
                : (associatedAlbum != null ? associatedAlbum.getPhotographerName() : "Fotógrafo anónimo");

        BigDecimal resolvedPrice = price;
        if (resolvedPrice != null && resolvedPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El precio de las fotos debe ser mayor a cero.");
        }
        if (resolvedPrice == null && associatedAlbum != null) {
            resolvedPrice = associatedAlbum.getDefaultPhotoPrice();
        }

        List<PhotoResponseDto> uploadedPhotos = new ArrayList<>();
        int existingCount = (associatedAlbum != null && associatedAlbum.getId() != null)
                ? (int) photoRepository.countByAlbumId(associatedAlbum.getId())
                : 0;
        int validFileIndex = 1;

        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }

            // Validación defensiva de seguridad para cada archivo en subida masiva
            validateImageFile(file);

            // Las fotos toman el nombre del álbum más un número secuencial (ejemplo: Fiesta_Retro1, Fiesta_Retro2)
            String baseTitle = (titlePrefix != null && !titlePrefix.isBlank())
                    ? titlePrefix.trim()
                    : (associatedAlbum != null ? associatedAlbum.getTitle().trim() : "Foto");
            String cleanBase = baseTitle.replaceAll("\\s+", "_");
            String photoTitle = cleanBase + (existingCount + validFileIndex);

            // 1. Subir la imagen original en alta definición a Cloudinary
            Map<String, Object> uploadResult = cloudinaryService.uploadPhoto(file, CLOUDINARY_FOLDER);

            String publicId = (String) uploadResult.get("public_id");
            String originalUrl = (String) uploadResult.get("secure_url");
            String format = (String) uploadResult.get("format");
            Integer width = uploadResult.get("width") instanceof Number ? ((Number) uploadResult.get("width")).intValue() : null;
            Integer height = uploadResult.get("height") instanceof Number ? ((Number) uploadResult.get("height")).intValue() : null;
            Long bytes = uploadResult.get("bytes") instanceof Number ? ((Number) uploadResult.get("bytes")).longValue() : file.getSize();

            // 2. Generar dinámicamente la URL con la marca de agua 'FotoYa' (40% de ancho de la imagen)
            String watermarkedUrl = cloudinaryService.generateWatermarkedUrl(publicId);

            // 3. Crear y persistir la entidad en MySQL
            Photo photo = new Photo(
                    photoTitle,
                    description,
                    resolvedPhotographer,
                    originalUrl,
                    watermarkedUrl,
                    publicId,
                    bytes,
                    file.getContentType(),
                    format,
                    width,
                    height,
                    resolvedPrice,
                    associatedAlbum
            );

            Photo savedPhoto = photoRepository.save(photo);
            log.info("Foto masiva persistida con ID: {} ('{}')", savedPhoto.getId(), photoTitle);

            // Sincronizar relación bidireccional en memoria
            if (associatedAlbum != null) {
                associatedAlbum.addPhoto(savedPhoto);
            }

            // Si el álbum aún no tiene portada, asignamos la primera foto subida como portada
            if (associatedAlbum != null && (associatedAlbum.getCoverPhotoUrl() == null || associatedAlbum.getCoverPhotoUrl().isBlank())) {
                associatedAlbum.setCoverPhotoUrl(watermarkedUrl);
                albumRepository.save(associatedAlbum);
            }

            uploadedPhotos.add(PhotoResponseDto.fromEntity(savedPhoto));
            validFileIndex++;
        }

        if (uploadedPhotos.isEmpty()) {
            throw new FileUploadException("Ningún archivo válido fue enviado para la subida masiva.");
        }

        log.info("Subida masiva completada exitosamente: {} fotos asociadas al álbum '{}'",
                uploadedPhotos.size(), albumAccessCode);

        return uploadedPhotos;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PhotoResponseDto> getAllPhotos() {
        return photoRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(PhotoResponseDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PhotoResponseDto> getPhotosByAlbumAccessCode(String albumAccessCode) {
        return photoRepository.findByAlbumAccessCodeOrderByCreatedAtDesc(albumAccessCode).stream()
                .map(PhotoResponseDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PhotoResponseDto getPhotoById(Long id) {
        Photo photo = photoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Foto no encontrada con ID: " + id));
        return PhotoResponseDto.fromEntity(photo);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PhotoResponseDto> getPhotosByPhotographer(String photographerName) {
        return photoRepository.findByPhotographerNameIgnoreCaseOrderByCreatedAtDesc(photographerName).stream()
                .map(PhotoResponseDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public String getOriginalPhotoUrl(Long id) {
        Photo photo = photoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Foto no encontrada con ID: " + id));

        // A-03: Genera una URL privada firmada efímera (expiración de 5 minutos = 300 segundos)
        // para que solo el fotógrafo autenticado acceda de forma temporal sin exponer URLs permanentes
        return cloudinaryService.generateEphemeralSignedOriginalUrl(
                photo.getCloudinaryPublicId(),
                photo.getFormat(),
                300
        );
    }

    @Override
    @Transactional
    public PhotoResponseDto updatePhotoPrice(Long id, BigDecimal newPrice) {
        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El precio de la foto debe ser mayor a cero.");
        }
        Photo photo = photoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Foto no encontrada con ID: " + id));

        photo.setPrice(newPrice);
        Photo savedPhoto = photoRepository.save(photo);
        log.info("Precio de la foto {} ('{}') actualizado exitosamente a: {}", id, savedPhoto.getTitle(), newPrice);
        return PhotoResponseDto.fromEntity(savedPhoto);
    }

    @Override
    @Transactional
    public void deletePhoto(Long id) {
        Photo photo = photoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Foto no encontrada con ID: " + id));

        // Si la foto pertenece a un álbum y era su foto de portada, actualizamos la portada con otra foto
        Album album = photo.getAlbum();
        if (album != null && album.getCoverPhotoUrl() != null && album.getCoverPhotoUrl().equals(photo.getWatermarkedUrl())) {
            List<Photo> remainingPhotos = photoRepository.findByAlbumAccessCodeOrderByCreatedAtDesc(album.getAccessCode());
            String nextCoverUrl = remainingPhotos.stream()
                    .filter(p -> !p.getId().equals(id))
                    .map(Photo::getWatermarkedUrl)
                    .findFirst()
                    .orElse(null);
            album.setCoverPhotoUrl(nextCoverUrl);
            albumRepository.save(album);
            log.info("Portada del álbum '{}' actualizada tras borrar foto {}: {}", album.getAccessCode(), id, nextCoverUrl);
        }

        // Eliminar de Cloudinary
        cloudinaryService.deletePhoto(photo.getCloudinaryPublicId());

        // Eliminar de MySQL
        photoRepository.delete(photo);
        log.info("Foto con ID {} eliminada de la base de datos y Cloudinary", id);
    }

    // NUEVO PARA BORRADO MULTIPLE: Implementación de borrado en lote de fotos por IDs
    @Override
    @Transactional
    public void deletePhotosBatch(List<Long> photoIds) {
        if (photoIds == null || photoIds.isEmpty()) {
            return;
        }
        log.info("Iniciando borrado en lote de {} fotos: {}", photoIds.size(), photoIds);
        for (Long id : photoIds) {
            try {
                deletePhoto(id);
            } catch (ResourceNotFoundException e) {
                log.warn("Foto con ID {} no encontrada al intentar borrado masivo: {}", id, e.getMessage());
            }
        }
        log.info("Borrado en lote completado exitosamente");
    }

    /**
     * Valida de manera defensiva que el archivo sea una imagen real comprobando
     * tanto la extensión permitida como la firma binaria de bytes mágicos (Magic Bytes).
     */
    private void validateImageFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new FileUploadException("El archivo de imagen no puede estar vacío.");
        }

        // 1. Validar extensión permitida
        String originalFilename = file.getOriginalFilename();
        if (originalFilename != null && originalFilename.contains(".")) {
            String ext = originalFilename.substring(originalFilename.lastIndexOf('.') + 1).toLowerCase();
            if (!List.of("jpg", "jpeg", "png", "webp").contains(ext)) {
                throw new FileUploadException("Extensión de archivo no permitida (." + ext + "). Solo se admiten archivos .jpg, .jpeg, .png y .webp.");
            }
        }

        // 2. Validar magic bytes (firmas binarias reales para prevenir archivos ejecutables camuflados)
        try (var is = file.getInputStream()) {
            byte[] header = new byte[12];
            int bytesRead = is.read(header);
            if (bytesRead < 4) {
                throw new FileUploadException("El archivo es demasiado pequeño o está dañado.");
            }

            boolean isJpeg = (header[0] == (byte) 0xFF && header[1] == (byte) 0xD8 && header[2] == (byte) 0xFF);
            boolean isPng  = (header[0] == (byte) 0x89 && header[1] == (byte) 0x50 && header[2] == (byte) 0x4E && header[3] == (byte) 0x47);
            boolean isWebp = bytesRead >= 12 && (header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P');

            if (!isJpeg && !isPng && !isWebp) {
                throw new FileUploadException("El contenido del archivo no corresponde a una imagen válida (solo se admiten JPEG, PNG o WEBP reales).");
            }
        } catch (java.io.IOException e) {
            throw new FileUploadException("Error al inspeccionar la integridad del archivo: " + e.getMessage(), e);
        }
    }

    /**
     * Busca un álbum admitiendo tanto su código slug único (accessCode) como su título exacto.
     */
    private Album findAlbumByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return null;
        }
        String clean = identifier.trim();
        return albumRepository.findByAccessCode(clean)
                .or(() -> albumRepository.findByTitleIgnoreCase(clean))
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el álbum con código o nombre: " + identifier));
    }
}
