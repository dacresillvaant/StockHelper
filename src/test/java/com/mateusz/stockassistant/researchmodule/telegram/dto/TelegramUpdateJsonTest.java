package com.mateusz.stockassistant.researchmodule.telegram.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mateusz.stockassistant.utils.TestListener;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

/**
 * Reads Bot API JSON the way {@code TelegramClient}'s WebClient does (Spring's default Jackson setup).
 */
@Listeners(TestListener.class)
public class TelegramUpdateJsonTest {

    private static final TypeReference<TelegramResponse<List<TelegramUpdate>>> UPDATES_TYPE = new TypeReference<>() {};

    private ObjectMapper objectMapper;

    @BeforeMethod
    public void setUp() {
        objectMapper = Jackson2ObjectMapperBuilder.json().build();
    }

    private static String updatesJson(String chatType) {
        return """
                {
                  "ok": true,
                  "result": [
                    {
                      "update_id": 501,
                      "message": {
                        "message_id": 77,
                        "from": {"id": 4242, "is_bot": false, "first_name": "Test", "language_code": "pl"},
                        "chat": {"id": 4242, "first_name": "Test", "type": "%s"},
                        "date": 1797500000,
                        "text": "note https://example.com/a",
                        "entities": [{"offset": 5, "length": 21, "type": "url"}]
                      }
                    }
                  ]
                }
                """.formatted(chatType);
    }

    @Test
    public void shouldReadPrivateMessageUpdate() throws Exception {
        String json = updatesJson("private");

        TelegramResponse<List<TelegramUpdate>> response = objectMapper.readValue(json, UPDATES_TYPE);

        assertTrue(response.ok());
        TelegramUpdate update = response.result().get(0);
        TelegramMessage message = update.message();
        TelegramMessageEntity entity = message.entities().get(0);
        assertEquals(update.updateId(), 501L);
        assertEquals(message.messageId(), 77L);
        assertEquals(message.from().id(), 4242L);
        assertEquals(message.chat().id(), 4242L);
        assertEquals(message.chat().type(), TelegramChatType.PRIVATE);
        assertEquals(message.text(), "note https://example.com/a");
        assertEquals(entity.type(), "url");
        assertEquals(entity.offset(), 5);
        assertEquals(entity.length(), 21);
    }

    @Test
    public void shouldReadKnownChatTypes() throws Exception {
        String groupJson = updatesJson("group");
        String supergroupJson = updatesJson("supergroup");
        String channelJson = updatesJson("channel");

        TelegramResponse<List<TelegramUpdate>> group = objectMapper.readValue(groupJson, UPDATES_TYPE);
        TelegramResponse<List<TelegramUpdate>> supergroup = objectMapper.readValue(supergroupJson, UPDATES_TYPE);
        TelegramResponse<List<TelegramUpdate>> channel = objectMapper.readValue(channelJson, UPDATES_TYPE);

        assertEquals(group.result().get(0).message().chat().type(), TelegramChatType.GROUP);
        assertEquals(supergroup.result().get(0).message().chat().type(), TelegramChatType.SUPERGROUP);
        assertEquals(channel.result().get(0).message().chat().type(), TelegramChatType.CHANNEL);
    }

    @Test
    public void shouldMapUnknownChatTypeToUnknownInsteadOfFailing() throws Exception {
        String json = updatesJson("some_future_type");

        TelegramResponse<List<TelegramUpdate>> response = objectMapper.readValue(json, UPDATES_TYPE);

        assertEquals(response.result().get(0).message().chat().type(), TelegramChatType.UNKNOWN);
    }

    @Test
    public void shouldReadErrorResponse() throws Exception {
        String json = """
                {"ok": false, "error_code": 409, "description": "Conflict: terminated by other getUpdates request"}
                """;

        TelegramResponse<List<TelegramUpdate>> response = objectMapper.readValue(json, UPDATES_TYPE);

        Integer expectedErrorCode = 409;
        assertFalse(response.ok());
        assertEquals(response.errorCode(), expectedErrorCode);
        assertEquals(response.description(), "Conflict: terminated by other getUpdates request");
    }
}
