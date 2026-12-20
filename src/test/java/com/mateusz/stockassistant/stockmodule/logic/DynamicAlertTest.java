package com.mateusz.stockassistant.stockmodule.logic;

import com.mateusz.stockassistant.stockmodule.controller.alertconfig.AlertType;
import com.mateusz.stockassistant.stockmodule.controller.yahoofinance.dto.YahooTruncatedChartResponseDto;
import com.mateusz.stockassistant.stockmodule.entity.AlertConfigEntity;
import com.mateusz.stockassistant.stockmodule.service.alertconfig.AlertConfigService;
import com.mateusz.stockassistant.common.mail.MailgunEmailService;
import com.mateusz.stockassistant.stockmodule.service.stock.StockService;
import com.mateusz.stockassistant.stockmodule.service.yahoofinance.backend.YahooFinanceService;
import com.mateusz.stockassistant.common.mail.MailTemplate;
import com.mateusz.stockassistant.utils.TestListener;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import java.math.BigDecimal;
import java.util.List;

import static com.mateusz.stockassistant.stockmodule.controller.alertconfig.AlertType.INDEX_ALERT;
import static com.mateusz.stockassistant.stockmodule.controller.alertconfig.AlertType.LOW_PRICE_ALERT;
import static org.mockito.Mockito.*;

@Listeners(TestListener.class)
public class DynamicAlertTest {

    @Mock
    private YahooFinanceService yahooFinanceService;
    @Mock
    private MailgunEmailService mailgunEmailService;
    @Mock
    private AlertConfigService alertConfigService;
    @Mock
    private StockService stockService;

    private DynamicAlert dynamicAlert;

    private AutoCloseable closeable;
    private final String symbol = "V";
    private final int percentChange = 15;

    @BeforeMethod
    public void setUp() {
        closeable = MockitoAnnotations.openMocks(this);
        // created per test so it always holds the fresh mocks (@InjectMocks would keep the first instance)
        dynamicAlert = new DynamicAlert(mailgunEmailService, stockService, alertConfigService, yahooFinanceService);
        ReflectionTestUtils.setField(dynamicAlert, "mailReceiver", "receiver@test.com");
    }

    @AfterMethod
    public void tearDown() throws Exception {
        closeable.close();
    }

    private void mockAlertData(AlertType alertType, String ticker, int threshold, BigDecimal lastPrice, BigDecimal yearHigh, String longName) {
        AlertConfigEntity alertConfig = new AlertConfigEntity();
        alertConfig.setTicker(ticker);
        alertConfig.setPercentChangeThreshold(threshold);
        alertConfig.setAlertType(alertType);

        YahooTruncatedChartResponseDto.Meta meta = new YahooTruncatedChartResponseDto.Meta();
        meta.setLastPrice(lastPrice);
        meta.setFiftyTwoWeekHigh(yearHigh);
        meta.setLongName(longName);

        YahooTruncatedChartResponseDto dto = YahooTruncatedChartResponseDto.builder()
                .chart(new YahooTruncatedChartResponseDto.Chart())
                .build();

        dto.getChart().setResult(List.of(new YahooTruncatedChartResponseDto.Result()));
        dto.getChart().getResult().get(0).setMeta(meta);

        when(alertConfigService.getAlertConfigurationsByAlertType(alertType)).thenReturn(List.of(alertConfig));
        when(yahooFinanceService.getSimplifiedData(ticker)).thenReturn(dto);
    }

    @Test(testName = "Should send email notification when latest close price fallen below threshold price")
    public void testLowPriceAlertTriggered() {
//      given
        mockAlertData(LOW_PRICE_ALERT, symbol, percentChange, BigDecimal.valueOf(310), BigDecimal.valueOf(366.5400), "Visa Inc.");

//      when
        dynamicAlert.lowPriceAlert(LOW_PRICE_ALERT);

//      then
        verify(mailgunEmailService).sendEmail(anyString(), any(MailTemplate.class));
    }

    @Test(testName = "Should not send email when latest close price was above threshold price")
    public void testLowPriceAlertOmitted() {
//      given
        mockAlertData(LOW_PRICE_ALERT, symbol, percentChange, BigDecimal.valueOf(365), BigDecimal.valueOf(366.5400), "Visa Inc.");

//      when
        dynamicAlert.lowPriceAlert(LOW_PRICE_ALERT);

//      then
        verify(mailgunEmailService, never()).sendEmail(anyString(), anyString(), anyString());
        verify(mailgunEmailService, never()).sendEmail(anyString(), any(MailTemplate.class));
    }

    @Test(testName = "Should send email when latest close price is exactly equal to threshold price")
    public void testLowPriceAlertTriggeredOnEqualThreshold() {
//      given - year high 200 with 15% threshold gives alert threshold of 170
        mockAlertData(LOW_PRICE_ALERT, symbol, percentChange, BigDecimal.valueOf(170), BigDecimal.valueOf(200), "Visa Inc.");

//      when
        dynamicAlert.lowPriceAlert(LOW_PRICE_ALERT);

//      then
        verify(mailgunEmailService).sendEmail(anyString(), any(MailTemplate.class));
    }

    @Test(testName = "Should send email for index when latest close price fallen below threshold price")
    public void testIndexAlertTriggered() {
//      given
        String index = "^GSPC";
        mockAlertData(INDEX_ALERT, index, 10, BigDecimal.valueOf(5000), BigDecimal.valueOf(6000), "S&P 500");

//      when
        dynamicAlert.lowPriceAlert(INDEX_ALERT);

//      then
        verify(alertConfigService).getAlertConfigurationsByAlertType(INDEX_ALERT);
        verify(alertConfigService, never()).getAlertConfigurationsByAlertType(LOW_PRICE_ALERT);
        verify(yahooFinanceService).getSimplifiedData(index);
        verify(mailgunEmailService).sendEmail(anyString(), any(MailTemplate.class));
    }
}
