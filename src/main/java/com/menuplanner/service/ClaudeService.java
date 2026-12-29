package com.menuplanner.service;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.MessageCreateParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import static com.menuplanner.util.AnthropicMessageUtils.jsonFromAnthropicMessage;

/** The one place that talks to Claude. Callers choose the model, prompt and limits. */
@Service
public class ClaudeService {

    private final String apiKey;
    private final AnthropicClient client;

    public ClaudeService(@Value("${anthropic.api-key:}") String apiKey) {
        this.apiKey = apiKey;
        this.client = AnthropicOkHttpClient.builder().apiKey(apiKey).build();
    }

    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    /** Returns the JSON text of Claude's reply, or the fallback if the reply has no text. */
    public String askForJson(MessageCreateParams request, String fallback) {
        return jsonFromAnthropicMessage(client.messages().create(request), fallback);
    }
}
