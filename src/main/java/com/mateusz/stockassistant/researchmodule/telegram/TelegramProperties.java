package com.mateusz.stockassistant.researchmodule.telegram;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Getter
@Component
@ConditionalOnProperty(prefix = "research", name = "enabled", havingValue = "true")
public class TelegramProperties {

    /** Bot API base URL, e.g. {@code https://api.telegram.org/}. */
    @Value("${research.telegram.url}")
    private String url;

    /** Bot API token. Part of the request URL path, so never log it. */
    @Value("${research.telegram.bot-token}")
    private String botToken;

    /** Telegram user id ({@code from.id}) allowed to use the bot. 0 = nobody. */
    @Value("${research.telegram.allowed-user-id}")
    private long allowedUserId;
}
