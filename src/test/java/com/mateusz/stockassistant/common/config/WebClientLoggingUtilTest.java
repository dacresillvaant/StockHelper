package com.mateusz.stockassistant.common.config;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.mateusz.stockassistant.utils.TestListener;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.List;

import static org.testng.Assert.*;

@Listeners(TestListener.class)
public class WebClientLoggingUtilTest {

    private static final String MASK = "***SENSITIVE-DATA-MASKED***";
    private static final String TOKEN = "123456:SECRET_token";
    private static final URI URL_WITH_TOKEN = URI.create("https://api.telegram.org/bot" + TOKEN + "/getUpdates");
    private static final String BODY = "{\"ok\":true,\"result\":[]}";

    private Logger utilLogger;
    private ch.qos.logback.classic.Level originalLevel;
    private ListAppender<ILoggingEvent> appender;

    @BeforeMethod
    public void setUp() {
        utilLogger = (Logger) LoggerFactory.getLogger(WebClientLoggingUtil.class);
        originalLevel = utilLogger.getLevel();
        appender = new ListAppender<>();
        appender.start();
        utilLogger.addAppender(appender);
    }

    @AfterMethod
    public void tearDown() {
        utilLogger.detachAppender(appender);
        utilLogger.setLevel(originalLevel);
    }

    private List<String> loggedMessages() {
        return appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }

    private static ClientResponse runResponseFilter(ExchangeFilterFunction filter) {
        ClientRequest request = ClientRequest.create(HttpMethod.GET, URL_WITH_TOKEN).build();
        MockClientHttpRequest httpRequest = new MockClientHttpRequest(HttpMethod.GET, URL_WITH_TOKEN);
        ClientResponse response = ClientResponse.create(HttpStatus.OK)
                .request(httpRequest)
                .body(BODY)
                .build();
        ExchangeFunction exchange = clientRequest -> Mono.just(response);
        Mono<ClientResponse> filtered = filter.filter(request, exchange);
        return filtered.block();
    }

    private static void runRequestFilter(ExchangeFilterFunction filter) {
        ClientRequest request = ClientRequest.create(HttpMethod.GET, URL_WITH_TOKEN).build();
        ClientResponse response = ClientResponse.create(HttpStatus.OK).build();
        ExchangeFunction exchange = clientRequest -> Mono.just(response);
        Mono<ClientResponse> filtered = filter.filter(request, exchange);
        filtered.block();
    }

    @Test
    public void shouldMaskEverySensitiveValue() {
        String masked = WebClientLoggingUtil.mask("a SECRET b SECRET c OTHER", "SECRET", "OTHER");

        assertEquals(masked, "a " + MASK + " b " + MASK + " c " + MASK);
    }

    @Test
    public void shouldIgnoreNullAndEmptySensitiveValues() {
        String masked = WebClientLoggingUtil.mask("text", null, "");

        assertEquals(masked, "text");
        assertNull(WebClientLoggingUtil.mask(null, "SECRET"));
    }

    @Test
    public void shouldLogRequestWithTokenMasked() {
        ExchangeFilterFunction filter = WebClientLoggingUtil.logSensitiveRequest(Level.INFO, TOKEN);

        runRequestFilter(filter);

        List<String> messages = loggedMessages();
        assertEquals(messages, List.of("Request: GET https://api.telegram.org/bot" + MASK + "/getUpdates"));
    }

    @Test
    public void shouldLogResponseWithoutBodyAndKeepBodyReadable() {
        ExchangeFilterFunction filter = WebClientLoggingUtil.logSensitiveResponse(Level.INFO, false, TOKEN);

        ClientResponse response = runResponseFilter(filter);

        String body = response.bodyToMono(String.class).block();
        List<String> messages = loggedMessages();
        assertEquals(body, BODY);
        assertEquals(messages.size(), 1);
        assertTrue(messages.get(0).contains("https://api.telegram.org/bot" + MASK + "/getUpdates"));
        assertFalse(messages.get(0).contains("Response body"));
        assertFalse(messages.get(0).contains(TOKEN));
    }

    @Test
    public void shouldLogResponseWithMaskedBodyAndKeepBodyReadable() {
        ExchangeFilterFunction filter = WebClientLoggingUtil.logSensitiveResponse(Level.INFO, true, "result");

        ClientResponse response = runResponseFilter(filter);

        String body = response.bodyToMono(String.class).block();
        List<String> messages = loggedMessages();
        assertEquals(body, BODY);
        assertTrue(messages.get(0).contains("Response body: {\"ok\":true,\"" + MASK + "\":[]}"));
    }

    @Test
    public void shouldNotLogDebugWhenDebugIsOff() {
        utilLogger.setLevel(ch.qos.logback.classic.Level.INFO);
        ExchangeFilterFunction requestFilter = WebClientLoggingUtil.logSensitiveRequest(Level.DEBUG, TOKEN);
        ExchangeFilterFunction responseFilter = WebClientLoggingUtil.logSensitiveResponse(Level.DEBUG, false, TOKEN);

        runRequestFilter(requestFilter);
        runResponseFilter(responseFilter);

        assertTrue(appender.list.isEmpty());
    }

    @Test
    public void shouldLogDebugWhenDebugIsOn() {
        utilLogger.setLevel(ch.qos.logback.classic.Level.DEBUG);
        ExchangeFilterFunction filter = WebClientLoggingUtil.logSensitiveRequest(Level.DEBUG, TOKEN);

        runRequestFilter(filter);

        List<String> messages = loggedMessages();
        assertEquals(messages, List.of("Request: GET https://api.telegram.org/bot" + MASK + "/getUpdates"));
        assertEquals(appender.list.get(0).getLevel(), ch.qos.logback.classic.Level.DEBUG);
    }

    @Test
    public void shouldKeepDefaultLoggingAtInfoWithFullUrlAndBody() {
        ExchangeFilterFunction requestFilter = WebClientLoggingUtil.logRequest();
        ExchangeFilterFunction responseFilter = WebClientLoggingUtil.logResponse();

        runRequestFilter(requestFilter);
        runResponseFilter(responseFilter);

        List<String> messages = loggedMessages();
        assertEquals(messages.get(0), "Request: GET " + URL_WITH_TOKEN);
        assertTrue(messages.get(1).contains("Response body: " + BODY));
        assertEquals(appender.list.get(0).getLevel(), ch.qos.logback.classic.Level.INFO);
    }

}
