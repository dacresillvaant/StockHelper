package com.mateusz.stockassistant.research;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Settings under {@code research.*}.
 * <p>
 * {@code research.enabled} is deliberately not a field here: it is read by the
 * {@code @ConditionalOnProperty} annotations on the Telegram beans, which are created only when it is {@code true}.
 */
@Getter
@Component
public class ResearchProperties {

    /** Bot API base URL, e.g. {@code https://api.telegram.org/}. */
    @Value("${research.telegram.url}")
    private String telegramUrl;

    /** Bot API token. Part of the request URL path, so never log it. */
    @Value("${research.telegram.bot-token}")
    private String telegramBotToken;

    /** Telegram user id ({@code from.id}) allowed to use the bot. 0 = nobody. */
    @Value("${research.telegram.allowed-user-id}")
    private long telegramAllowedUserId;
}
