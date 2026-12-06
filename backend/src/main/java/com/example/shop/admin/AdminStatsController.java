package com.example.shop.admin;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class AdminStatsController {
    private final StatsService statsService;

    @GetMapping("/admin/stats")
    public StatsService.Stats stats() {
        return statsService.stats();
    }
}
