package com.mateusz.stockassistant.research.telegram;

import com.mateusz.stockassistant.config.WebClientLoggingUtil;
import com.mateusz.stockassistant.research.ResearchProperties;
import com.mateusz.stockassistant.research.telegram.dto.TelegramResponse;
import com.mateusz.stockassistant.research.telegram.dto.TelegramUpdate;
import io.netty.channel.ChannelOption;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal Telegram Bot API client (getUpdates long polling + sendMessage).
 * <p>
 * The bot token is part of the URL path ({@code /bot<token>/getUpdates}), so request/response logging masks it, and
 * every error this client throws is a {@link TelegramApiException} with the token masked.
 */
@Component
@ConditionalOnProperty(prefix = "research", name = "enabled", havingValue = "true")
public class TelegramClient {

    static final int LONG_POLL_TIMEOUT_SECONDS = 50;
    /** Must be longer than the long-poll timeout, or every idle poll would end in a timeout error. */
    private static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(65);
    private static final Duration BLOCK_TIMEOUT = Duration.ofSeconds(75);

    private final WebClient webClient;
    private final String botToken;

    @Autowired
    public TelegramClient(ResearchProperties researchProperties) {
        String configuredToken = researchProperties.getTelegramBotToken();
        this.botToken = configuredToken == null ? "" : configuredToken.trim();
        // Bot API paths are /bot<token>/<method>; tolerate the configured URL with or without a trailing slash
        String telegramUrl = researchProperties.getTelegramUrl();
        String baseUrl = telegramUrl.endsWith("/") ? telegramUrl : telegramUrl + "/";

        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 10_000)
                .responseTimeout(RESPONSE_TIMEOUT);

        // DEBUG and no response body: an idle long poll returns every ~50 s, and bodies contain the user's messages.
        // Captures and errors are logged at INFO/WARN by CaptureService and TelegramPoller.
        // Enable with logging.level.com.mateusz.stockassistant.config.WebClientLoggingUtil=debug
        ExchangeFilterFunction requestLogging = WebClientLoggingUtil.logSensitiveRequest(Level.DEBUG, botToken);
        ExchangeFilterFunction responseLogging = WebClientLoggingUtil.logSensitiveResponse(Level.DEBUG, false, botToken);
        ReactorClientHttpConnector connector = new ReactorClientHttpConnector(httpClient);

        this.webClient = WebClient.builder()
                .baseUrl(baseUrl + "bot" + botToken)
                .clientConnector(connector)
                .filters(exchangeFilterFunctions -> {
                    exchangeFilterFunctions.add(requestLogging);
                    exchangeFilterFunctions.add(responseLogging);
                })
                .build();
    }

    /**
     * Long polls for new messages. Blocks for up to {@value #LONG_POLL_TIMEOUT_SECONDS} s when there are none.
     *
     * @param offset last processed {@code update_id + 1}; confirms (and drops) all earlier updates
     */
    public List<TelegramUpdate> getUpdates(long offset) {
        List<String> allowedUpdates = List.of("message");
        Map<String, Object> body = Map.of(
                "offset", offset,
                "timeout", LONG_POLL_TIMEOUT_SECONDS,
                "allowed_updates", allowedUpdates);

        TelegramResponse<List<TelegramUpdate>> response = call("getUpdates", body, new ParameterizedTypeReference<>() {});
        return response.result() == null ? List.of() : response.result();
    }

    /**
     * Sends a plain-text message.
     *
     * @param replyToMessageId message to reply to, or null
     */
    public void sendMessage(long chatId, String text, Long replyToMessageId) {
        Map<String, Object> body = new HashMap<>();
        body.put("chat_id", chatId);
        body.put("text", text);
        Map<String, Object> linkPreviewOptions = Map.of("is_disabled", true);
        body.put("link_preview_options", linkPreviewOptions);
        if (replyToMessageId != null) {
            Map<String, Object> replyParameters = Map.of(
                    "message_id", replyToMessageId,
                    "allow_sending_without_reply", true);
            body.put("reply_parameters", replyParameters);
        }
        call("sendMessage", body, new ParameterizedTypeReference<TelegramResponse<Object>>() {});
    }

    private <T> TelegramResponse<T> call(String method, Object body, ParameterizedTypeReference<TelegramResponse<T>> type) {
        TelegramResponse<T> response;
        try {
            response = webClient.post()
                    .uri("/" + method)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    // exchangeToMono instead of retrieve(): WebClientResponseException messages contain the URL (and the token)
                    .exchangeToMono(clientResponse -> clientResponse.bodyToMono(type)
                            .switchIfEmpty(Mono.error(() -> new TelegramApiException(
                                    method + " failed: HTTP " + clientResponse.statusCode().value() + " with empty body"))))
                    .block(BLOCK_TIMEOUT);
        } catch (TelegramApiException e) {
            throw e;
        } catch (RuntimeException e) {
            if (hasInterruptedCause(e)) {
                Thread.currentThread().interrupt();
            }
            String error = e.toString();
            String maskedError = WebClientLoggingUtil.mask(error, botToken);
            throw new TelegramApiException(method + " failed: " + maskedError);
        }

        if (response == null) {
            throw new TelegramApiException(method + " failed: no response");
        }
        if (!response.ok()) {
            String maskedDescription = WebClientLoggingUtil.mask(response.description(), botToken);
            throw new TelegramApiException(method + " failed: " + response.errorCode() + " " + maskedDescription);
        }
        return response;
    }

    private static boolean hasInterruptedCause(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof InterruptedException) {
                return true;
            }
        }
        return false;
    }
}
