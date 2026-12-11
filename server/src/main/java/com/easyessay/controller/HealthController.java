package com.easyessay.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final DataSource dataSource;

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        MediaType textUtf8 = MediaType.parseMediaType("text/plain; charset=utf-8");
        try (Connection conn = dataSource.getConnection()) {
            if (conn.isValid(5)) {
                return ResponseEntity.ok().contentType(textUtf8).body("OK");
            }
        } catch (Exception ignored) {
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).contentType(textUtf8).body("Unhealthy");
    }
}
