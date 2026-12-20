package com.mateusz.stockassistant.researchmodule.telegram;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Getter
@Component
@ConditionalOnProperty(prefix = "researchmodule", name = "enabled", havingValue = "true")
public class TelegramProperties {

    @Value("${researchmodule.telegram.url}")
    private String url;

    @Value("${researchmodule.telegram.bot-token}")
    private String botToken;

    @Value("${researchmodule.telegram.allowed-user-id}")
    private long allowedUserId;
}
