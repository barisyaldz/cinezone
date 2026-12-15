package com.justwatch.api.controller;

import com.justwatch.api.util.ImageType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@RestController
@RequestMapping("/api/avatars")
public class AvatarController {

    private static final String AVATAR_DIR = "C:/api/uploads/avatars/";

    @GetMapping("/{filename:.+}")
    public void serveAvatar(@PathVariable String filename, HttpServletResponse response) throws IOException {
        Path filePath = Paths.get(AVATAR_DIR).resolve(filename).normalize();

        // Yalnızca görsel türleri sunulur; klasöre bir şekilde girmiş .html vb. çalıştırılamaz.
        ImageType type = ImageType.ofFilename(filename).orElse(null);
        if (type == null) {
            response.sendError(HttpStatus.NOT_FOUND.value());
            return;
        }

        if (!filePath.startsWith(Paths.get(AVATAR_DIR))) {
            response.sendError(HttpStatus.FORBIDDEN.value());
            return;
        }

        if (!Files.exists(filePath) || !Files.isReadable(filePath)) {
            response.sendError(HttpStatus.NOT_FOUND.value());
            return;
        }

        response.setContentType(type.contentType());
        response.setHeader("Cache-Control", "public, max-age=86400");
        Files.copy(filePath, response.getOutputStream());
    }
}
