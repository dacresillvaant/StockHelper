package com.mateusz.stockassistant.researchmodule.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramChat(long id, TelegramChatType type) {}
