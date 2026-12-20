package com.mateusz.stockassistant.stockmodule.service.yahoofinance.frontend;

import java.math.BigDecimal;

public record MailTemplateData(String ticker, StockType stockType, BigDecimal currentPrice, BigDecimal lowPrice) {}