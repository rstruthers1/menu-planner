package com.menuplanner.service;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.TextBlock;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Uses a fake Anthropic client, so these tests need no API key, network or database. */
class MealSuggestionServiceTest {

    private static final List<String> MEAL_LIBRARY = List.of("Tacos", "Chili", "Pizza");

    @Test
    void chatReturnsSuggestionsWhenClaudeRepliesWithJson() {
        Map<String, Object> result = chatWhenClaudeReplies("""
                {"message": "Try these", "suggestions": [{"name": "Tacos", "reason": "Quick"}]}
                """);

        assertThat(result.get("message")).isEqualTo("Try these");
        assertThat(suggestedNames(result)).contains("Tacos");
    }

    @Test
    void chatShowsClaudesMessageWhenReplyIsPlainText() {
        Map<String, Object> result = chatWhenClaudeReplies("Do you want something quick tonight?");

        assertThat(result.get("message")).isEqualTo("Do you want something quick tonight?");
        // With no suggestions from Claude, chat() fills in from the meal library
        assertThat(suggestedNames(result)).containsExactlyInAnyOrderElementsOf(MEAL_LIBRARY);
    }

    private Map<String, Object> chatWhenClaudeReplies(String replyText) {
        // 1. The pretend reply
        Message reply = mock(Message.class);
        when(reply.content()).thenReturn(List.of(
                ContentBlock.ofText(TextBlock.builder().text(replyText).citations(List.of()).build())));

        // 2. A fake client that always gives that reply
        AnthropicClient client = mock(AnthropicClient.class, RETURNS_DEEP_STUBS);
        when(client.messages().create(any(MessageCreateParams.class))).thenReturn(reply);

        // 3. A fake builder that hands out the fake client
        AnthropicOkHttpClient.Builder builder = mock(AnthropicOkHttpClient.Builder.class, RETURNS_SELF);
        when(builder.build()).thenReturn(client);

        MealSuggestionService service = new MealSuggestionService();
        ReflectionTestUtils.setField(service, "apiKey", "test-key");

        // 4. While this block runs, AnthropicOkHttpClient.builder() returns the fake builder
        try (MockedStatic<AnthropicOkHttpClient> okHttp = mockStatic(AnthropicOkHttpClient.class)) {
            okHttp.when(AnthropicOkHttpClient::builder).thenReturn(builder);
            return service.chat("2026-12-29", "Tuesday", "2026-12-27",
                    null, Map.of(), MEAL_LIBRARY,
                    List.of(Map.of("role", "user", "content", "What should we eat?")),
                    List.of(), List.of(), null);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> suggestedNames(Map<String, Object> result) {
        return ((List<Map<String, String>>) result.get("suggestions")).stream()
                .map(suggestion -> suggestion.get("name"))
                .toList();
    }
}
