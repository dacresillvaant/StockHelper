package com.mateusz.stockassistant.stockmodule.controller.yahoofinance.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@AllArgsConstructor
@Builder
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class YahooTruncatedChartResponseDto {

    private Chart chart;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Chart {
        private List<Result> result;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Result {
        private Meta meta;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Meta {
        private String symbol;
        private String shortName;
        private String longName;
        private String currency;
        private String exchangeName;
        private String fullExchangeName;
        private String instrumentType;

        @JsonAlias("regularMarketPrice")
        @JsonProperty("lastPrice")
        private BigDecimal lastPrice;

        @JsonAlias("regularMarketTime")
        @JsonProperty("dateOfPrice")
        private Instant dateOfPrice;

        private BigDecimal fiftyTwoWeekHigh;
        private BigDecimal fiftyTwoWeekLow;
    }

    public Meta getMeta() {
        return this.getChart().getResult().get(0).getMeta();
    }
}