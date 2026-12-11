package com.easyessay.controller;

import com.easyessay.config.StaticResourceConfig;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaController {

    private final String indexPath = StaticResourceConfig.DIST_PATH + "/index.html";

    @GetMapping(value = {
            "/",
            "/{path:^(?!api|ws|health|assets).*$}",
            "/{path:^(?!api|ws|health|assets).*$}/**"
    })
    public ResponseEntity<Resource> spa() {
        Resource index = new FileSystemResource(indexPath);
        if (!index.exists()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(index);
    }
}
