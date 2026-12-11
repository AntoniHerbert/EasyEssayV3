package com.easyessay.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(this::mapFieldError)
                .toList();

        return ResponseEntity.badRequest().body(Map.of(
                "message", "Validation Error",
                "errors", errors
        ));
    }

    @ExceptionHandler(AppException.class)
    public ResponseEntity<Map<String, String>> handleAppException(AppException ex) {
        return ResponseEntity.status(ex.getStatus()).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler({org.springframework.web.servlet.resource.NoResourceFoundException.class,
            org.springframework.web.HttpRequestMethodNotSupportedException.class})
    public ResponseEntity<org.springframework.core.io.Resource> handleNoRoute(Exception ex) {
        org.springframework.core.io.Resource index =
                new org.springframework.core.io.FileSystemResource(com.easyessay.config.StaticResourceConfig.DIST_PATH + "/index.html");
        if (!index.exists()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok().contentType(org.springframework.http.MediaType.TEXT_HTML).body(index);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleGeneral(Exception ex) {
        log.error("Unhandled exception: ", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Erro interno do servidor"));
    }

    private Map<String, String> mapFieldError(FieldError fe) {
        String message = switch (fe.getCode()) {
            case "NotBlank", "NotNull" -> "Este campo é obrigatório";
            case "Size" -> "Valor com tamanho inválido";
            case "Email" -> "Deve ser um email válido";
            default -> fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "Erro de validação";
        };
        return Map.of("field", fe.getField(), "message", message);
    }
}
