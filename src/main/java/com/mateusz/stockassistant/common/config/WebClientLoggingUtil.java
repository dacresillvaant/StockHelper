package com.mateusz.stockassistant.common.config;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.event.Level;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import reactor.core.publisher.Mono;

@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class WebClientLoggingUtil {

    private static final String MASK = "***SENSITIVE-DATA-MASKED***";

    public static ExchangeFilterFunction logRequest() {
        return createRequestLogger(Level.INFO);
    }

    public static ExchangeFilterFunction logResponse() {
        return createResponseLogger(Level.INFO, true);
    }

    public static ExchangeFilterFunction logSensitiveRequest(Level level, String... sensitiveValuesToMask) {
        return createRequestLogger(level, sensitiveValuesToMask);
    }

    public static ExchangeFilterFunction logSensitiveResponse(Level level, boolean logBody, String... sensitiveValuesToMask) {
        return createResponseLogger(level, logBody, sensitiveValuesToMask);
    }

    public static String mask(String text, String... sensitiveValues) {
        return maskSensitiveValues(text, sensitiveValues);
    }

    private static ExchangeFilterFunction createRequestLogger(Level level, String... sensitiveValuesToMask) {
        return ExchangeFilterFunction.ofRequestProcessor(request -> {
            if (log.isEnabledForLevel(level)) {
                String url = request.url().toString();
                String maskedUrl = maskSensitiveValues(url, sensitiveValuesToMask);
                log.atLevel(level).log("Request: {} {}", request.method(), maskedUrl);
            }

            return Mono.just(request);
        });
    }

    private static ExchangeFilterFunction createResponseLogger(Level level, boolean logBody, String... sensitiveValuesToMask) {
        return ExchangeFilterFunction.ofResponseProcessor(response -> {
            if (!log.isEnabledForLevel(level)) {
                return Mono.just(response);
            }

            HttpMethod method = response.request().getMethod();
            String uri = response.request().getURI().toString();
            String maskedUri = maskSensitiveValues(uri, sensitiveValuesToMask);
            HttpStatusCode status = response.statusCode();

            if (!logBody) {
                log.atLevel(level).log("""
                        Response from: {} {}
                        Status: {}
                        """, method, maskedUri, status);
                return Mono.just(response);
            }

            return response.bodyToMono(String.class)
                    .defaultIfEmpty("")
                    .flatMap(body -> {
                        String maskedBody = maskSensitiveValues(body, sensitiveValuesToMask);
                        log.atLevel(level).log("""
                                Response from: {} {}
                                Status: {}
                                Response body: {}
                                """, method, maskedUri, status, maskedBody);

                        // Rebuild the client response, so it can be consumed again downstream
                        ClientResponse newResponse = ClientResponse.create(status)
                                .headers(headers -> headers.addAll(response.headers().asHttpHeaders()))
                                .body(body)
                                .build();

                        return Mono.just(newResponse);
                    });
        });
    }

    private static String maskSensitiveValues(String text, String... sensitiveValues) {
        if (text == null) {
            return null;
        }
        String masked = text;
        for (String sensitiveValue : sensitiveValues) {
            if (sensitiveValue != null && !sensitiveValue.isEmpty()) {
                masked = masked.replace(sensitiveValue, MASK);
            }
        }
        return masked;
    }
}