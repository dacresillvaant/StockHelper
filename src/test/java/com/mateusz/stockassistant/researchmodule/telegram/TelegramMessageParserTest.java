package com.mateusz.stockassistant.researchmodule.telegram;

import com.mateusz.stockassistant.researchmodule.telegram.TelegramMessageParser.ParsedMessage;
import com.mateusz.stockassistant.researchmodule.telegram.dto.TelegramChat;
import com.mateusz.stockassistant.researchmodule.telegram.dto.TelegramChatType;
import com.mateusz.stockassistant.researchmodule.telegram.dto.TelegramMessage;
import com.mateusz.stockassistant.researchmodule.telegram.dto.TelegramMessageEntity;
import com.mateusz.stockassistant.researchmodule.telegram.dto.TelegramUser;
import com.mateusz.stockassistant.utils.TestListener;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Optional;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

@Listeners(TestListener.class)
public class TelegramMessageParserTest {

    private TelegramMessageParser telegramMessageParser;

    @BeforeMethod
    public void setUp() {
        telegramMessageParser = new TelegramMessageParser();
    }

    private static TelegramMessage textMessage(String text, TelegramMessageEntity... entities) {
        TelegramUser user = new TelegramUser(10);
        TelegramChat chat = new TelegramChat(10, TelegramChatType.PRIVATE);
        List<TelegramMessageEntity> entityList = List.of(entities);
        return new TelegramMessage(1, user, chat, text, entityList, null, null);
    }

    private static TelegramMessageEntity urlEntity(String text, String url) {
        int offset = text.indexOf(url);
        int length = url.length();
        return new TelegramMessageEntity("url", offset, length, null);
    }

    @Test
    public void shouldParseUrlOnly() {
        String text = "https://example.com/a";
        TelegramMessageEntity entity = urlEntity(text, text);
        TelegramMessage message = textMessage(text, entity);

        Optional<ParsedMessage> result = telegramMessageParser.parse(message);

        ParsedMessage parsed = result.orElseThrow();
        assertEquals(parsed, new ParsedMessage("https://example.com/a", ""));
    }

    @Test
    public void shouldParseNoteBeforeAndAfterUrl() {
        String url = "https://example.com/a?b=1";
        String text = "Ciekawy artykuł " + url + " o PLTR";
        TelegramMessageEntity entity = urlEntity(text, url);
        TelegramMessage message = textMessage(text, entity);

        Optional<ParsedMessage> result = telegramMessageParser.parse(message);

        ParsedMessage parsed = result.orElseThrow();
        assertEquals(parsed.url(), url);
        assertEquals(parsed.note(), "Ciekawy artykuł o PLTR");
    }

    @Test
    public void shouldKeepLineBreakWhereUrlWasRemoved() {
        String url = "https://example.com/a";
        String text = "first line\n" + url + "\nsecond line";
        TelegramMessageEntity entity = urlEntity(text, url);
        TelegramMessage message = textMessage(text, entity);

        Optional<ParsedMessage> result = telegramMessageParser.parse(message);

        ParsedMessage parsed = result.orElseThrow();
        assertEquals(parsed.note(), "first line\nsecond line");
    }

    @Test
    public void shouldUseUtf16OffsetsWithEmoji() {
        String url = "https://example.com/a";
        String text = "🚀 rakieta " + url + " note";
        // Telegram counts the emoji as 2 UTF-16 code units, like Java
        int urlLength = url.length();
        TelegramMessageEntity entity = new TelegramMessageEntity("url", 11, urlLength, null);
        TelegramMessage message = textMessage(text, entity);

        Optional<ParsedMessage> result = telegramMessageParser.parse(message);

        ParsedMessage parsed = result.orElseThrow();
        assertEquals(parsed.url(), url);
        assertEquals(parsed.note(), "🚀 rakieta note");
    }

    @Test
    public void shouldTakeFirstUrlByOffset() {
        String first = "https://first.com";
        String second = "https://second.com";
        String text = first + " and " + second;
        TelegramMessageEntity secondEntity = urlEntity(text, second);
        TelegramMessageEntity firstEntity = urlEntity(text, first);
        TelegramMessage message = textMessage(text, secondEntity, firstEntity);

        Optional<ParsedMessage> result = telegramMessageParser.parse(message);

        ParsedMessage parsed = result.orElseThrow();
        assertEquals(parsed.url(), first);
        assertEquals(parsed.note(), "and " + second);
    }

    @Test
    public void shouldParseTextLinkAndKeepLinkTextAsNote() {
        String text = "Read this article please";
        TelegramMessageEntity entity = new TelegramMessageEntity("text_link", 5, 12, "https://example.com/hidden");
        TelegramMessage message = textMessage(text, entity);

        Optional<ParsedMessage> result = telegramMessageParser.parse(message);

        ParsedMessage parsed = result.orElseThrow();
        assertEquals(parsed.url(), "https://example.com/hidden");
        assertEquals(parsed.note(), "Read this article please");
    }

    @Test
    public void shouldIgnoreOtherEntityTypes() {
        String text = "#tag @someone bold";
        TelegramMessageEntity hashtag = new TelegramMessageEntity("hashtag", 0, 4, null);
        TelegramMessageEntity mention = new TelegramMessageEntity("mention", 5, 8, null);
        TelegramMessage message = textMessage(text, hashtag, mention);

        Optional<ParsedMessage> result = telegramMessageParser.parse(message);

        assertTrue(result.isEmpty());
    }

    @Test
    public void shouldReturnEmptyWithoutEntities() {
        TelegramMessage emptyEntitiesMessage = textMessage("no link here");
        TelegramMessage nullEntitiesMessage = new TelegramMessage(1, null, null, "text", null, null, null);

        Optional<ParsedMessage> emptyEntitiesResult = telegramMessageParser.parse(emptyEntitiesMessage);
        Optional<ParsedMessage> nullEntitiesResult = telegramMessageParser.parse(nullEntitiesMessage);

        assertTrue(emptyEntitiesResult.isEmpty());
        assertTrue(nullEntitiesResult.isEmpty());
    }

    @Test
    public void shouldReturnEmptyForMessageWithoutText() {
        TelegramMessage noTextMessage = new TelegramMessage(1, null, null, null, null, null, null);

        Optional<ParsedMessage> noTextResult = telegramMessageParser.parse(noTextMessage);
        Optional<ParsedMessage> nullMessageResult = telegramMessageParser.parse(null);

        assertTrue(noTextResult.isEmpty());
        assertTrue(nullMessageResult.isEmpty());
    }

    @Test
    public void shouldUseCaptionForMediaMessage() {
        String url = "https://example.com/photo";
        String caption = "screenshot " + url;
        TelegramMessageEntity entity = urlEntity(caption, url);
        List<TelegramMessageEntity> captionEntities = List.of(entity);
        TelegramMessage message = new TelegramMessage(1, null, null, null, null, caption, captionEntities);

        Optional<ParsedMessage> result = telegramMessageParser.parse(message);

        ParsedMessage parsed = result.orElseThrow();
        assertEquals(parsed.url(), url);
        assertEquals(parsed.note(), "screenshot");
    }

    @Test
    public void shouldIgnoreUrlEntityOutsideText() {
        TelegramMessageEntity broken = new TelegramMessageEntity("url", 5, 100, null);
        TelegramMessage message = textMessage("short", broken);

        Optional<ParsedMessage> result = telegramMessageParser.parse(message);

        assertTrue(result.isEmpty());
    }
}
