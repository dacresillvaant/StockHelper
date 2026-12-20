package com.mateusz.stockassistant.research.telegram;

import com.mateusz.stockassistant.research.AiStatus;
import com.mateusz.stockassistant.research.ContentStatus;
import com.mateusz.stockassistant.research.ResearchItemEntity;
import com.mateusz.stockassistant.research.ResearchItemRepository;
import com.mateusz.stockassistant.research.ResearchProperties;
import com.mateusz.stockassistant.research.ResearchSource;
import com.mateusz.stockassistant.research.telegram.TelegramMessageParser.ParsedMessage;
import com.mateusz.stockassistant.research.telegram.dto.TelegramMessage;
import com.mateusz.stockassistant.research.telegram.dto.TelegramChatType;
import com.mateusz.stockassistant.research.url.SourceDetector;
import com.mateusz.stockassistant.research.url.UrlNormalizer;
import com.mateusz.stockassistant.tools.Utils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Saves a Telegram message as a {@link ResearchItemEntity} and replies to it.
 * <p>
 * Database errors are thrown, so the poller retries the same update. Reply errors are only logged:
 * the item is already saved, and a redelivery would be skipped anyway.
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "research", name = "enabled", havingValue = "true")
public class CaptureService {

    static final String REPLY_NO_URL = "❌ No URL found.";
    static final String REPLY_SAVED = "✅ Saved as #%d\nProcessing in background...";
    static final String REPLY_DUPLICATE = "♻️ Already saved as #%d";
    static final String REPLY_NOTE_ADDED = " – note added";
    static final String REPLY_RETRY = "\n🔁 Failed processing will be retried.";

    private final ResearchItemRepository researchItemRepository;
    private final TelegramClient telegramClient;
    private final TelegramMessageParser telegramMessageParser;
    private final UrlNormalizer urlNormalizer;
    private final SourceDetector sourceDetector;
    private final ResearchProperties researchProperties;

    @Autowired
    public CaptureService(ResearchItemRepository researchItemRepository, TelegramClient telegramClient, TelegramMessageParser telegramMessageParser,
                          UrlNormalizer urlNormalizer, SourceDetector sourceDetector, ResearchProperties researchProperties) {
        this.researchItemRepository = researchItemRepository;
        this.telegramClient = telegramClient;
        this.telegramMessageParser = telegramMessageParser;
        this.urlNormalizer = urlNormalizer;
        this.sourceDetector = sourceDetector;
        this.researchProperties = researchProperties;
    }

    public void handleMessage(TelegramMessage message) {
        if (message == null) {
            return;
        }
        if (!isMessageFromUserAllowed(message)) {
            log.debug("Ignoring Telegram message {} from user {} in chat {} ({})",
                    message.messageId(),
                    message.from() == null ? null : message.from().id(),
                    message.chat() == null ? null : message.chat().id(),
                    message.chat() == null ? null : message.chat().type());
            return;
        }

        long chatId = message.chat().id();
        long messageId = message.messageId();
        // Media messages (photo, video, file...) carry their text in the caption instead
        String messageText = message.text() == null || message.text().isEmpty() ? message.caption() : message.text();
        String truncatedMessage = Utils.truncate(messageText, 20);

        if (researchItemRepository.existsByTelegramChatIdAndTelegramMessageId(chatId, messageId)) {
            log.info("Telegram message \"{}\", messageId: {} already captured, skipping redelivery", truncatedMessage, messageId);
            return;
        }

        Optional<ParsedMessage> parsed = telegramMessageParser.parse(message);
        if (parsed.isEmpty()) {
            log.info("Telegram message \"{}\", messageId: {} has no URL, nothing saved", truncatedMessage, messageId);
            reply(chatId, messageId, REPLY_NO_URL);
            return;
        }

        ParsedMessage parsedMessage = parsed.get();
        String replyText = captureMessage(chatId, messageId, parsedMessage);
        reply(chatId, messageId, replyText);
    }

    private boolean isMessageFromUserAllowed(TelegramMessage message) {
        long allowedUserId = researchProperties.getTelegramAllowedUserId();
        return allowedUserId > 0
                && message.from() != null
                && message.from().id() == allowedUserId
                && message.chat() != null
                && message.chat().type() == TelegramChatType.PRIVATE;
    }

    /**
     * @return reply text
     */
    private String captureMessage(long chatId, long messageId, ParsedMessage parsedMessage) {
        String url = parsedMessage.url();
        String note = parsedMessage.note();
        String normalizedUrl = urlNormalizer.normalize(url);

        Optional<ResearchItemEntity> existing = researchItemRepository.findByNormalizedUrl(normalizedUrl);
        if (existing.isPresent()) {
            ResearchItemEntity existingItem = existing.get();
            return updateDuplicate(existingItem, note);
        }

        LocalDateTime now = LocalDateTime.now();
        ResearchSource source = sourceDetector.detect(url);
        String userNote = note.isEmpty() ? null : note;
        ResearchItemEntity item = ResearchItemEntity.builder()
                .createdDate(now)
                .modifiedDate(now)
                .telegramChatId(chatId)
                .telegramMessageId(messageId)
                .url(url)
                .normalizedUrl(normalizedUrl)
                .source(source)
                .userNote(userNote)
                .contentStatus(ContentStatus.PENDING)
                .aiStatus(AiStatus.PENDING)
                .build();

        ResearchItemEntity saved = researchItemRepository.save(item);
        log.info("Captured research item #{} ({}): {}", saved.getId(), saved.getSource(), normalizedUrl);
        return REPLY_SAVED.formatted(saved.getId());
    }

    private String updateDuplicate(ResearchItemEntity item, String note) {
        boolean noteAdded = false;
        String existingNote = item.getUserNote();
        if (!note.isEmpty() && !containsNote(existingNote, note)) {
            LocalDate today = LocalDate.now();
            String datedNote = "[" + today + "] " + note;
            String updatedNote = existingNote == null || existingNote.isBlank()
                    ? datedNote
                    : existingNote + "\n\n" + datedNote;
            item.setUserNote(updatedNote);
            noteAdded = true;
        }

        // Re-sending a link is the manual retry of a failed stage
        boolean retry = false;
        if (item.getContentStatus() == ContentStatus.FAILED) {
            item.setContentStatus(ContentStatus.PENDING);
            item.setContentAttempts(0);
            retry = true;
        }
        if (item.getAiStatus() == AiStatus.FAILED) {
            item.setAiStatus(AiStatus.PENDING);
            item.setAiAttempts(0);
            retry = true;
        }
        if (retry) {
            item.setFailureNotified(false);
            item.setNextAttemptDate(null);
        }

        if (noteAdded || retry) {
            LocalDateTime now = LocalDateTime.now();
            item.setModifiedDate(now);
            researchItemRepository.save(item);
        }
        log.info("Research item #{} sent again (note added: {}, retry: {})", item.getId(), noteAdded, retry);

        return REPLY_DUPLICATE.formatted(item.getId())
                + (noteAdded ? REPLY_NOTE_ADDED : "")
                + (retry ? REPLY_RETRY : "");
    }

    /**
     * Guards against appending the same note twice when a duplicate-link message is redelivered after a restart
     * (such a message has no row of its own, so the message-id check can't catch it).
     */
    private static boolean containsNote(String existingNote, String note) {
        return existingNote != null && (existingNote.equals(note) || existingNote.contains("] " + note));
    }

    private void reply(long chatId, long messageId, String text) {
        try {
            telegramClient.sendMessage(chatId, text, messageId);
        } catch (RuntimeException e) {
            log.warn("Could not reply to Telegram message {}: {}", messageId, e.getMessage());
        }
    }
}
