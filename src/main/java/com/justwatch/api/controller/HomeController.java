package com.justwatch.api.controller;

import com.justwatch.api.dto.HomeRowsResponseDto;
import com.justwatch.api.service.HomeRowsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HomeController {

    private final HomeRowsService homeRowsService;

    public HomeController(HomeRowsService homeRowsService) {
        this.homeRowsService = homeRowsService;
    }

    @GetMapping("/home/rows")
    public ResponseEntity<HomeRowsResponseDto> homeRows() {
        return ResponseEntity.ok(homeRowsService.getRows());
    }
}
