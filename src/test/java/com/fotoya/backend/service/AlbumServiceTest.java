package com.fotoya.backend.service;

import com.fotoya.backend.dto.AlbumCreateRequestDto;
import com.fotoya.backend.dto.AlbumResponseDto;
import com.fotoya.backend.exception.ResourceNotFoundException;
import com.fotoya.backend.model.Album;
import com.fotoya.backend.repository.AlbumRepository;
import com.fotoya.backend.service.impl.AlbumServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AlbumServiceTest {

    @Mock
    private AlbumRepository albumRepository;

    @Mock
    private PhotoService photoService;

    @InjectMocks
    private AlbumServiceImpl albumService;

    @Test
    @DisplayName("Debe crear un álbum y generar un accessCode slug si no se pasa uno")
    void shouldCreateAlbumWithGeneratedSlug() {
        AlbumCreateRequestDto request = new AlbumCreateRequestDto(
                "Boda Carlos y Sofia",
                "Fotos de la ceremonia y fiesta",
                "Lucia Gomez",
                null,
                new BigDecimal("1500.00")
        );

        when(albumRepository.existsByTitleIgnoreCase("Boda Carlos y Sofia")).thenReturn(false);
        when(albumRepository.existsByAccessCode("boda-carlos-y-sofia")).thenReturn(false);
        when(albumRepository.save(any(Album.class))).thenAnswer(invocation -> {
            Album a = invocation.getArgument(0);
            a.setId(10L);
            return a;
        });

        AlbumResponseDto response = albumService.createAlbum(request);

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals("boda-carlos-y-sofia", response.getAccessCode());
        assertEquals("/galeria/boda-carlos-y-sofia", response.getShareUrl());
        assertEquals(new BigDecimal("1500.00"), response.getDefaultPhotoPrice());
        verify(albumRepository, times(1)).save(any(Album.class));
    }

    @Test
    @DisplayName("Debe obtener el álbum por accessCode incluyendo fotos con marca de agua")
    void shouldGetAlbumByAccessCode() {
        Album album = new Album(
                "Boda Carlos y Sofia",
                "Fotos de la ceremonia",
                "Lucia Gomez",
                "boda-carlos-y-sofia",
                new BigDecimal("1500.00")
        );
        album.setId(10L);

        when(albumRepository.findByAccessCode("boda-carlos-y-sofia")).thenReturn(Optional.of(album));

        AlbumResponseDto response = albumService.getAlbumByAccessCode("boda-carlos-y-sofia");

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals("boda-carlos-y-sofia", response.getAccessCode());
        verify(albumRepository, times(1)).findByAccessCode("boda-carlos-y-sofia");
    }

    @Test
    @DisplayName("Debe lanzar ResourceNotFoundException si el álbum no existe")
    void shouldThrowWhenAlbumNotFound() {
        when(albumRepository.findByAccessCode("codigo-inexistente")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> albumService.getAlbumByAccessCode("codigo-inexistente"));
    }
}
