package com.justwatch.api.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class WatchlistController {

    public WatchlistController() {
        throw new ResponseStatusException(
                HttpStatus.GONE,
                "Legacy endpoint removed. Use /api/me/watchlist endpoints."
        );
    }
}	