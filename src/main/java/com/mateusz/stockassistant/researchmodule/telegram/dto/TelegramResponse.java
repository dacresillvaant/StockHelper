package com.mateusz.stockassistant.researchmodule.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Envelope of every Bot API response: {@code {"ok": true, "result": ...}} or {@code {"ok": false, "error_code": 409, "description": "..."}}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramResponse<T>(
        boolean ok,
        T result,
        @JsonProperty("error_code") Integer errorCode,
        String description) {}
