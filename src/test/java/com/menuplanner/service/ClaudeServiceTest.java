package com.menuplanner.service;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.TextBlock;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClaudeServiceTest {

    @Test
    void sendsTheRequestAndReturnsTheJson() {
        MessageCreateParams request = MessageCreateParams.builder()
                .model("test-model").maxTokens(10).addUserMessage("Hello").build();
        Message reply = mock(Message.class);
        when(reply.content()).thenReturn(List.of(ContentBlock.ofText(
                TextBlock.builder().text("```json\n{\"name\": \"Soup\"}\n```").citations(List.of()).build())));
        AnthropicClient client = mock(AnthropicClient.class, RETURNS_DEEP_STUBS);
        when(client.messages().create(request)).thenReturn(reply);
        AnthropicOkHttpClient.Builder builder = mock(AnthropicOkHttpClient.Builder.class, RETURNS_SELF);
        when(builder.build()).thenReturn(client);

        try (MockedStatic<AnthropicOkHttpClient> okHttp = mockStatic(AnthropicOkHttpClient.class)) {
            okHttp.when(AnthropicOkHttpClient::builder).thenReturn(builder);
            ClaudeService claude = new ClaudeService("test-key");

            assertThat(claude.askForJson(request, "{}")).isEqualTo("{\"name\": \"Soup\"}");
            assertThat(claude.isConfigured()).isTrue();
            verify(builder).apiKey("test-key");
        }
    }

    @Test
    void appCanStartWithoutAnApiKey() {
        assertThat(new ClaudeService("").isConfigured()).isFalse();
    }
}
