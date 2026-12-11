package com.easyessay.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {

    public static final String DIST_PATH = resolveDistPath();

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String distUrl = "file:" + DIST_PATH + "/";

        registry.addResourceHandler("/assets/**")
                .addResourceLocations(distUrl + "assets/")
                .setCachePeriod(31536000);
    }

    static String resolveDistPath() {
        String dockerPath = "/app/src/main/resources/static/public";
        if (Files.exists(Path.of(dockerPath))) {
            return dockerPath;
        }
        String localPath = "../dist/public";
        if (Files.exists(Path.of(localPath))) {
            return Path.of(localPath).toAbsolutePath().toString();
        }
        return dockerPath;
    }
}
