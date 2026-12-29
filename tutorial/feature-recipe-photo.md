# Feature: Read a Recipe from a Photo

> **Note:** Steps 1 and 2 are done, and that code has moved on since. `askClaude()` now sends its request through
> `service/ClaudeService.java`. Carry on from Step 3, which hasn't changed.

**Goal:** skip the "turn the photo into text" step. You choose one or more photos of a cookbook page, click a button, and
the app fills in the recipe form for you to review.

**Time:** about 10 minutes per step. You can stop after any step: the app still works, and the features you already have
keep working.

**Why it's small:** Claude can read images directly, so there's no separate text-recognition tool to add. A photo goes
through the same prompt, the same `mapClaudeResponse()` method and the same "review, then save" form as
[pasted text](feature-paste-recipe-text.md). Only the front door is new.

```
choose photos → browser shrinks them → POST /api/recipes/import-image → Claude → form fills in
```

| Step | What                                        | Where    |
|------|---------------------------------------------|----------|
| 1    | Let the Claude method accept more than text | Backend  |
| 2    | Add the endpoint                            | Backend  |
| 3    | Add the code that shrinks and sends photos  | Frontend |
| 4    | Add the photo picker and button             | Frontend |
| 5    | Try it                                      | Browser  |

---

## Step 1: Let the Claude method accept more than text (backend)

Open `src/main/java/com/menuplanner/controller/RecipeImportController.java`.

Right now `extractWithClaude()` does two jobs: it builds a text prompt, and it calls Claude. Photos need the second job but
not the first, so we'll split them.

### 1a. Add the imports

Find this line near the top:

```java
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
```

Just **below** it, add:

```java
import com.anthropic.models.messages.Base64ImageSource;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.ImageBlockParam;
import com.anthropic.models.messages.TextBlockParam;
```

### 1b. Replace the method

Find `private Map<String, Object> extractWithClaude(` (around line 358). Select the **whole method**, down to the closing
`}` just above `private Map<String, Object> mapClaudeResponse(`. Replace it with:

```java
    private static final String RECIPE_PROMPT = """
            Extract the recipe from the text or photos provided.
            Return ONLY valid JSON with no markdown, no explanation — just the JSON object:
            {
              "name": "Recipe name",
              "servings": 4,
              "ingredients": ["1 cup flour", "2 eggs"],
              "ingredientGroups": [
                { "name": "Dressing", "ingredients": ["1 tbsp olive oil"] },
                { "name": "Salad", "ingredients": ["4 cups romaine"] }
              ],
              "instructions": "Step 1...\\n\\nStep 2...",
              "prepTime": "15 minutes",
              "cookTime": "30 minutes",
              "description": "Brief description of the dish"
            }
            Rules:
            - Omit any field you cannot find.
            - Include ingredientGroups only if the recipe has distinct named sections (e.g. "For the sauce:", "Dressing:"). If all ingredients are one flat list, omit ingredientGroups.
            - The "ingredients" field should always be the complete flat list regardless.
            - If there is no recipe, return {}.
            """;

    private Map<String, Object> extractWithClaude(String pageText, String sourceUrl) {
        log.info("Recipe import: sending {} chars to Claude for {}", pageText.length(), sourceUrl);
        List<ContentBlockParam> content = List.of(textBlock(RECIPE_PROMPT + "\nText:\n" + pageText));
        return askClaude(content, "claude-haiku-4-5-20251001", 4000, sourceUrl);
    }

    private ContentBlockParam textBlock(String text) {
        return ContentBlockParam.ofText(TextBlockParam.builder().text(text).build());
    }

    private Map<String, Object> askClaude(List<ContentBlockParam> content, String model,
                                          long maxTokens, String sourceUrl) {
        try {
            AnthropicClient client = AnthropicOkHttpClient.builder().apiKey(anthropicApiKey).build();
            Message response = client.messages().create(
                    MessageCreateParams.builder()
                            .model(model)
                            .maxTokens(maxTokens)
                            .addUserMessageOfBlockParams(content)
                            .build()
            );
            String raw = jsonFromAnthropicMessage(response, "{}");
            return mapClaudeResponse(new JSONObject(raw), sourceUrl);
        } catch (Exception e) {
            log.warn("Recipe import: Claude extraction failed: {}", e.getMessage(), e);
            return null;
        }
    }
```

**What changed:**

- `RECIPE_PROMPT` is the same prompt as before, moved into a constant so that text and photos can share it.
- `askClaude()` is the same Claude call as before, but it takes a **list of content blocks**. A block can be text or an
  image. That's the whole trick behind this feature.
- `jsonFromAnthropicMessage()` is the shared helper in `util/AnthropicMessageUtils.java`. It pulls the JSON text out of
  Claude's reply.
- `maxTokens` went from 1500 to 4000. This is the most Claude may write back. At 1500, a long recipe could get cut off
  halfway, and you'd see "Couldn't find a recipe" even though the recipe was fine.

**Checkpoint:** the file saves, and IntelliJ shows no red underlines (`Base64ImageSource` and `ImageBlockParam` will be
gray until Step 2 uses them). If you restart the backend, **Read recipe** with pasted text still works. It's worth trying,
because you just changed the code behind it.

---

## Step 2: Add the endpoint (backend)

In the same file, find this line (around line 204):

```java
    private void validateUrl(String url) {
```

Just **above** it, paste:

```java
    @PostMapping("/import-image")
    public Map<String, Object> importRecipeImage(@RequestBody Map<String, List<String>> body) {
        List<String> images = body.getOrDefault("images", List.of());
        if (images.isEmpty() || images.size() > 4) {
            throw new RecipeImportException("BAD_IMAGES",
                    "Choose 1 to 4 photos.",
                    "Use one photo per page of the recipe.");
        }
        if (anthropicApiKey == null || anthropicApiKey.isBlank()) {
            throw new RecipeImportException("NO_API_KEY",
                    "Recipe reading isn't set up on this server.",
                    "Fill in the fields by hand for now.");
        }

        log.info("Recipe import: sending {} photo(s) to Claude", images.size());
        List<ContentBlockParam> content = new ArrayList<>();
        for (String base64 : images) {
            content.add(ContentBlockParam.ofImage(ImageBlockParam.builder()
                    .source(Base64ImageSource.builder()
                            .mediaType(Base64ImageSource.MediaType.IMAGE_JPEG)
                            .data(base64)
                            .build())
                    .build()));
        }
        content.add(textBlock(RECIPE_PROMPT + """

                The photos are pages of one recipe, in order.
                Copy amounts exactly as printed. If an amount is unreadable, write [unreadable] instead of guessing.
                """));

        Map<String, Object> result = askClaude(content, "claude-haiku-5-5", 8000, null);
        if (result == null) {
            throw new RecipeImportException("NO_RECIPE_DATA",
                    "Couldn't read a recipe from that photo.",
                    "Try a sharper, well-lit photo taken straight on.");
        }
        return result;
    }
```

**What each part does:**

- `Map<String, List<String>>`: the frontend sends `{ "images": ["...", "..."] }`. Each string is one photo written as
  **base64**, a way of spelling out a file's bytes using plain letters and numbers so it can travel inside JSON.
- The limit of 4 photos keeps the cost of one click small, like the 12,000-character cap on pasted text.
- `IMAGE_JPEG` is always right, because Step 3 converts every photo to JPEG.
- The photos go **before** the instructions, because Claude does better in that order.
- "Write [unreadable] instead of guessing" matters most. A wrong guess like `1/4` for `1/2` looks perfectly normal, but
  `[unreadable]` jumps out at you.

**Why a different model?** Pasted text still uses Haiku 4.5. Photos use Haiku 5.5, which sees images at a higher
resolution, and that helps with small print and fractions. It's also cheaper per token. Expect well under a cent per
recipe. Haiku 5.5 thinks before it answers and that counts toward `maxTokens`, so its limit is 8000.

**Checkpoint:** no red underlines, and the backend starts.

---

## Step 3: Add the code that shrinks and sends photos (frontend)

Open `frontend/src/components/RecipeDialog.jsx`.

### 3a. Add the photo helper

Find this line (around line 44):

```jsx
function RecipeDialog({ isOpen, onClose, editRecipe, meals, cookbooks, onSaved, onCookbookCreated, onMealCreated }) {
```

Just **above** it, add:

```jsx
const MAX_PHOTO_EDGE = 2400;

async function photoToBase64(file) {
    const photo = await createImageBitmap(file);
    const scale = Math.min(1, MAX_PHOTO_EDGE / Math.max(photo.width, photo.height));
    const canvas = document.createElement('canvas');
    canvas.width = Math.round(photo.width * scale);
    canvas.height = Math.round(photo.height * scale);
    canvas.getContext('2d').drawImage(photo, 0, 0, canvas.width, canvas.height);
    return canvas.toDataURL('image/jpeg', 0.9).split(',')[1];
}
```

This draws the photo onto an invisible canvas at a smaller size, then saves the canvas as a JPEG. Claude rejects images over
10 MB, and phone photos can get there. Claude also shrinks big photos itself, so sending the full size would only be
slower.

`toDataURL` returns `data:image/jpeg;base64,/9j/4AAQ...`. The `.split(',')[1]` keeps only the part after the comma, which is
the base64 text the backend wants.

### 3b. Add two pieces of state

Find this line (around line 66):

```jsx
    const [pasting, setPasting] = useState(false);
```

Just **below** it, add:

```jsx
    const [photos, setPhotos] = useState([]);
    const [readingPhotos, setReadingPhotos] = useState(false);
```

### 3c. Clear the photos when the dialog opens

Find this line inside the `useEffect` (around line 82):

```jsx
        setPasteText('');
```

Just **below** it, add:

```jsx
        setPhotos([]);
```

### 3d. Share the "fill the form" code

The paste tutorial said you could pull this part out later. A third copy is a good reason to do it now.

Find `const handlePasteImport = async () => {` (around line 236). Select the **whole function**, down to its closing `};`
just above `const handleSubmit`. Replace it with these three functions:

```jsx
    const fillForm = (data) => {
        let desc = '';
        try { desc = (data.extendedData ? JSON.parse(data.extendedData) : {}).description || ''; } catch {/* bad JSON: leave description alone */}
        setForm(f => ({
            ...f,
            name: data.name || f.name,
            servings: data.servings != null ? String(data.servings) : f.servings,
            description: desc || f.description,
            instructions: data.instructions || f.instructions,
            groups: groupsFromData(data.extendedData, data.ingredients),
            extendedData: data.extendedData ?? f.extendedData,
        }));
        if (data.warning) {
            setImportAlert({ status: 'warning', message: data.warningMessage, suggestion: data.warningSuggestion });
        } else {
            setImportAlert({ status: 'success', message: 'Recipe read — review the fields below and save when ready.' });
        }
    };

    const handlePasteImport = async () => {
        if (!pasteText.trim()) return;
        setPasting(true);
        setImportAlert(null);
        try {
            const r = await authFetch('/api/recipes/import-text', {
                method: 'POST',
                body: JSON.stringify({ text: pasteText }),
            });
            const data = await r.json();
            if (!r.ok) {
                setImportAlert({ status: 'error', message: data.message, suggestion: data.suggestion });
                return;
            }
            fillForm(data);
        } catch {
            setImportAlert({ status: 'error', message: 'Could not reach the server.', suggestion: 'Check your connection and try again.' });
        } finally {
            setPasting(false);
        }
    };

    const handlePhotoImport = async () => {
        if (photos.length === 0) return;
        setReadingPhotos(true);
        setImportAlert(null);
        try {
            let images;
            try {
                images = await Promise.all(photos.map(file => photoToBase64(file)));
            } catch {
                setImportAlert({ status: 'error', message: "This browser can't open that photo.", suggestion: 'Try a JPEG, or take a screenshot of the photo and use that.' });
                return;
            }
            const r = await authFetch('/api/recipes/import-image', {
                method: 'POST',
                body: JSON.stringify({ images }),
            });
            const data = await r.json();
            if (!r.ok) {
                setImportAlert({ status: 'error', message: data.message, suggestion: data.suggestion });
                return;
            }
            fillForm(data);
        } catch {
            setImportAlert({ status: 'error', message: 'Could not reach the server.', suggestion: 'Check your connection and try again.' });
        } finally {
            setReadingPhotos(false);
        }
    };
```

**What's different from before:**

- `fillForm` is the old "fill the form" part, now in one place. It also shows a warning if Claude found a name but no
  ingredients, which can happen if you photograph the wrong page.
- `handlePhotoImport` has a small `try` inside the big one. That way "I can't open this photo" and "I can't reach the
  server" give different messages.

`handleImport` (the URL one) stays as it is, because it also fills in `sourceUrl`.

**Checkpoint:** the file saves, and the terminal running `npm run dev` shows no errors. Nothing looks different in the
browser yet. Now paste some recipe text and click **Read recipe**: it should still fill in the form. It's worth trying,
because 3d changed the code behind it.

---

## Step 4: Add the photo picker and button (frontend)

Still in `RecipeDialog.jsx`. Find the paste button and the alert below it (around line 417):

```jsx
                                Read recipe
                            </Button>
                            {importAlert && (
```

Between `</Button>` and `{importAlert && (`, add:

```jsx
                            <FormLabel fontSize="sm" mt={3} mb={2} color="blue.700">Or read from photos — optional</FormLabel>
                            <Input
                                type="file"
                                accept="image/*"
                                multiple
                                size="sm"
                                p={1}
                                onChange={e => { setPhotos(Array.from(e.target.files)); setImportAlert(null); }}
                                isDisabled={readingPhotos}
                                bg="white"
                            />
                            <Button
                                size="sm"
                                colorScheme="blue"
                                mt={2}
                                onClick={handlePhotoImport}
                                isLoading={readingPhotos}
                                isDisabled={photos.length === 0}
                            >
                                Read photos
                            </Button>
```

- `accept="image/*"` shows only pictures in the file chooser. Phones usually offer the camera too.
- `multiple` lets you pick several files at once, for recipes that run onto a second page. In the Windows file chooser,
  hold `Ctrl` and click each one.

**Checkpoint:** open **Add recipe**. The blue box now has a file chooser under the paste box, and **Read photos** is
grayed out until you choose a file.

---

## Step 5: Try it

1. **Restart the backend** if you haven't since Step 2. In its terminal, press `Ctrl+C`, then run `mvn spring-boot:run`.
   Wait for `Started MenuPlannerApplication`.
2. Take a photo of a cookbook page: good light, straight on, with the whole recipe in the frame.
3. Open **Add recipe**, choose the photo, and click **Read photos**. It may take several seconds.
4. **Compare every amount with the book**, especially fractions, and tsp vs. tbsp. This is where photo reading goes wrong.
5. Fix anything that's off, then **Save**.

**Then try these two:**

- A recipe on two pages, with both photos chosen at once. The ingredients and steps should come out as one recipe.
- A photo that isn't a recipe. You should see "Couldn't read a recipe from that photo."

**If it goes wrong:**

- *"This browser can't open that photo"*: it's probably an iPhone HEIC file, which Chrome on Windows can't open. Use a
  JPEG or a screenshot.
- *"Couldn't read a recipe from that photo"* on a good photo: look in the backend terminal for
  `Claude extraction failed`. The real reason is on that line.
- *"Recipe reading isn't set up on this server"*: `ANTHROPIC_API_KEY` isn't set in the terminal where the backend runs.
- *Two pages come out in the wrong order*: the browser decides the order of the files, often by name. Rename them so page 1
  sorts first.
- *Anything else*: copy the last 20 lines of the backend terminal and ask Claude.

---

## What's next (not now)

- **Show the photo next to the form**, so you can check amounts without holding the book open.
- **Paste a screenshot** with `Ctrl+V` instead of saving it as a file first.
- **Keep the photo with the recipe.** This one is bigger, because the photos need somewhere to live once the app is
  deployed.
