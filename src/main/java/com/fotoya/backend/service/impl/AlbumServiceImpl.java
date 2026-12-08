package com.fotoya.backend.service.impl;

import com.fotoya.backend.dto.AlbumCreateRequestDto;
import com.fotoya.backend.dto.AlbumResponseDto;
import com.fotoya.backend.dto.PhotoResponseDto;
import com.fotoya.backend.exception.AlbumConflictException;
import com.fotoya.backend.exception.FileUploadException;
import com.fotoya.backend.exception.ResourceNotFoundException;
import com.fotoya.backend.model.Album;
import com.fotoya.backend.repository.AlbumRepository;
import com.fotoya.backend.service.AlbumService;
import com.fotoya.backend.service.PhotoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AlbumServiceImpl implements AlbumService {

    private static final Logger log = LoggerFactory.getLogger(AlbumServiceImpl.class);

    private final AlbumRepository albumRepository;
    private final PhotoService photoService;

    public AlbumServiceImpl(AlbumRepository albumRepository, PhotoService photoService) {
        this.albumRepository = albumRepository;
        this.photoService = photoService;
    }

    @Override
    @Transactional
    public AlbumResponseDto createAlbum(AlbumCreateRequestDto requestDto) {
        log.info("Creando nuevo álbum: '{}' para fotógrafo: '{}'", requestDto.getTitle(), requestDto.getPhotographerName());

        String cleanTitle = requestDto.getTitle().trim();
        // Validar unicidad del nombre del álbum
        if (albumRepository.existsByTitleIgnoreCase(cleanTitle)) {
            throw new IllegalArgumentException("Ya existe un álbum con el nombre '" + cleanTitle + "'. El nombre del álbum debe ser único.");
        }

        String accessCode = resolveAccessCode(requestDto.getAccessCode(), cleanTitle);

        Album album = new Album(
                cleanTitle,
                requestDto.getDescription(),
                requestDto.getPhotographerName().trim(),
                accessCode,
                requestDto.getDefaultPhotoPrice()
        );
        if (requestDto.getPin() != null && !requestDto.getPin().isBlank()) {
            album.setPin(requestDto.getPin().trim());
        }

        Album savedAlbum = albumRepository.save(album);
        log.info("Álbum creado exitosamente con ID: {} y accessCode: '{}'", savedAlbum.getId(), savedAlbum.getAccessCode());

        return AlbumResponseDto.fromEntity(savedAlbum, false);
    }

    @Override
    @Transactional
    public AlbumResponseDto createAlbumWithPhotos(String title, String description, String photographerName, BigDecimal defaultPhotoPrice, List<MultipartFile> files) {
        return createAlbumWithPhotos(title, description, photographerName, defaultPhotoPrice, null, files);
    }

    @Override
    @Transactional
    public AlbumResponseDto createAlbumWithPhotos(String title, String description, String photographerName, BigDecimal defaultPhotoPrice, String pin, List<MultipartFile> files) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("El título o nombre del álbum es obligatorio.");
        }
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("Debes adjuntar al menos una fotografía para el álbum.");
        }
        if (photographerName == null || photographerName.isBlank()) {
            throw new IllegalArgumentException("El nombre del fotógrafo es obligatorio para crear un nuevo álbum.");
        }

        String cleanTitle = title.trim();

        // Validación estricta: si ya existe un álbum con este nombre → HTTP 409 Conflict
        if (albumRepository.existsByTitleIgnoreCase(cleanTitle)) {
            throw new AlbumConflictException(
                "Ya existe un álbum con el nombre '" + cleanTitle + "'. " +
                "Si deseas agregar más fotos a ese evento, utiliza el endpoint de subida a un álbum existente: " +
                "POST /api/v1/albums/{albumId}/photos/add"
            );
        }

        String accessCode = resolveAccessCode(null, cleanTitle);
        Album album = new Album(
                cleanTitle,
                description,
                photographerName.trim(),
                accessCode,
                defaultPhotoPrice
        );
        if (pin != null && !pin.isBlank()) {
            album.setPin(pin.trim());
        }
        album = albumRepository.save(album);
        log.info("Nuevo álbum '{}' creado con ID: {} y accessCode: '{}'. Subiendo {} fotos...",
                album.getTitle(), album.getId(), album.getAccessCode(), files.size());

        // Subida masiva de fotos con nombrado secuencial automático Fiesta_Retro1, Fiesta_Retro2, etc.
        String titlePrefix = cleanTitle.replaceAll("\\s+", "_");
        BigDecimal finalPrice = (defaultPhotoPrice != null && defaultPhotoPrice.compareTo(BigDecimal.ZERO) > 0)
                ? defaultPhotoPrice
                : null;

        List<PhotoResponseDto> uploadedDtos = photoService.uploadPhotosBatch(
                files, album.getAccessCode(), titlePrefix, description, photographerName.trim(), finalPrice);

        // Mapear con los DTOs de las fotos recién subidas para que photoCount y photos reflejen la cantidad exacta
        Album reloaded = albumRepository.findById(album.getId()).orElse(album);
        return AlbumResponseDto.fromEntityWithPhotoDtos(reloaded, uploadedDtos);
    }

    @Override
    @Transactional
    public AlbumResponseDto addPhotosToAlbum(Long albumId, List<MultipartFile> files, BigDecimal price, String description, String photographerName) {
        if (files == null || files.isEmpty()) {
            throw new FileUploadException("Debes adjuntar al menos una foto para agregar al álbum.");
        }

        Album album = albumRepository.findById(albumId)
                .orElseThrow(() -> new ResourceNotFoundException("Álbum no encontrado con ID: " + albumId));

        String resolvedPhotographer = (photographerName != null && !photographerName.isBlank())
                ? photographerName.trim()
                : album.getPhotographerName();

        BigDecimal resolvedPrice = (price != null && price.compareTo(BigDecimal.ZERO) > 0)
                ? price
                : album.getDefaultPhotoPrice();

        String titlePrefix = album.getTitle().replaceAll("\\s+", "_");

        log.info("Agregando {} fotos al álbum existente '{}' (ID: {})...",
                files.size(), album.getTitle(), albumId);

        photoService.uploadPhotosBatch(
                files, album.getAccessCode(), titlePrefix, description, resolvedPhotographer, resolvedPrice);

        // Obtener la lista completa y actualizada de fotos del álbum desde la BD
        List<PhotoResponseDto> allPhotos = photoService.getPhotosByAlbumAccessCode(album.getAccessCode());
        Album reloaded = albumRepository.findById(albumId).orElse(album);
        log.info("Álbum '{}' ahora tiene {} fotos en total.", reloaded.getTitle(), allPhotos.size());
        return AlbumResponseDto.fromEntityWithPhotoDtos(reloaded, allPhotos);
    }

    @Override
    @Transactional(readOnly = true)
    public AlbumResponseDto getAlbumByAccessCode(String identifier) {
        Album album = findAlbumByIdentifier(identifier);
        return AlbumResponseDto.fromEntity(album, true);
    }

    @Override
    @Transactional
    public AlbumResponseDto updateAlbumPrice(String identifier, BigDecimal newPrice) {
        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El precio debe ser mayor a cero.");
        }
        Album album = findAlbumByIdentifier(identifier);
        album.setDefaultPhotoPrice(newPrice);

        if (album.getPhotos() != null) {
            for (com.fotoya.backend.model.Photo p : album.getPhotos()) {
                p.setPrice(newPrice);
            }
        }
        Album saved = albumRepository.save(album);
        log.info("Precio del álbum '{}' y de todas sus fotos actualizado a: {}", album.getTitle(), newPrice);
        return AlbumResponseDto.fromEntity(saved, true);
    }

    @Override
    @Transactional
    public AlbumResponseDto updateAlbumPin(String identifier, String newPin) {
        Album album = findAlbumByIdentifier(identifier);
        if (newPin == null || newPin.trim().isBlank() || "null".equalsIgnoreCase(newPin.trim())) {
            album.setPin(null);
            log.info("PIN eliminado del álbum '{}' (accessCode: {}). Ahora es de acceso libre.", album.getTitle(), album.getAccessCode());
        } else {
            album.setPin(newPin.trim());
            log.info("PIN configurado exitosamente para el álbum '{}' (accessCode: {}).", album.getTitle(), album.getAccessCode());
        }
        Album saved = albumRepository.save(album);
        return AlbumResponseDto.fromEntity(saved, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AlbumResponseDto> searchAlbumsByTitle(String title) {
        if (title == null || title.isBlank()) {
            return getAllAlbums();
        }
        return albumRepository.findByTitleContainingIgnoreCaseOrderByCreatedAtDesc(title.trim()).stream()
                .map(album -> AlbumResponseDto.fromEntity(album, false))
                .collect(Collectors.toList());
    }

    private Album findAlbumByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("El código o nombre del álbum es obligatorio.");
        }
        String clean = identifier.trim();
        return albumRepository.findByAccessCode(clean)
                .or(() -> albumRepository.findByTitleIgnoreCase(clean))
                .orElseThrow(() -> new ResourceNotFoundException("Álbum no encontrado con nombre o código: " + identifier));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AlbumResponseDto> getAlbumsByPhotographer(String photographerName) {
        return albumRepository.findByPhotographerNameIgnoreCaseOrderByCreatedAtDesc(photographerName.trim()).stream()
                .map(album -> AlbumResponseDto.fromEntity(album, false))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AlbumResponseDto> getAllAlbums() {
        return albumRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(album -> AlbumResponseDto.fromEntity(album, false))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteAlbum(Long id) {
        Album album = albumRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Álbum no encontrado con ID: " + id));

        albumRepository.delete(album);
        log.info("Álbum con ID {} eliminado exitosamente", id);
    }

    /**
     * Resuelve o genera un código de acceso único tipo slug para compartir el álbum.
     */
    private String resolveAccessCode(String requestedCode, String title) {
        if (requestedCode != null && !requestedCode.isBlank()) {
            String sanitized = toSlug(requestedCode);
            if (albumRepository.existsByAccessCode(sanitized)) {
                return sanitized + "-" + UUID.randomUUID().toString().substring(0, 4);
            }
            return sanitized;
        }

        String baseSlug = toSlug(title);
        if (baseSlug.isBlank()) {
            baseSlug = "album";
        }

        String candidate = baseSlug;
        if (albumRepository.existsByAccessCode(candidate)) {
            candidate = baseSlug + "-" + UUID.randomUUID().toString().substring(0, 4);
        }
        return candidate;
    }

    @Override
    @Transactional(readOnly = true)
    public com.fotoya.backend.dto.AlbumPublicResponseDto getPublicAlbumByAccessCode(String accessCode) {
        Album album = albumRepository.findByAccessCode(accessCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Álbum público no encontrado con código: " + accessCode));

        boolean hasPin = album.getPin() != null && !album.getPin().isBlank();
        return com.fotoya.backend.dto.AlbumPublicResponseDto.fromEntity(album, hasPin);
    }

    @Override
    @Transactional(readOnly = true)
    public com.fotoya.backend.dto.AlbumPublicResponseDto unlockAlbum(String accessCode, String pin) {
        Album album = albumRepository.findByAccessCode(accessCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Álbum público no encontrado con código: " + accessCode));

        if (album.getPin() != null && !album.getPin().isBlank()) {
            if (pin == null || !pin.trim().equals(album.getPin().trim())) {
                throw new com.fotoya.backend.exception.PaymentException("PIN incorrecto para desbloquear este álbum.");
            }
        }

        return com.fotoya.backend.dto.AlbumPublicResponseDto.fromEntity(album, false);
    }

    private String toSlug(String input) {
        if (input == null) {
            return "";
        }
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD);
        String withoutAccents = normalized.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return withoutAccents.toLowerCase(Locale.ENGLISH)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
