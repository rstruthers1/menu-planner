package com.menuplanner.util;

import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.Message;

public final class AnthropicMessageUtils {

    private AnthropicMessageUtils() {}

    /** Returns the JSON text of Claude's reply without any ``` fence, or the fallback if there is no text. */
    public static String jsonFromAnthropicMessage(Message message, String fallback) {
        String raw = message.content().stream()
                .filter(ContentBlock::isText)
                .map(block -> block.asText().text())
                .findFirst()
                .orElse(fallback)
                .trim();
        if (raw.startsWith("```")) {
            raw = raw.replaceAll("^```[a-z]*\\n?", "").replaceAll("```$", "").trim();
        }
        return raw;
    }
}
