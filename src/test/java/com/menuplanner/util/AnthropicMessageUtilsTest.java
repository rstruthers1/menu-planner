package com.menuplanner.util;

import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.TextBlock;
import com.anthropic.models.messages.ThinkingBlock;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.menuplanner.util.AnthropicMessageUtils.jsonFromAnthropicMessage;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AnthropicMessageUtilsTest {

    private static final String JSON = "{\"name\": \"Soup\"}";

    @Test
    void returnsPlainJsonWithoutSurroundingWhitespace() {
        Message message = messageWith(text("\n  " + JSON + "  \n"));

        assertThat(jsonFromAnthropicMessage(message, "{}")).isEqualTo(JSON);
    }

    @Test
    void removesFenceWithLanguageName() {
        Message message = messageWith(text("```json\n" + JSON + "\n```"));

        assertThat(jsonFromAnthropicMessage(message, "{}")).isEqualTo(JSON);
    }

    @Test
    void removesFenceWithoutLanguageName() {
        Message message = messageWith(text("```\n" + JSON + "\n```"));

        assertThat(jsonFromAnthropicMessage(message, "{}")).isEqualTo(JSON);
    }

    @Test
    void skipsThinkingAndReturnsText() {
        ContentBlock thinking = ContentBlock.ofThinking(
                ThinkingBlock.builder().thinking("Let me read this recipe").signature("test").build());

        assertThat(jsonFromAnthropicMessage(messageWith(thinking, text(JSON)), "{}")).isEqualTo(JSON);
    }

    @Test
    void returnsFallbackWhenThereIsNoText() {
        assertThat(jsonFromAnthropicMessage(messageWith(), "[]")).isEqualTo("[]");
    }

    private static Message messageWith(ContentBlock... blocks) {
        Message message = mock(Message.class);
        when(message.content()).thenReturn(List.of(blocks));
        return message;
    }

    private static ContentBlock text(String text) {
        return ContentBlock.ofText(TextBlock.builder().text(text).citations(List.of()).build());
    }
}
