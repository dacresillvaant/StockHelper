package com.mateusz.stockassistant.research.telegram;

import com.mateusz.stockassistant.research.ResearchProperties;
import com.mateusz.stockassistant.research.telegram.dto.TelegramMessage;
import com.mateusz.stockassistant.research.telegram.dto.TelegramUpdate;
import com.mateusz.stockassistant.tools.Utils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * Long-polls Telegram on its own thread (not the scheduler pool). Started on {@link ApplicationReadyEvent},
 * stopped on shutdown. Errors are logged and followed by a backoff; the loop never dies.
 * <p>
 * The offset is kept in memory only. After a restart Telegram redelivers unconfirmed updates, and
 * {@link CaptureService} skips the ones already saved.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "research", name = "enabled", havingValue = "true")
public class TelegramPoller implements DisposableBean {

    private static final Duration MIN_BACKOFF = Duration.ofSeconds(5);
    private static final Duration MAX_BACKOFF = Duration.ofSeconds(60);
    private static final Duration SHUTDOWN_TIMEOUT = Duration.ofSeconds(10);
    /** Capture failures (e.g. database down) for one update before it is skipped and the user is told to resend. */
    static final int MAX_ATTEMPTS_PER_UPDATE = 10;
    static final String REPLY_NOT_SAVED = "⚠️ Could not save this message. Please send it again.";

    private final TelegramClient telegramClient;
    private final CaptureService captureService;
    private final ResearchProperties researchProperties;

    /** Read by the poll thread outside the lock, so it must be volatile. */
    private volatile boolean running;
    /** Only accessed in the synchronized start() and destroy(), which already make it visible across threads. */
    private Thread thread;

    private long offset = 0;
    private long failingUpdateId = -1;
    private int failingUpdateAttempts = 0;

    @Autowired
    public TelegramPoller(TelegramClient telegramClient, CaptureService captureService, ResearchProperties researchProperties) {
        this.telegramClient = telegramClient;
        this.captureService = captureService;
        this.researchProperties = researchProperties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public synchronized void start() {
        if (running) {
            return;
        }
        String token = researchProperties.getTelegramBotToken();
        if (token == null || token.isBlank() || researchProperties.getTelegramAllowedUserId() <= 0) {
            log.error("Research inbox is enabled, but TELEGRAM_BOT_TOKEN or TELEGRAM_ALLOWED_USER_ID is missing. Telegram polling not started.");
            return;
        }
        running = true;
        thread = new Thread(this::pollLoop, "telegram-poller");
        thread.setDaemon(true);
        thread.start();
        log.info("Telegram poller started");
    }

    @Override
    public synchronized void destroy() throws InterruptedException {
        running = false;
        if (thread != null) {
            thread.interrupt();
            long shutdownTimeoutMillis = SHUTDOWN_TIMEOUT.toMillis();
            thread.join(shutdownTimeoutMillis);
            log.info("Telegram poller stopped");
        }
    }

    private void pollLoop() {
        Duration backoff = MIN_BACKOFF;
        while (running) {
            try {
                pollOnce();
                backoff = MIN_BACKOFF;
            } catch (Throwable e) {
                if (!running) {
                    break;
                }
                logPollingError(e, backoff);
                // An interrupt during this sleep only comes from destroy(), which sets running=false first,
                // so the while condition ends the loop right after it
                long backoffMillis = backoff.toMillis();
                Utils.sleep(backoffMillis);
                backoff = nextBackoff(backoff);
            }
        }
        log.info("Telegram poll loop finished");
    }

    /**
     * One long-poll round: fetches pending updates and captures them in order, stopping early on shutdown.
     */
    private void pollOnce() {
        List<TelegramUpdate> updates = telegramClient.getUpdates(offset);
        for (TelegramUpdate update : updates) {
            if (!running) {
                return;
            }
            process(update);
        }
    }

    private static void logPollingError(Throwable e, Duration backoff) {
        long backoffSeconds = backoff.toSeconds();
        if (e instanceof TelegramApiException) {
            // network or API error: the message says enough (and is token-free)
            log.warn("Telegram polling error, retrying in {} s: {}", backoffSeconds, e.getMessage());
        } else {
            log.warn("Telegram capture error, retrying in {} s", backoffSeconds, e);
        }
    }

    /**
     * Doubles the backoff, capped at {@link #MAX_BACKOFF}.
     */
    private static Duration nextBackoff(Duration backoff) {
        Duration doubledBackoff = backoff.multipliedBy(2);
        return doubledBackoff.compareTo(MAX_BACKOFF) > 0 ? MAX_BACKOFF : doubledBackoff;
    }

    /**
     * Captures one update and confirms it by moving the offset past it. A capture failure is rethrown without
     * moving the offset, so the update is retried after the backoff, at most {@link #MAX_ATTEMPTS_PER_UPDATE} times.
     */
    private void process(TelegramUpdate update) {
        TelegramMessage message = update.message();
        try {
            captureService.handleMessage(message);
        } catch (RuntimeException e) {
            if (failingUpdateId != update.updateId()) {
                failingUpdateId = update.updateId();
                failingUpdateAttempts = 0;
            }
            failingUpdateAttempts++;
            if (failingUpdateAttempts < MAX_ATTEMPTS_PER_UPDATE) {
                throw new IllegalStateException("Capture of update " + update.updateId() + " failed (attempt "
                        + failingUpdateAttempts + "/" + MAX_ATTEMPTS_PER_UPDATE + "): " + e.getMessage(), e);
            }
            log.error("Capture of update {} failed {} times, skipping it", update.updateId(), failingUpdateAttempts, e);
            notifyNotSaved(message);
        }
        offset = update.updateId() + 1;
    }

    private void notifyNotSaved(TelegramMessage message) {
        if (message == null || message.chat() == null || message.from() == null
                || message.from().id() != researchProperties.getTelegramAllowedUserId()) {
            return;
        }
        try {
            telegramClient.sendMessage(message.chat().id(), REPLY_NOT_SAVED, message.messageId());
        } catch (RuntimeException e) {
            log.warn("Could not send 'not saved' reply: {}", e.getMessage());
        }
    }
}
