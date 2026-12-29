# Your First Test: Catching a Bug in the Meal Chat

**Goal:** write a test that reveals a real bug in this app, watch it fail, then fix the bug and watch it pass.

**Time:** about 10 minutes per step. You can stop after any step: tests never run inside the app, so a half-finished one
can't break it.

**The bug:** when you ask the meal chat for ideas, Claude is supposed to reply with JSON. If it replies with a plain
sentence instead, `chat()` should show you that sentence. Instead, it crashes.

You can't make Claude misbehave on demand, so clicking around the app won't show you this reliably. A test can, because it
uses a **fake Claude** that says whatever you tell it to.

| Step | What                                    | Result       |
|------|-----------------------------------------|--------------|
| 1    | Add the testing tools                   | Build works  |
| 2    | Write a test for a normal reply         | Green (pass) |
| 3    | Write a test for a plain-text reply     | Red (fail)   |
| 4    | Fix the bug                             | Both green   |

---

## Step 1: Add the testing tools

Open `pom.xml`. Find this line (around line 110):

```xml
</dependencies>
```

Just **above** it, add:

```xml
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
```

This one dependency brings in three tools:

- **JUnit** finds and runs your tests.
- **Mockito** makes fakes, like our fake Claude.
- **AssertJ** checks results, with code that reads like a sentence: `assertThat(x).isEqualTo(y)`.

`<scope>test</scope>` means it's only used for tests and isn't packaged into the app you deploy.

IntelliJ shows a small **Load Maven Changes** button in the corner of the editor. Click it so IntelliJ downloads the tools.

**Checkpoint:** IntelliJ finishes loading, and `pom.xml` has no red text.

---

## Step 2: Write a test for a normal reply

Start with something that already works. If this test passes, you know the fake Claude is set up properly, and you can trust
what the next test tells you.

Create this file, including the new folders:

`src/test/java/com/menuplanner/service/MealSuggestionServiceTest.java`

The path matches the real class, `src/main/java/com/menuplanner/service/MealSuggestionService.java`, with `test` in place of
`main`. That's the standard Java layout, and Maven looks for tests there. Paste in:

```java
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
```

**Read the test first.** The method marked `@Test` is the part that matters, and it reads almost like English: *when Claude
replies with this JSON, the message is "Try these" and the suggestions contain Tacos.*

**Then the helper, `chatWhenClaudeReplies()`.** You don't need to memorize this part:

- `mock(Message.class)` makes a stand-in object. `when(...).thenReturn(...)` tells it what to answer.
- It takes three fakes because `chat()` builds its own client: `AnthropicOkHttpClient.builder()...build()`. We replace each
  link in that chain, so nothing ever reaches the real Claude.
- `ReflectionTestUtils.setField` fills in the private `apiKey` field. Spring normally does that, but Spring isn't running
  here, which is why the test is so fast.

### Run it

Click the green arrow beside `class MealSuggestionServiceTest` and choose **Run**. Or, in a terminal at the repo root, run
`mvn test`.

**Checkpoint:** one test, green.

---

## Step 3: Write a test for a plain-text reply

In the same file, find this line:

```java
    private Map<String, Object> chatWhenClaudeReplies(String replyText) {
```

Just **above** it, add:

```java
    @Test
    void chatShowsClaudesMessageWhenReplyIsPlainText() {
        Map<String, Object> result = chatWhenClaudeReplies("Do you want something quick tonight?");

        assertThat(result.get("message")).isEqualTo("Do you want something quick tonight?");
        // With no suggestions from Claude, chat() fills in from the meal library
        assertThat(suggestedNames(result)).containsExactlyInAnyOrderElementsOf(MEAL_LIBRARY);
    }
```

This describes what **should** happen: you see Claude's sentence, and `chat()` fills in ideas from your meal library, as it
already does whenever Claude gives fewer than three.

Run the whole class again.

**Checkpoint: the new test is red, and the first one is still green.** Red is what you want here. You just caught the bug.

### Read the failure

```
java.lang.UnsupportedOperationException
	at java.base/java.util.ImmutableCollections.uoe(ImmutableCollections.java:142)
	at java.base/java.util.ImmutableCollections$AbstractImmutableCollection.removeIf(ImmutableCollections.java:152)
	at com.menuplanner.service.MealSuggestionService.chat(MealSuggestionService.java:265)
```

Read it from the top, and look for the first line that mentions **your** code (`com.menuplanner`). It says: `chat()`, at
line 265, called `removeIf` on an *immutable* collection, meaning one that can't be changed.

Now find where that list came from. In `MealSuggestionService.java`, look at the `catch` at the end of
`parseChatResponse()` (around line 320):

```java
            return Map.of("message", raw, "suggestions", List.of());
```

`List.of()` makes a list that can never be changed.

### Why that's a problem

After Claude replies, `chat()` tidies up the suggestions in two ways, and both **change the list**:

```java
// 1. Remove meals you've had in the last 2 weeks or already planned this week
suggestions.removeIf(s -> excluded.contains(s.get("name")));

// 2. If fewer than 3 are left, add some from your meal library
suggestions.add(item);
```

- **When Claude replies with JSON**, `parseChatResponse()` puts the suggestions in a `new ArrayList<>()`, which can be
  changed. Everything works.
- **When Claude replies with plain text**, reading it as JSON fails, and the `catch` returns `List.of()` instead. The first
  change, `removeIf`, throws the error you just saw.

The surprising part is that the list was empty, so there was nothing to remove. Java's immutable lists don't check for that.
Every method that could change the list throws an error immediately.

The compiler can't warn you, because `List.of()` and `new ArrayList<>()` are both just a `List` to it. The problem only shows
up when the code runs, which is exactly what a test does.

> **Rule of thumb:** use `List.of()` for lists that will only be read, like `MEAL_LIBRARY` in your test. Use
> `new ArrayList<>()` if any code might add or remove items later.

---

## Step 4: Fix the bug

In that `catch` block (around line 320), change the `return` line to:

```java
            return Map.of("message", raw, "suggestions", new ArrayList<>());
```

`new ArrayList<>()` is also empty, but it's allowed to change. `ArrayList` is already imported.

Run the tests again.

**Checkpoint:** both tests are green. The bug is fixed, and if anyone brings it back, this test will say so.

---

## What you just did

You wrote a test that failed, fixed the code, and saw it pass. Seeing it fail **first** matters: it proves the test can
actually detect the bug. A test that has only ever been green might not be checking anything.

**If it goes wrong:**

- *`package org.junit.jupiter.api does not exist`*: IntelliJ hasn't loaded the new dependency. Go back to the button at the
  end of Step 1.
- *Both tests are red in Step 3*: the problem is in the setup, not the bug. Compare the helper with Step 2.
- *`mvn test` ends with a wall of red `[ERROR]` lines*: that's how Maven reports any failing test. Scroll up to the first
  `<<< ERROR!` or `<<< FAILURE!`, because the useful part is just below it.
- *Anything else*: copy the output from that point and ask Claude.

---

## What's next (not now)

- **Test `jsonFromAnthropicMessage()`** in `util/AnthropicMessageUtils.java`. Every Claude feature depends on it. Three good
  cases: plain JSON, JSON inside a code fence, and a reply with no text, which should return the fallback. You can reuse the
  pretend `Message` from this file.
- **Run the tests before every deploy**, so a red one stops you before the app goes live.
