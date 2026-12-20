package com.mateusz.stockassistant.stockmodule.controller.yahoofinance;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public enum SymbolMapper {

    USDPLN("PLN=X"),
    CADPLN("CADPLN=X"),
    EURPLN("EURPLN=X");

    private final String yahooValue;
}