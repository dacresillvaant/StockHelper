package com.mateusz.stockassistant.stockmodule.controller.trend;

import com.mateusz.stockassistant.stockmodule.logic.TrendNotifier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trend")
public class TrendNotifierController {

    private final TrendNotifier trendNotifier;

    @Autowired
    public TrendNotifierController(TrendNotifier trendNotifier) {
        this.trendNotifier = trendNotifier;
    }

    @GetMapping("/check/")
    public ResponseEntity<String> checkTrends(@RequestParam GeoScope geoScope) {
        trendNotifier.checkTrends(geoScope);
        return ResponseEntity.ok("Trend check for %s finished".formatted(geoScope.getFullName()));
    }
}