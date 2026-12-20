package com.mateusz.stockassistant.researchmodule.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Part of a message text. {@code offset} and {@code length} are in UTF-16 code units, the same as Java {@code String} indexes.
 *
 * @param type e.g. "url" (the link is the text itself) or "text_link" (the link is hidden behind the text, see {@code url})
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramMessageEntity(String type, int offset, int length, String url) {}
