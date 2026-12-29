package com.menuplanner.controller;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.TextBlock;
import com.anthropic.services.blocking.MessageService;
import com.menuplanner.controller.RecipeImportController.RecipeImportException;
import com.sun.net.httpserver.HttpServer;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Uses a fake Claude and a tiny web server on this computer, so no API key or internet is needed. */
class RecipeImportControllerTest {

    private static final String SOUP_JSON = """
            {
              "name": "Squash Soup",
              "servings": 6,
              "ingredients": ["1 squash", "1/2 tsp cinnamon"],
              "instructions": "Roast.\\n\\nBlend.",
              "description": "Cozy soup"
            }
            """;

    private final RecipeImportController controller = new RecipeImportController();
    private final MessageService claudeMessages = mock(MessageService.class);
    private MockedStatic<AnthropicOkHttpClient> okHttp;

    @BeforeEach
    void useFakeClaude() {
        AnthropicClient client = mock(AnthropicClient.class);
        when(client.messages()).thenReturn(claudeMessages);
        AnthropicOkHttpClient.Builder builder = mock(AnthropicOkHttpClient.Builder.class, RETURNS_SELF);
        when(builder.build()).thenReturn(client);
        okHttp = mockStatic(AnthropicOkHttpClient.class);
        okHttp.when(AnthropicOkHttpClient::builder).thenReturn(builder);
        setApiKey("test-key");
    }

    @AfterEach
    void stopFakingClaude() {
        okHttp.close();
    }

    @Nested
    class FromText {

        @Test
        void fillsInTheRecipe() {
            claudeReplies(SOUP_JSON);

            assertIsSquashSoup(importText("Squash Soup, serves 6..."));
        }

        @Test
        void sendsThePastedTextToClaude() {
            claudeReplies(SOUP_JSON);

            importText("Grandma's secret soup");

            assertThat(contentSentToClaude().get(0).asText().text()).contains("Grandma's secret soup");
        }

        @Test
        void warnsWhenThereAreNoIngredients() {
            claudeReplies("{\"name\": \"Squash Soup\"}");

            assertThat(importText("Squash Soup"))
                    .containsEntry("name", "Squash Soup")
                    .containsEntry("warning", "PARTIAL_DATA");
        }

        @Test
        void rejectsBlankText() {
            assertErrorCode("NO_TEXT", () -> importText("   "));
        }

        @Test
        void explainsWhenApiKeyIsMissing() {
            setApiKey("");

            assertErrorCode("NO_API_KEY", () -> importText("Squash Soup"));
        }

        @Test
        void explainsWhenThereIsNoRecipe() {
            claudeReplies("{}");

            assertErrorCode("NO_RECIPE_DATA", () -> importText("My shopping trip"));
        }

        @Test
        void explainsWhenClaudeDoesNotReplyWithJson() {
            claudeReplies("Sorry, I can't find a recipe.");

            assertErrorCode("NO_RECIPE_DATA", () -> importText("My shopping trip"));
        }

        private Map<String, Object> importText(String text) {
            return controller.importRecipeText(Map.of("text", text));
        }
    }

    @Nested
    class FromPhotos {

        @Test
        void fillsInTheRecipe() {
            claudeReplies(SOUP_JSON);

            assertIsSquashSoup(importPhotos(List.of("page1")));
        }

        @Test
        void sendsPhotosInOrderThenTheInstructions() {
            claudeReplies(SOUP_JSON);

            importPhotos(List.of("page1", "page2"));

            List<ContentBlockParam> sent = contentSentToClaude();
            assertThat(sent).hasSize(3);
            assertThat(sent.get(0).asImage().source().asBase64().data()).isEqualTo("page1");
            assertThat(sent.get(1).asImage().source().asBase64().data()).isEqualTo("page2");
            assertThat(sent.get(2).asText().text()).contains("Extract the recipe");
        }

        @Test
        void acceptsOneToFourPhotos() {
            claudeReplies(SOUP_JSON);

            assertErrorCode("BAD_IMAGES", () -> importPhotos(List.of()));
            assertIsSquashSoup(importPhotos(Collections.nCopies(4, "page")));
            assertErrorCode("BAD_IMAGES", () -> importPhotos(Collections.nCopies(5, "page")));
        }

        @Test
        void explainsWhenApiKeyIsMissing() {
            setApiKey("");

            assertErrorCode("NO_API_KEY", () -> importPhotos(List.of("page1")));
        }

        @Test
        void explainsWhenThereIsNoRecipe() {
            claudeReplies("{}");

            assertErrorCode("NO_RECIPE_DATA", () -> importPhotos(List.of("cat")));
        }

        private Map<String, Object> importPhotos(List<String> images) {
            return controller.importRecipeImage(Map.of("images", images));
        }
    }

    @Nested
    class FromUrl {

        private HttpServer site;
        private String url;

        @BeforeEach
        void startSite() throws IOException {
            site = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            site.start();
            url = "http://127.0.0.1:" + site.getAddress().getPort() + "/recipe";
        }

        @AfterEach
        void stopSite() {
            site.stop(0);
        }

        @Test
        void readsRecipeDataBuiltIntoThePage() {
            setApiKey(""); // shows that Claude isn't needed for these pages
            siteReturns(200, "text/html", """
                    <html><head><script type="application/ld+json">
                    {
                      "@type": "Recipe",
                      "name": "Squash Soup",
                      "recipeYield": "6 servings",
                      "recipeIngredient": ["1 squash", "1/2 tsp cinnamon"],
                      "recipeInstructions": [
                        {"@type": "HowToStep", "text": "Roast."},
                        {"@type": "HowToStep", "text": "Blend."}
                      ],
                      "description": "Cozy soup"
                    }
                    </script></head><body></body></html>
                    """);

            Map<String, Object> result = importUrl(url);

            assertIsSquashSoup(result);
            assertThat(result).containsEntry("sourceUrl", url);
        }

        @Test
        void asksClaudeWhenThePageHasNoRecipeData() {
            claudeReplies(SOUP_JSON);
            siteReturns(200, "text/html", "<html><body><main>Soup from my blog</main></body></html>");

            Map<String, Object> result = importUrl(url);

            assertIsSquashSoup(result);
            assertThat(result).containsEntry("sourceUrl", url);
            assertThat(contentSentToClaude().get(0).asText().text()).contains("Soup from my blog");
        }

        @Test
        void explainsWhenThePageIsMissing() {
            siteReturns(404, "text/html", "<html><body>Not here</body></html>");

            assertErrorCode("NOT_FOUND", () -> importUrl(url));
        }

        @Test
        void explainsWhenTheLinkIsAFile() {
            siteReturns(200, "application/pdf", "pretend PDF");

            assertErrorCode("NOT_HTML", () -> importUrl(url));
        }

        @Test
        void rejectsSomethingThatIsNotAWebAddress() {
            assertErrorCode("INVALID_URL", () -> importUrl("squash soup"));
            assertErrorCode("INVALID_URL", () -> importUrl("ftp://example.com/soup"));
        }

        private Map<String, Object> importUrl(String address) {
            return controller.importRecipe(address, null);
        }

        private void siteReturns(int status, String contentType, String body) {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            site.createContext("/recipe", exchange -> {
                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
        }
    }

    private void setApiKey(String key) {
        ReflectionTestUtils.setField(controller, "anthropicApiKey", key);
    }

    private void claudeReplies(String text) {
        Message reply = mock(Message.class);
        when(reply.content()).thenReturn(List.of(
                ContentBlock.ofText(TextBlock.builder().text(text).citations(List.of()).build())));
        when(claudeMessages.create(any(MessageCreateParams.class))).thenReturn(reply);
    }

    private List<ContentBlockParam> contentSentToClaude() {
        ArgumentCaptor<MessageCreateParams> request = ArgumentCaptor.forClass(MessageCreateParams.class);
        verify(claudeMessages).create(request.capture());
        return request.getValue().messages().get(0).content().asBlockParams();
    }

    private static void assertIsSquashSoup(Map<String, Object> result) {
        assertThat(result)
                .containsEntry("name", "Squash Soup")
                .containsEntry("servings", 6)
                .containsEntry("ingredients", List.of("1 squash", "1/2 tsp cinnamon"))
                .containsEntry("instructions", "Roast.\n\nBlend.")
                .doesNotContainKey("warning");
        assertThat(new JSONObject((String) result.get("extendedData")).getString("description")).isEqualTo("Cozy soup");
    }

    private static void assertErrorCode(String expected, Runnable action) {
        Throwable error = catchThrowable(action::run);
        assertThat(error).isInstanceOf(RecipeImportException.class);
        assertThat(((RecipeImportException) error).getErrorCode()).isEqualTo(expected);
    }
}
