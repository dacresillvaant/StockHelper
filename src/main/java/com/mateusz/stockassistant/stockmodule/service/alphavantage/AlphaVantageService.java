package com.mateusz.stockassistant.stockmodule.service.alphavantage;

import com.mateusz.stockassistant.common.config.WebClientLoggingUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Slf4j
@Service
public class AlphaVantageService {

    private final WebClient webClient;

    @Value("${alphavantage.api-key}")
    private String apiKey;

    @Autowired
    public AlphaVantageService(@Value("${alphavantage.url}") String baseUrl) {
        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .filters(exchangeFilterFunctions -> {
                    exchangeFilterFunctions.add(WebClientLoggingUtil.logRequest());
                    exchangeFilterFunctions.add(WebClientLoggingUtil.logResponse());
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