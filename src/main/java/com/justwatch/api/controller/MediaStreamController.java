package com.justwatch.api.controller;

import com.justwatch.api.service.MediaStorage;
import com.justwatch.api.service.SubtitleService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/media")
public class MediaStreamController {

    private static final int BUFFER_SIZE = 128 * 1024; // 128 kb
    private static final Pattern RANGE = Pattern.compile("bytes=(\\d{0,18})-(\\d{0,18})");

    private final MediaStorage mediaStorage;
    private final SubtitleService subtitleService;

    public MediaStreamController(MediaStorage mediaStorage, SubtitleService subtitleService) {
        this.mediaStorage = mediaStorage;
        this.subtitleService = subtitleService;
    }

    @GetMapping("/stream/{filename:.+}")
    public void stream(
            @PathVariable String filename,
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {
        // Filme kayıtlı olmayan dosya için de 404: dosyanın var olup olmadığı belli edilmez.
        Path filePath = mediaStorage.findStreamable(filename).orElse(null);
        if (filePath == null) {
            response.sendError(HttpStatus.NOT_FOUND.value());
            return;
        }

        long fileSize = Files.size(filePath);
        String rangeHeader = request.getHeader("Range");

        response.setContentType(MediaStorage.contentType(filename));
        response.setHeader("Accept-Ranges", "bytes");
        response.setHeader("Content-Disposition", "inline");

        if (rangeHeader == null || !rangeHeader.startsWith("bytes=")) {
           
            response.setHeader("Content-Length", String.valueOf(fileSize));
            response.setStatus(HttpServletResponse.SC_OK);
            try (InputStream in = Files.newInputStream(filePath);
                 OutputStream out = response.getOutputStream()) {
                pipe(in, out, 0, fileSize);
            }
            return;
        }

               Matcher range = RANGE.matcher(rangeHeader);
        boolean valid = range.matches() && !(range.group(1).isEmpty() && range.group(2).isEmpty());
        long start = 0;
        long end = -1;
        if (valid && range.group(1).isEmpty()) {            // "bytes=-500": son 500 bayt
            start = Math.max(0, fileSize - Long.parseLong(range.group(2)));
            end = fileSize - 1;
        } else if (valid) {                                 // "bytes=100-" ve "bytes=100-200"; fazlası dosya sonuna kırpılır
            start = Long.parseLong(range.group(1));
            end = range.group(2).isEmpty() ? fileSize - 1 : Math.min(Long.parseLong(range.group(2)), fileSize - 1);
        }

        if (start > end || start >= fileSize) {
            response.setHeader("Content-Range", "bytes */" + fileSize);
            response.sendError(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
            return;
        }

        long length = end - start + 1;
        response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
        response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + fileSize);
        response.setHeader("Content-Length", String.valueOf(length));

        try (RandomAccessFile raf = new RandomAccessFile(filePath.toFile(), "r");
             OutputStream out = response.getOutputStream()) {
            raf.seek(start);
            byte[] buf = new byte[BUFFER_SIZE];
            long remaining = length;
            while (remaining > 0) {
                int read = raf.read(buf, 0, (int) Math.min(buf.length, remaining));
                if (read == -1) break;
                out.write(buf, 0, read);
                remaining -= read;
            }
        }
    }

    @GetMapping("/subtitles/{videoId}")
    public List<SubtitleService.SubtitleDto> subtitles(@PathVariable Long videoId) {
        return subtitleService.list(videoId);
    }

    @GetMapping(value = "/subtitles/{videoId}/{lang}", produces = "text/vtt;charset=UTF-8")
    public String subtitle(@PathVariable Long videoId, @PathVariable String lang) {
        return subtitleService.webVtt(videoId, lang);
    }

    private void pipe(InputStream in, OutputStream out, long skip, long length) throws IOException {
        if (skip > 0) in.skip(skip);
        byte[] buf = new byte[BUFFER_SIZE];
        long remaining = length;
        int read;
        while (remaining > 0 && (read = in.read(buf, 0, (int) Math.min(buf.length, remaining))) != -1) {
            out.write(buf, 0, read);
            remaining -= read;
        }
    }
}
