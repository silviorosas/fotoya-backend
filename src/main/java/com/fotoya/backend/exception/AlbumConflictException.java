package com.fotoya.backend.exception;

/**
 * Excepción lanzada cuando se intenta crear un álbum con un nombre que ya existe.
 * Se mapea a HTTP 409 Conflict en el GlobalExceptionHandler.
 */
public class AlbumConflictException extends RuntimeException {
    public AlbumConflictException(String message) {
        super(message);
    }
}
