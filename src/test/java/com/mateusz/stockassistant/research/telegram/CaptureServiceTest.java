package com.mateusz.stockassistant.research.telegram;

import com.mateusz.stockassistant.research.AiStatus;
import com.mateusz.stockassistant.research.ContentStatus;
import com.mateusz.stockassistant.research.ResearchItemEntity;
import com.mateusz.stockassistant.research.ResearchItemRepository;
import com.mateusz.stockassistant.research.ResearchProperties;
import com.mateusz.stockassistant.research.ResearchSource;
import com.mateusz.stockassistant.research.telegram.dto.TelegramChat;
import com.mateusz.stockassistant.research.telegram.dto.TelegramChatType;
import com.mateusz.stockassistant.research.telegram.dto.TelegramMessage;
import com.mateusz.stockassistant.research.telegram.dto.TelegramMessageEntity;
import com.mateusz.stockassistant.research.telegram.dto.TelegramUser;
import com.mateusz.stockassistant.research.url.SourceDetector;
import com.mateusz.stockassistant.research.url.UrlNormalizer;
import com.mateusz.stockassistant.utils.TestListener;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.util.ReflectionTestUtils;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

@Listeners(TestListener.class)
public class CaptureServiceTest {

    private static final long USER_ID = 4242L;
    private static final long CHAT_ID = 4242L;
    private static final long MESSAGE_ID = 77L;

    @Mock
    private ResearchItemRepository researchItemRepository;
    @Mock
    private TelegramClient telegramClient;

    private CaptureService captureService;

    private AutoCloseable closeable;

    @BeforeMethod
    public void setUp() {
        closeable = MockitoAnnotations.openMocks(this);
        ResearchProperties researchProperties = new ResearchProperties();
        ReflectionTestUtils.setField(researchProperties, "telegramAllowedUserId", USER_ID);
        // created per test so it always holds the fresh mocks (@InjectMocks would keep the first instance)
        captureService = new CaptureService(researchItemRepository, telegramClient, new TelegramMessageParser(),
                new UrlNormalizer(), new SourceDetector(), researchProperties);

        when(researchItemRepository.save(any(ResearchItemEntity.class))).thenAnswer(invocation -> {
            ResearchItemEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(142L);
            }
            return entity;
        });
    }

    @AfterMethod
    public void tearDown() throws Exception {
        closeable.close();
    }

    private static TelegramMessage message(long fromId, TelegramChatType chatType, String text, String url) {
        List<TelegramMessageEntity> entities = List.of();
        if (url != null) {
            int offset = text.indexOf(url);
            int length = url.length();
            TelegramMessageEntity urlEntity = new TelegramMessageEntity("url", offset, length, null);
            entities = List.of(urlEntity);
        }
        TelegramUser user = new TelegramUser(fromId);
        TelegramChat chat = new TelegramChat(CHAT_ID, chatType);
        return new TelegramMessage(MESSAGE_ID, user, chat, text, entities, null, null);
    }

    private static TelegramMessage message(String text, String url) {
        return message(USER_ID, TelegramChatType.PRIVATE, text, url);
    }

    /**
     * Asserts that {@code actual} was set by the call made between {@code from} and {@code to}.
     */
    private static void assertSetBetween(LocalDateTime actual, LocalDateTime from, LocalDateTime to) {
        assertNotNull(actual);
        assertFalse(actual.isBefore(from), actual + " is before " + from);
        assertFalse(actual.isAfter(to), actual + " is after " + to);
    }

    private static ResearchItemEntity existingItem(String note) {
        LocalDateTime threeDaysAgo = LocalDateTime.now().minusDays(3);
        return ResearchItemEntity.builder()
                .id(97L)
                .createdDate(threeDaysAgo)
                .modifiedDate(threeDaysAgo)
                .telegramChatId(CHAT_ID)
                .telegramMessageId(1L)
                .url("https://www.reddit.com/r/stocks/comments/abc/?utm_source=share")
                .normalizedUrl("https://reddit.com/r/stocks/comments/abc")
                .source(ResearchSource.REDDIT)
                .userNote(note)
                .build();
    }

    @Test(testName = "Should save new item with URL, normalized URL, source, note and PENDING statuses and reply with its id")
    public void shouldSaveNewItem() {
        String url = "https://www.reddit.com/r/stocks/comments/abc/?utm_source=share";
        when(researchItemRepository.findByNormalizedUrl(anyString())).thenReturn(Optional.empty());

        TelegramMessage telegramMessage = message("PLTR bull case " + url, url);
        LocalDateTime before = LocalDateTime.now();
        captureService.handleMessage(telegramMessage);
        LocalDateTime after = LocalDateTime.now();

        ArgumentCaptor<ResearchItemEntity> captor = ArgumentCaptor.forClass(ResearchItemEntity.class);
        verify(researchItemRepository).save(captor.capture());
        ResearchItemEntity saved = captor.getValue();
        assertEquals(saved.getUrl(), url);
        assertEquals(saved.getNormalizedUrl(), "https://reddit.com/r/stocks/comments/abc");
        assertEquals(saved.getSource(), ResearchSource.REDDIT);
        assertEquals(saved.getUserNote(), "PLTR bull case");
        Long expectedChatId = CHAT_ID;
        Long expectedMessageId = MESSAGE_ID;
        assertEquals(saved.getTelegramChatId(), expectedChatId);
        assertEquals(saved.getTelegramMessageId(), expectedMessageId);
        assertEquals(saved.getContentStatus(), ContentStatus.PENDING);
        assertEquals(saved.getAiStatus(), AiStatus.PENDING);
        assertEquals(saved.getContentAttempts(), 0);
        assertEquals(saved.getAiAttempts(), 0);
        assertFalse(saved.isFailureNotified());
        assertSetBetween(saved.getCreatedDate(), before, after);
        assertEquals(saved.getModifiedDate(), saved.getCreatedDate());

        verify(telegramClient).sendMessage(CHAT_ID, "✅ Saved as #142\nProcessing in background...", MESSAGE_ID);
    }

    @Test(testName = "Should store null note when message contains only the URL")
    public void shouldSaveNewItemWithoutNote() {
        String url = "https://example.com/a";
        when(researchItemRepository.findByNormalizedUrl(anyString())).thenReturn(Optional.empty());

        TelegramMessage telegramMessage = message(url, url);
        captureService.handleMessage(telegramMessage);

        ArgumentCaptor<ResearchItemEntity> captor = ArgumentCaptor.forClass(ResearchItemEntity.class);
        verify(researchItemRepository).save(captor.capture());
        assertNull(captor.getValue().getUserNote());
        assertEquals(captor.getValue().getSource(), ResearchSource.WEB);
    }

    @Test(testName = "Should skip redelivered message silently")
    public void shouldSkipRedeliveredMessage() {
        when(researchItemRepository.existsByTelegramChatIdAndTelegramMessageId(CHAT_ID, MESSAGE_ID)).thenReturn(true);

        TelegramMessage telegramMessage = message("https://example.com/a", "https://example.com/a");
        captureService.handleMessage(telegramMessage);

        verify(researchItemRepository, never()).save(any());
        verifyNoInteractions(telegramClient);
    }

    @Test(testName = "Should ignore message from other user without reply")
    public void shouldIgnoreOtherUser() {
        TelegramMessage telegramMessage = message(999L, TelegramChatType.PRIVATE, "https://example.com/a", "https://example.com/a");
        captureService.handleMessage(telegramMessage);

        verifyNoInteractions(researchItemRepository, telegramClient);
    }

    @Test(testName = "Should ignore allowed user writing in a group chat")
    public void shouldIgnoreNonPrivateChat() {
        TelegramMessage telegramMessage = message(USER_ID, TelegramChatType.GROUP, "https://example.com/a", "https://example.com/a");
        captureService.handleMessage(telegramMessage);

        verifyNoInteractions(researchItemRepository, telegramClient);
    }

    @Test(testName = "Should ignore everybody when no allowed user is configured")
    public void shouldIgnoreAllWhenNoAllowedUser() {
        ResearchProperties researchProperties = new ResearchProperties();
        captureService = new CaptureService(researchItemRepository, telegramClient, new TelegramMessageParser(),
                new UrlNormalizer(), new SourceDetector(), researchProperties);

        TelegramMessage telegramMessage = message(0L, TelegramChatType.PRIVATE, "https://example.com/a", "https://example.com/a");
        captureService.handleMessage(telegramMessage);

        verifyNoInteractions(researchItemRepository, telegramClient);
    }

    @Test(testName = "Should reply 'No URL found' and save nothing")
    public void shouldReplyNoUrlFound() {
        TelegramMessage telegramMessage = message("just a note without link", null);
        captureService.handleMessage(telegramMessage);

        verify(researchItemRepository, never()).save(any());
        verify(telegramClient).sendMessage(CHAT_ID, "❌ No URL found.", MESSAGE_ID);
    }

    @Test(testName = "Should append dated note to duplicate link with different tracking params")
    public void shouldAppendNoteToDuplicate() {
        ResearchItemEntity existing = existingItem("first note");
        when(researchItemRepository.findByNormalizedUrl("https://reddit.com/r/stocks/comments/abc")).thenReturn(Optional.of(existing));
        String url = "https://reddit.com/r/stocks/comments/abc?utm_medium=android_app#comments";

        TelegramMessage telegramMessage = message(url + " second thought", url);
        LocalDate today = LocalDate.now();
        LocalDateTime before = LocalDateTime.now();
        captureService.handleMessage(telegramMessage);
        LocalDateTime after = LocalDateTime.now();

        verify(researchItemRepository).save(existing);
        assertEquals(existing.getUserNote(), "first note\n\n[" + today + "] second thought");
        assertSetBetween(existing.getModifiedDate(), before, after);
        Long expectedId = 97L;
        assertEquals(existing.getId(), expectedId);
        verify(telegramClient).sendMessage(CHAT_ID, "♻️ Already saved as #97 – note added", MESSAGE_ID);
    }

    @Test(testName = "Should not modify duplicate when message has no note")
    public void shouldNotModifyDuplicateWithoutNote() {
        ResearchItemEntity existing = existingItem("first note");
        when(researchItemRepository.findByNormalizedUrl(anyString())).thenReturn(Optional.of(existing));
        String url = "https://www.reddit.com/r/stocks/comments/abc";

        TelegramMessage telegramMessage = message(url, url);
        captureService.handleMessage(telegramMessage);

        verify(researchItemRepository, never()).save(any());
        assertEquals(existing.getUserNote(), "first note");
        verify(telegramClient).sendMessage(CHAT_ID, "♻️ Already saved as #97", MESSAGE_ID);
    }

    @Test(testName = "Should set dated note on duplicate without previous note")
    public void shouldSetNoteOnDuplicateWithoutPreviousNote() {
        ResearchItemEntity existing = existingItem(null);
        when(researchItemRepository.findByNormalizedUrl(anyString())).thenReturn(Optional.of(existing));
        String url = "https://reddit.com/r/stocks/comments/abc";

        TelegramMessage telegramMessage = message("later note " + url, url);
        LocalDate today = LocalDate.now();
        captureService.handleMessage(telegramMessage);

        assertEquals(existing.getUserNote(), "[" + today + "] later note");
    }

    @Test(testName = "Should not append the same note twice when a duplicate-link message is redelivered")
    public void shouldNotAppendSameNoteTwice() {
        ResearchItemEntity existing = existingItem("first note\n\n[2026-12-17] second thought");
        when(researchItemRepository.findByNormalizedUrl(anyString())).thenReturn(Optional.of(existing));
        String url = "https://reddit.com/r/stocks/comments/abc";

        TelegramMessage telegramMessage = message(url + " second thought", url);
        captureService.handleMessage(telegramMessage);

        verify(researchItemRepository, never()).save(any());
        assertEquals(existing.getUserNote(), "first note\n\n[2026-12-17] second thought");
        verify(telegramClient).sendMessage(CHAT_ID, "♻️ Already saved as #97", MESSAGE_ID);
    }

    @Test(testName = "Should reset FAILED stages to PENDING when a link is sent again")
    public void shouldResetFailedStagesOnDuplicate() {
        ResearchItemEntity existing = existingItem(null);
        existing.setContentStatus(ContentStatus.FAILED);
        existing.setContentAttempts(3);
        existing.setAiStatus(AiStatus.FAILED);
        existing.setAiAttempts(3);
        existing.setFailureNotified(true);
        LocalDateTime inTwoHours = LocalDateTime.now().plusHours(2);
        existing.setNextAttemptDate(inTwoHours);
        when(researchItemRepository.findByNormalizedUrl(anyString())).thenReturn(Optional.of(existing));
        String url = "https://reddit.com/r/stocks/comments/abc";

        TelegramMessage telegramMessage = message(url, url);
        LocalDateTime before = LocalDateTime.now();
        captureService.handleMessage(telegramMessage);
        LocalDateTime after = LocalDateTime.now();

        verify(researchItemRepository).save(existing);
        assertEquals(existing.getContentStatus(), ContentStatus.PENDING);
        assertEquals(existing.getContentAttempts(), 0);
        assertEquals(existing.getAiStatus(), AiStatus.PENDING);
        assertEquals(existing.getAiAttempts(), 0);
        assertFalse(existing.isFailureNotified());
        assertNull(existing.getNextAttemptDate());
        assertSetBetween(existing.getModifiedDate(), before, after);
        verify(telegramClient).sendMessage(CHAT_ID, "♻️ Already saved as #97\n🔁 Failed processing will be retried.", MESSAGE_ID);
    }

    @Test(testName = "Should keep successful stages untouched when a link is sent again")
    public void shouldNotResetSuccessfulStages() {
        ResearchItemEntity existing = existingItem(null);
        existing.setContentStatus(ContentStatus.READY);
        existing.setContentAttempts(1);
        existing.setAiStatus(AiStatus.FAILED);
        existing.setAiAttempts(3);
        when(researchItemRepository.findByNormalizedUrl(anyString())).thenReturn(Optional.of(existing));
        String url = "https://reddit.com/r/stocks/comments/abc";

        TelegramMessage telegramMessage = message(url, url);
        captureService.handleMessage(telegramMessage);

        assertEquals(existing.getContentStatus(), ContentStatus.READY);
        assertEquals(existing.getContentAttempts(), 1);
        assertEquals(existing.getAiStatus(), AiStatus.PENDING);
        assertEquals(existing.getAiAttempts(), 0);
    }

    @Test(testName = "Should keep the saved item when the reply fails")
    public void shouldNotFailWhenReplyFails() {
        when(researchItemRepository.findByNormalizedUrl(anyString())).thenReturn(Optional.empty());
        doThrow(new TelegramApiException("sendMessage failed")).when(telegramClient).sendMessage(anyLong(), anyString(), any());

        TelegramMessage telegramMessage = message("https://example.com/a", "https://example.com/a");
        captureService.handleMessage(telegramMessage);

        verify(researchItemRepository).save(any(ResearchItemEntity.class));
    }

    @Test(testName = "Should propagate database errors so the poller retries the update",
            expectedExceptions = DataAccessResourceFailureException.class)
    public void shouldPropagateDatabaseErrors() {
        when(researchItemRepository.existsByTelegramChatIdAndTelegramMessageId(CHAT_ID, MESSAGE_ID))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        try {
            TelegramMessage telegramMessage = message("https://example.com/a", "https://example.com/a");
            captureService.handleMessage(telegramMessage);
        } finally {
            verifyNoInteractions(telegramClient);
        }
    }
}
