package com.mateusz.stockassistant.stockmodule.controller.twelvedata.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@AllArgsConstructor
public class CurrencyRateExternalDto {
    private String symbol;
    private BigDecimal rate;
    private Long timestamp;
}