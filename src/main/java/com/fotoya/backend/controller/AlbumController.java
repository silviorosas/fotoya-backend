package com.fotoya.backend.controller;

import com.fotoya.backend.dto.*;
import com.fotoya.backend.exception.FileUploadException;
import com.fotoya.backend.service.AlbumService;
import com.fotoya.backend.service.PhotoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/albums")
public class AlbumController {

    private final AlbumService albumService;
    private final PhotoService photoService;

    public AlbumController(AlbumService albumService, PhotoService photoService) {
        this.albumService = albumService;
        this.photoService = photoService;
    }

    /**
     * Crea una nueva galería / álbum para un fotógrafo.
     * Genera automáticamente el código de acceso (slug) para el enlace compartible.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @PostMapping
    public ResponseEntity<ApiResponseDto<AlbumResponseDto>> createAlbum(@Valid @RequestBody AlbumCreateRequestDto requestDto) {
        AlbumResponseDto albumResponse = albumService.createAlbum(requestDto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.ok("Álbum creado exitosamente. Ya puedes compartir el enlace con tus clientes.", albumResponse));
    }

    /**
     * NUEVO: Crea un álbum y sube todas sus fotos en un único paso.
     * El nombre del álbum debe ser único. Las fotos se titulan automáticamente
     * con el nombre del álbum y un número secuencial (ejemplo: Fiesta_Retro1, Fiesta_Retro2).
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @PostMapping(value = "/with-photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<AlbumResponseDto>> createAlbumWithPhotos(
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam("photographerName") String photographerName,
            @RequestParam(value = "price", required = false) BigDecimal price,
            @RequestParam(value = "defaultPhotoPrice", required = false) BigDecimal defaultPhotoPrice,
            @RequestParam(value = "pin", required = false) String pin,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "file", required = false) List<MultipartFile> fileListFallback) {

        BigDecimal finalPrice = (price != null) ? price : defaultPhotoPrice;
        List<MultipartFile> targetFiles = (files != null && !files.isEmpty()) ? files : fileListFallback;
        if (targetFiles == null || targetFiles.isEmpty()) {
            throw new FileUploadException("Debes adjuntar al menos una foto en el campo 'files' o 'file'.");
        }

        AlbumResponseDto albumResponse = albumService.createAlbumWithPhotos(
                title, description, photographerName, finalPrice, pin, targetFiles);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.ok("Álbum creado y fotos subidas exitosamente en un solo paso", albumResponse));
    }

    /**
     * Endpoint público para consultar galería de invitados por accessCode (oculta ID numérico interno).
     */
    @GetMapping("/code/{accessCode}")
    public ResponseEntity<ApiResponseDto<AlbumPublicResponseDto>> getPublicAlbumByAccessCode(@PathVariable String accessCode) {
        AlbumPublicResponseDto album = albumService.getPublicAlbumByAccessCode(accessCode);
        return ResponseEntity.ok(ApiResponseDto.ok("Galería pública obtenida exitosamente", album));
    }

    /**
     * Endpoint público para desbloquear álbum protegido por PIN.
     */
    @PostMapping("/code/{accessCode}/unlock")
    public ResponseEntity<ApiResponseDto<AlbumPublicResponseDto>> unlockAlbum(
            @PathVariable String accessCode,
            @RequestBody(required = false) AlbumUnlockRequestDto requestDto) {
        String pin = requestDto != null ? requestDto.getPin() : null;
        AlbumPublicResponseDto album = albumService.unlockAlbum(accessCode, pin);
        return ResponseEntity.ok(ApiResponseDto.ok("Álbum desbloqueado exitosamente", album));
    }

    /**
     * Endpoint público que consulta el cliente o fotógrafo por código de acceso o por nombre exacto del álbum.
     * Retorna los datos del álbum junto a todas sus fotos con la marca de agua 'FotoYa'.
     */
    @GetMapping("/{accessCode}")
    public ResponseEntity<ApiResponseDto<AlbumResponseDto>> getAlbumByAccessCode(@PathVariable String accessCode) {
        AlbumResponseDto album = albumService.getAlbumByAccessCode(accessCode);
        return ResponseEntity.ok(ApiResponseDto.ok("Álbum obtenido exitosamente", album));
    }

    /**
     * Lista los álbumes existentes (con filtro opcional por fotógrafo o por búsqueda de nombre/título).
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @GetMapping
    public ResponseEntity<ApiResponseDto<List<AlbumResponseDto>>> getAllAlbums(
            @RequestParam(value = "photographer", required = false) String photographer,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "search", required = false) String search) {

        String searchTitle = (title != null && !title.isBlank()) ? title : search;

        List<AlbumResponseDto> albums;
        if (searchTitle != null && !searchTitle.isBlank()) {
            albums = albumService.searchAlbumsByTitle(searchTitle);
        } else if (photographer != null && !photographer.isBlank()) {
            albums = albumService.getAlbumsByPhotographer(photographer);
        } else {
            albums = albumService.getAllAlbums();
        }

        return ResponseEntity.ok(ApiResponseDto.ok("Álbumes listados con éxito", albums));
    }

    /**
     * NUEVO: Permite editar el precio de un álbum y de todas las fotos contenidas en él.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @PatchMapping("/{identifier}/price")
    public ResponseEntity<ApiResponseDto<AlbumResponseDto>> updateAlbumPrice(
            @PathVariable String identifier,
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

        AlbumResponseDto updated = albumService.updateAlbumPrice(identifier, finalPrice);
        return ResponseEntity.ok(ApiResponseDto.ok("Precio del álbum y sus fotos actualizado con éxito", updated));
    }

    /**
     * NUEVO: Permite al fotógrafo configurar, modificar o eliminar el PIN de seguridad de un álbum.
     * Acepta query param ?pin=1234 o body JSON {"pin": "1234"}.
     * Si no se envía pin o se envía vacío/null, se remueve el PIN dejando el álbum de acceso libre.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @PatchMapping("/{identifier}/pin")
    public ResponseEntity<ApiResponseDto<AlbumResponseDto>> updateAlbumPin(
            @PathVariable String identifier,
            @RequestParam(value = "pin", required = false) String pinParam,
            @RequestBody(required = false) AlbumUnlockRequestDto body) {

        String resolvedPin = pinParam;
        if (resolvedPin == null && body != null) {
            resolvedPin = body.getPin();
        }

        AlbumResponseDto updated = albumService.updateAlbumPin(identifier, resolvedPin);
        String msg = updated.isHasPin()
                ? "PIN de seguridad configurado exitosamente para el álbum"
                : "PIN de seguridad eliminado. El álbum ahora es de acceso libre";
        return ResponseEntity.ok(ApiResponseDto.ok(msg, updated));
    }

    /**
     * Permite subir una foto directamente asociada a un álbum específico.
     * Se procesa en Cloudinary con la marca de agua dinámica y se asocia al álbum.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @PostMapping(value = "/{accessCode}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<PhotoResponseDto>> uploadPhotoToAlbum(
            @PathVariable String accessCode,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "price", required = false) BigDecimal price,
            @RequestParam(value = "photographerName", required = false) String photographerName) {

        PhotoResponseDto responseDto = photoService.uploadPhoto(file, title, description, photographerName, price, accessCode);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.ok("Foto subida al álbum con éxito y protegida con marca de agua", responseDto));
    }

    // NUEVO PARA SUBIR MULTIPLES FOTOS: Endpoint para subida masiva / batch de fotos a un álbum
    /**
     * Permite subir múltiples fotos en una sola petición asociadas a un álbum específico.
     * Procesa cada imagen en Cloudinary con la marca de agua dinámica y las guarda en MySQL.
     * Acepta archivos bajo el campo 'files' o 'file'.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @PostMapping(value = "/{accessCode}/photos/batch", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<List<PhotoResponseDto>>> uploadPhotosBatchToAlbum(
            @PathVariable String accessCode,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "file", required = false) List<MultipartFile> fileListFallback,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "price", required = false) BigDecimal price,
            @RequestParam(value = "photographerName", required = false) String photographerName) {

        List<MultipartFile> targetFiles = (files != null && !files.isEmpty()) ? files : fileListFallback;
        if (targetFiles == null || targetFiles.isEmpty()) {
            throw new FileUploadException("Debes seleccionar al menos un archivo en el campo 'files' o 'file' para subir al álbum.");
        }

        List<PhotoResponseDto> responseDtos = photoService.uploadPhotosBatch(targetFiles, accessCode, title, description, photographerName, price);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.ok("Se subieron " + responseDtos.size() + " fotos al álbum con éxito y protegidas con marca de agua", responseDtos));
    }

    /**
     * Elimina un álbum por su ID.
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<Void>> deleteAlbum(@PathVariable Long id) {
        albumService.deleteAlbum(id);
        return ResponseEntity.ok(ApiResponseDto.ok("Álbum eliminado correctamente", null));
    }

    // NUEVO: Permite eliminar una foto individual directamente desde la ruta del álbum
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @DeleteMapping("/{accessCode}/photos/{photoId}")
    public ResponseEntity<ApiResponseDto<Void>> deletePhotoFromAlbum(
            @PathVariable String accessCode,
            @PathVariable Long photoId) {
        photoService.deletePhoto(photoId);
        return ResponseEntity.ok(ApiResponseDto.ok("Foto eliminada correctamente del álbum", null));
    }

    // NUEVO: Permite eliminar múltiples fotos en lote desde la ruta del álbum pasando [id1, id2, ...]
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @DeleteMapping("/{accessCode}/photos/batch")
    public ResponseEntity<ApiResponseDto<Void>> deletePhotosBatchFromAlbum(
            @PathVariable String accessCode,
            @RequestBody List<Long> photoIds) {
        photoService.deletePhotosBatch(photoIds);
        return ResponseEntity.ok(ApiResponseDto.ok("Fotos eliminadas correctamente del álbum", null));
    }

    /**
     * NUEVO: Agrega una o varias fotos a un álbum ya existente, identificado por su ID numérico.
     * Continúa la numeración secuencial de títulos de fotos según las que ya haya en el álbum.
     * Si no se envía precio, hereda el defaultPhotoPrice del álbum.
     * Ruta: POST /api/v1/albums/{albumId}/photos/add
     */
    @PreAuthorize("hasRole('PHOTOGRAPHER')")
    @PostMapping(value = "/{albumId}/photos/add", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<AlbumResponseDto>> addPhotosToExistingAlbum(
            @PathVariable Long albumId,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "file", required = false) List<MultipartFile> filesFallback,
            @RequestParam(value = "price", required = false) BigDecimal price,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "photographerName", required = false) String photographerName) {

        List<MultipartFile> targetFiles = (files != null && !files.isEmpty()) ? files : filesFallback;
        if (targetFiles == null || targetFiles.isEmpty()) {
            throw new FileUploadException("Debes adjuntar al menos una foto en el campo 'files' o 'file'.");
        }

        AlbumResponseDto response = albumService.addPhotosToAlbum(albumId, targetFiles, price, description, photographerName);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.ok("Fotos agregadas al álbum exitosamente", response));
    }
}
