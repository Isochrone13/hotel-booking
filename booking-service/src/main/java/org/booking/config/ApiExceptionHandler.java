package org.booking.config;

import org.common.exception.ConflictException;
import org.common.exception.NotFoundException;
import org.common.exception.UnauthorizedException;
import org.common.exception.RemoteCallException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<?> unauthorized(UnauthorizedException e) {
        // чтобы любой UnauthorizedException превратился в 401 для клиента
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "UNAUTHORIZED", "message", e.getMessage()));
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<?> conflict(ConflictException e) {
        // чтобы бизнес-конфликт (например комната занята) выглядел как 409
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "CONFLICT", "message", e.getMessage()));
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<?> notFound(NotFoundException e) {
        // чтобы “не найдено” всегда возвращалось корректным 404
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "NOT_FOUND", "message", e.getMessage()));
    }

    @ExceptionHandler(RemoteCallException.class)
    public ResponseEntity<?> remote(RemoteCallException e) {
        // чтобы ошибки вызова внешнего сервиса выглядели как 502 Bad Gateway
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("error", "BAD_GATEWAY", "message", e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> validation(MethodArgumentNotValidException e) {
        // чтобы ошибки @Valid возвращались как 400, а не как ошибка сервера
        return ResponseEntity.badRequest()
                .body(Map.of("error", "BAD_REQUEST", "message", "Validation failed"));
    }
}
