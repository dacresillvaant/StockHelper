package com.mateusz.stockassistant.stockmodule.service.alphavantage;

import com.mateusz.stockassistant.common.config.WebClientLoggingUtil;
import com.mateusz.stockassistant.stockmodule.config.StockModuleProperties;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Slf4j
@Service
public class AlphaVantageService {

    private final WebClient webClient;
    private final String apiKey;

    @Autowired
    public AlphaVantageService(StockModuleProperties stockModuleProperties) {
        this.apiKey = stockModuleProperties.getAlphaVantageApiKey();
        String baseUrl = stockModuleProperties.getAlphaVantageUrl();

        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .filters(exchangeFilterFunctions -> {
                    exchangeFilterFunctions.add(WebClientLoggingUtil.logSensitiveRequest(Level.INFO, apiKey));
                    exchangeFilterFunctions.add(WebClientLoggingUtil.logSensitiveResponse(Level.INFO, true, apiKey));
                })
                .build();
    }

    public String getNews(String topics, String limit) {
        return webClient.get().uri(uriBuilder -> uriBuilder
                        .queryParam("function", "NEWS_SENTIMENT")
                        .queryParam("topics", topics)
                        .queryParam("limit", limit)
                        .queryParam("apikey", apiKey)
                        .build())
                .retrieve().bodyToMono(String.class).block();
    }
}