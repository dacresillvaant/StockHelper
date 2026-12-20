package com.mateusz.stockassistant.researchmodule.telegram;

import com.mateusz.stockassistant.researchmodule.telegram.dto.TelegramMessage;
import com.mateusz.stockassistant.researchmodule.telegram.dto.TelegramMessageEntity;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Finds the URL in a Telegram message using its entities (no regex) and treats the rest of the text as the user note.
 * Uses {@code text}/{@code entities}, or {@code caption}/{@code caption_entities} for media messages.
 */
@Component
public class TelegramMessageParser {

    static final String TYPE_URL = "url";
    static final String TYPE_TEXT_LINK = "text_link";

    public record ParsedMessage(String url, String note) {}

    public Optional<ParsedMessage> parse(TelegramMessage message) {
        if (message == null) {
            return Optional.empty();
        }
        String text = message.text();
        List<TelegramMessageEntity> entities = message.entities();
        if (text == null) {
            text = message.caption();
            entities = message.captionEntities();
        }
        if (text == null || entities == null || entities.isEmpty()) {
            return Optional.empty();
        }

        final String fullText = text;
        Comparator<TelegramMessageEntity> byOffset = Comparator.comparingInt(TelegramMessageEntity::offset);
        Optional<TelegramMessageEntity> first = entities.stream()
                .filter(e -> isUsable(e, fullText))
                .min(byOffset);
        if (first.isEmpty()) {
            return Optional.empty();
        }

        TelegramMessageEntity entity = first.get();
        if (TYPE_TEXT_LINK.equals(entity.type())) {
            // The URL is hidden behind link text, which stays part of the note
            String url = entity.url().trim();
            String note = fullText.trim();
            return Optional.of(new ParsedMessage(url, note));
        }

        int start = entity.offset();
        int end = entity.offset() + entity.length();
        String url = fullText.substring(start, end).trim();
        String note = removeRange(fullText, start, end);
        return Optional.of(new ParsedMessage(url, note));
    }

    private static boolean isUsable(TelegramMessageEntity entity, String text) {
        if (TYPE_URL.equals(entity.type())) {
            return entity.offset() >= 0 && entity.length() > 0 && entity.offset() + entity.length() <= text.length();
        }
        return TYPE_TEXT_LINK.equals(entity.type()) && entity.url() != null && !entity.url().isBlank();
    }

    private static String removeRange(String text, int start, int end) {
        String before = text.substring(0, start);
        String after = text.substring(end);
        String beforeTrimmed = before.stripTrailing();
        String afterTrimmed = after.stripLeading();
        if (beforeTrimmed.isEmpty() || afterTrimmed.isEmpty()) {
            return (beforeTrimmed + afterTrimmed).trim();
        }
        int whitespaceBeforeStart = beforeTrimmed.length();
        int whitespaceAfterEnd = after.length() - afterTrimmed.length();
        String whitespaceBefore = before.substring(whitespaceBeforeStart);
        String whitespaceAfter = after.substring(0, whitespaceAfterEnd);
        boolean lineBreak = whitespaceBefore.contains("\n") || whitespaceAfter.contains("\n");
        return (beforeTrimmed + (lineBreak ? "\n" : " ") + afterTrimmed).trim();
    }
}
