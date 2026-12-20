package com.mateusz.stockassistant.researchmodule.telegram.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Telegram {@code Chat.type}. Values Telegram may add later map to {@link #UNKNOWN} instead of failing,
 * so one unexpected value can't block reading a whole {@code getUpdates} response.
 */
@Getter
@AllArgsConstructor
public enum TelegramChatType {

    PRIVATE("private"),
    GROUP("group"),
    SUPERGROUP("supergroup"),
    CHANNEL("channel"),
    UNKNOWN("unknown");

    @JsonValue
    private final String value;

    @JsonCreator
    public static TelegramChatType fromValue(String value) {
        for (TelegramChatType type : values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        return UNKNOWN;
    }
}
