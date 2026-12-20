package com.mateusz.stockassistant.researchmodule.telegram;

/**
 * Failure of a Telegram Bot API call. The message never contains the request URL, so it is safe to log (no bot token).
 */
public class TelegramApiException extends RuntimeException {

    public TelegramApiException(String message) {
        super(message);
    }
}
