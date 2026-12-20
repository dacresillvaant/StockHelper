package com.mateusz.stockassistant.stockmodule.controller.nbp;

import com.mateusz.stockassistant.stockmodule.controller.nbp.dto.NbpCurrencyRateDto;
import com.mateusz.stockassistant.stockmodule.service.nbp.NbpService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/nbp")
public class NbpController {

    private final NbpService nbpService;

    @Autowired
    public NbpController(NbpService nbpService) {
        this.nbpService = nbpService;
    }

    @GetMapping("/{symbol}/{date}")
    public NbpCurrencyRateDto getPlnCurrencyRateForDate(@PathVariable String symbol, @PathVariable String date) {
        return nbpService.getPlnCurrencyRateForDate(symbol, date);
    }
}