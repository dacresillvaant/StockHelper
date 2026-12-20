package com.mateusz.stockassistant.stockmodule.logic;

import com.mateusz.stockassistant.stockmodule.controller.alertconfig.AlertType;
import com.mateusz.stockassistant.stockmodule.controller.yahoofinance.dto.YahooTruncatedChartResponseDto;
import com.mateusz.stockassistant.stockmodule.entity.AlertConfigEntity;
import com.mateusz.stockassistant.stockmodule.entity.OwnedStockEntity;
import com.mateusz.stockassistant.stockmodule.service.alertconfig.AlertConfigService;
import com.mateusz.stockassistant.common.mail.MailgunEmailService;
import com.mateusz.stockassistant.stockmodule.service.stock.StockService;
import com.mateusz.stockassistant.stockmodule.service.yahoofinance.backend.YahooFinanceService;
import com.mateusz.stockassistant.common.tools.Utils;
import com.mateusz.stockassistant.common.mail.MailTemplate;
import com.mateusz.stockassistant.stockmodule.mail.MailTemplateFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class DynamicAlert {

    private final YahooFinanceService yahooFinanceService;
    private final MailgunEmailService mailgunEmailService;
    private final StockService stockService;
    private final AlertConfigService alertConfigService;

    @Value("${mailgun.default-receiver}")
    private String mailReceiver;

    @Autowired
    public DynamicAlert(MailgunEmailService mailgunEmailService, StockService stockService,
                        AlertConfigService alertConfigService, YahooFinanceService yahooFinanceService) {
        this.mailgunEmailService = mailgunEmailService;
        this.stockService = stockService;
        this.alertConfigService = alertConfigService;
        this.yahooFinanceService = yahooFinanceService;
    }

    /**
     * Sends an alert for every configured ticker whose last price is equal to or lower than
     * (fifty-two-week high reduced by the configured percent threshold).
     *
     * @param alertType which alert configurations to check, e.g. LOW_PRICE_ALERT for stocks or INDEX_ALERT for indexes
     */
    public void lowPriceAlert(AlertType alertType) {
        List<AlertConfigEntity> listOfAlertConfig = alertConfigService.getAlertConfigurationsByAlertType(alertType);

        for (AlertConfigEntity alertConfig : listOfAlertConfig) {
            String symbol = alertConfig.getTicker();
            int percentChange = alertConfig.getPercentChangeThreshold();

            YahooTruncatedChartResponseDto quote = yahooFinanceService.getSimplifiedData(symbol);
            BigDecimal lastClose = quote.getMeta().getLastPrice();
            BigDecimal yearHigh = quote.getMeta().getFiftyTwoWeekHigh();

            BigDecimal percentThreshold = new BigDecimal(100 - percentChange).divide(new BigDecimal(100), 2, RoundingMode.HALF_UP);
            BigDecimal alertThreshold = yearHigh.multiply(percentThreshold);

            log.info("[{}] Symbol: \"{}\" - last close price: {}, year high: {}, threshold for alert: {}", alertType, symbol, lastClose, yearHigh, alertThreshold);

            if (lastClose.compareTo(alertThreshold) <= 0) {
                MailTemplate mailTemplate = MailTemplateFactory.lowPriceAlertTemplate(symbol, percentChange, quote, lastClose, yearHigh, alertThreshold);
                mailgunEmailService.sendEmail(mailReceiver, mailTemplate);
            }
        }
    }

    private void compareOwnedStocksPrice(List<OwnedStockEntity> ownedStocks, Map<String, YahooTruncatedChartResponseDto> ownedStocksLatestData, int percentChangeThreshold) {

        for (OwnedStockEntity ownedStock : ownedStocks) {
            String symbol = ownedStock.getTicker();
            BigDecimal purchasePrice = ownedStock.getPurchasePrice();

            BigDecimal lastClosePrice;

            //many stocks on London Stock Exchange trade against GBX/GBp, which is equivalent to 0.01 GBP, therefore division is required
            if(ownedStock.getCurrency().equalsIgnoreCase("GBP")) {
                lastClosePrice = yahooFinanceService.getSimplifiedData(symbol).getMeta().getLastPrice().divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            } else {
                lastClosePrice = ownedStocksLatestData.get(symbol).getMeta().getLastPrice();
            }

            BigDecimal priceChange = Utils.calculatePercentChange(purchasePrice, lastClosePrice);

            if (priceChange.abs().compareTo(BigDecimal.valueOf(percentChangeThreshold)) > 0) {
                MailTemplate mailTemplate = MailTemplateFactory.ownedStockPriceAlertTemplate(ownedStock, purchasePrice, lastClosePrice, priceChange, percentChangeThreshold);
                mailgunEmailService.sendEmail(mailReceiver, mailTemplate);
            }

            log.info("Symbol: {}, purchase price: {}, last close price: {}, price change: {}%", symbol, purchasePrice, lastClosePrice, priceChange);
        }
    }

    public void ownedStockPriceAlert(int percentChangeThreshold) {
        List<OwnedStockEntity> ownedStocks = stockService.getAllStocks();
        Map<String, YahooTruncatedChartResponseDto> ownedStocksCurrentData = new HashMap<>();

        ownedStocks.forEach(s -> log.info("Found stock ticker: {}", s.getName()));
        ownedStocks.forEach(s -> {
            Utils.sleep(100); //to avoid spamming YahooFinance service too much
            ownedStocksCurrentData.put(s.getTicker(), yahooFinanceService.getSimplifiedData(s.getTicker()));
        });

        compareOwnedStocksPrice(ownedStocks, ownedStocksCurrentData, percentChangeThreshold);
    }
}