package com.menuplanner.service;

import com.anthropic.models.messages.MessageCreateParams;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Uses a fake ClaudeService, so these tests need no API key, network or database. */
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
        ClaudeService claude = mock(ClaudeService.class);
        when(claude.askForJson(any(MessageCreateParams.class), any())).thenReturn(replyText);

        return new MealSuggestionService(claude).chat("2026-12-29", "Tuesday", "2026-12-27",
                null, Map.of(), MEAL_LIBRARY,
                List.of(Map.of("role", "user", "content", "What should we eat?")),
                List.of(), List.of(), null);
    }

    @SuppressWarnings("unchecked")
    private static List<String> suggestedNames(Map<String, Object> result) {
        return ((List<Map<String, String>>) result.get("suggestions")).stream()
                .map(suggestion -> suggestion.get("name"))
                .toList();
    }
}
