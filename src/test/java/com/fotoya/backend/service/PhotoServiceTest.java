package com.fotoya.backend.service;

import com.fotoya.backend.dto.PhotoResponseDto;
import com.fotoya.backend.exception.ResourceNotFoundException;
import com.fotoya.backend.model.Photo;
import com.fotoya.backend.repository.AlbumRepository;
import com.fotoya.backend.repository.PhotoRepository;
import com.fotoya.backend.service.impl.PhotoServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PhotoServiceTest {

    @Mock
    private PhotoRepository photoRepository;

    @Mock
    private AlbumRepository albumRepository;

    @Mock
    private CloudinaryService cloudinaryService;

    @InjectMocks
    private PhotoServiceImpl photoService;

    private MockMultipartFile sampleFile;

    @BeforeEach
    void setUp() {
        // Cabecera JPEG válida (Magic Bytes: 0xFF, 0xD8, 0xFF, 0xE0...) para cumplir con validación defensiva
        byte[] validJpegBytes = new byte[] {
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
                0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01,
                0x01, 0x01, 0x00, 0x60, 0x00, 0x60, 0x00, 0x00
        };

        sampleFile = new MockMultipartFile(
                "file",
                "atardecer.jpg",
                "image/jpeg",
                validJpegBytes
        );
    }

    @Test
    @DisplayName("Debe subir la foto, generar marca de agua 'FotoYa' y guardar en base de datos")
    void shouldUploadPhotoAndGenerateWatermark() {
        // Arrange
        Map<String, Object> uploadResult = new HashMap<>();
        uploadResult.put("public_id", "fotoya/photos/sample_123");
        uploadResult.put("secure_url", "https://res.cloudinary.com/demo/image/upload/sample_123.jpg");
        uploadResult.put("format", "jpg");
        uploadResult.put("width", 1920);
        uploadResult.put("height", 1080);
        uploadResult.put("bytes", 154200L);

        String watermarkedUrl = "https://res.cloudinary.com/demo/image/upload/c_scale,co_white,fl_relative,g_center,l_text:Arial_200_bold:FotoYa,o_55,w_0.4/sample_123.jpg";

        Photo savedEntity = new Photo(
                "Atardecer en la Playa",
                "Hermosa puesta de sol en Mar del Plata",
                "Juan Pérez",
                (String) uploadResult.get("secure_url"),
                watermarkedUrl,
                (String) uploadResult.get("public_id"),
                154200L,
                "image/jpeg",
                "jpg",
                1920,
                1080
        );
        savedEntity.setId(1L);

        when(cloudinaryService.uploadPhoto(eq(sampleFile), anyString())).thenReturn(uploadResult);
        when(cloudinaryService.generateWatermarkedUrl("fotoya/photos/sample_123")).thenReturn(watermarkedUrl);
        when(photoRepository.save(any(Photo.class))).thenReturn(savedEntity);

        // Act
        PhotoResponseDto response = photoService.uploadPhoto(
                sampleFile,
                "Atardecer en la Playa",
                "Hermosa puesta de sol en Mar del Plata",
                "Juan Pérez"
        );

        // Assert
        assertNotNull(response);
        assertEquals(1L, response.getId());
        assertEquals("Atardecer en la Playa", response.getTitle());
        assertEquals("Juan Pérez", response.getPhotographerName());
        assertEquals(watermarkedUrl, response.getWatermarkedUrl());

        verify(cloudinaryService, times(1)).uploadPhoto(eq(sampleFile), eq("fotoya/photos"));
        verify(cloudinaryService, times(1)).generateWatermarkedUrl("fotoya/photos/sample_123");
        verify(photoRepository, times(1)).save(any(Photo.class));
    }

    @Test
    @DisplayName("Debe lanzar ResourceNotFoundException si la foto solicitada no existe")
    void shouldThrowExceptionWhenPhotoNotFound() {
        when(photoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> photoService.getPhotoById(99L));
    }

    @Test
    @DisplayName("Debe eliminar la foto tanto de Cloudinary como del repositorio JPA")
    void shouldDeletePhotoFromBothCloudinaryAndDatabase() {
        Photo existing = new Photo();
        existing.setId(5L);
        existing.setCloudinaryPublicId("fotoya/photos/test_public_id");

        when(photoRepository.findById(5L)).thenReturn(Optional.of(existing));
        doNothing().when(cloudinaryService).deletePhoto("fotoya/photos/test_public_id");
        doNothing().when(photoRepository).delete(existing);

        photoService.deletePhoto(5L);

        verify(cloudinaryService, times(1)).deletePhoto("fotoya/photos/test_public_id");
        verify(photoRepository, times(1)).delete(existing);
    }
}
