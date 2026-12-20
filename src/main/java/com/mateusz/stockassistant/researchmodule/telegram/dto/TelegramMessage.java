package com.mateusz.stockassistant.researchmodule.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramMessage(
        @JsonProperty("message_id") long messageId,
        TelegramUser from,
        TelegramChat chat,
        String text,
        List<TelegramMessageEntity> entities,
        String caption,
        @JsonProperty("caption_entities") List<TelegramMessageEntity> captionEntities) {}
