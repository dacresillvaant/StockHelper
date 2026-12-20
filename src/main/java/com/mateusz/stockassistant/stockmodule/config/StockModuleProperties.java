package com.mateusz.stockassistant.stockmodule.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Getter
@Component
public class StockModuleProperties {

    @Value("${stockmodule.alphavantage.url}")
    private String alphaVantageUrl;

    @Value("${stockmodule.alphavantage.api-key}")
    private String alphaVantageApiKey;

    @Value("${stockmodule.yahoofinance.url}")
    private String yahooFinanceUrl;

    @Value("${stockmodule.nbp.url}")
    private String nbpUrl;
}
