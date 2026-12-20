package com.mateusz.stockassistant.stockmodule.logic.scheduler;

import com.mateusz.stockassistant.stockmodule.controller.trend.GeoScope;
import com.mateusz.stockassistant.stockmodule.controller.yahoofinance.SymbolMapper;
import com.mateusz.stockassistant.stockmodule.logic.CurrencyRateNotifier;
import com.mateusz.stockassistant.stockmodule.logic.DynamicAlert;
import com.mateusz.stockassistant.stockmodule.logic.TrendNotifier;
import com.mateusz.stockassistant.stockmodule.service.yahoofinance.frontend.StockType;
import com.mateusz.stockassistant.stockmodule.service.yahoofinance.frontend.YahooFinanceAnalystInsightsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

import static com.mateusz.stockassistant.stockmodule.controller.alertconfig.AlertType.INDEX_ALERT;
import static com.mateusz.stockassistant.stockmodule.controller.alertconfig.AlertType.LOW_PRICE_ALERT;
import static com.mateusz.stockassistant.stockmodule.controller.yahoofinance.SymbolMapper.USDPLN;

@Component
public class TasksScheduler {

    private final DynamicAlert dynamicAlert;
    private final CurrencyRateNotifier currencyRateNotifier;
    private final TrendNotifier trendNotifier;
    private final YahooFinanceAnalystInsightsService yahooFinanceAnalystInsightsService;

    @Autowired
    public TasksScheduler(DynamicAlert dynamicAlert, CurrencyRateNotifier currencyRateNotifier, TrendNotifier trendNotifier,
                          YahooFinanceAnalystInsightsService yahooFinanceAnalystInsightsService) {
        this.dynamicAlert = dynamicAlert;
        this.currencyRateNotifier = currencyRateNotifier;
        this.trendNotifier = trendNotifier;
        this.yahooFinanceAnalystInsightsService = yahooFinanceAnalystInsightsService;
    }

    @Scheduled(cron = "${stockmodule.scheduler.low-price-alert}")
    public void scheduledLowPriceAlert() {
        dynamicAlert.lowPriceAlert(LOW_PRICE_ALERT);
        dynamicAlert.lowPriceAlert(INDEX_ALERT);
    }

    @Scheduled(cron = "${stockmodule.scheduler.owned-stock-alert}")
    public void scheduleOwnedStockPriceAlert() {
        dynamicAlert.ownedStockPriceAlert(30);
    }

    @Scheduled(cron = "${stockmodule.scheduler.process-currencies}")
    public void scheduledProcessCurrencyRate() {
        List<SymbolMapper> currencies = List.of(USDPLN);
        currencies.forEach(currency -> currencyRateNotifier.processCurrencyRate(currency.getYahooValue()));
    }

    @Scheduled(cron = "${stockmodule.scheduler.trend-checker}")
    public void scheduleTrendCheck() {
        for (GeoScope geoScope : GeoScope.values()) {
            trendNotifier.checkTrends(geoScope);
        }
    }

    @Scheduled(cron = "${stockmodule.scheduler.analyst-insights}")
    public void scheduleAnalystInsightsCheck() {
        Arrays.stream(StockType.values()).toList().forEach(yahooFinanceAnalystInsightsService::checkAnalystInsightsOfStocks);
    }
}