# Feature: Paste Recipe Text

**Goal:** make it easy to store cookbook recipes. You paste a whole recipe (for example, a markdown file made from a
photo of a cookbook page) into one box, click a button, and the app fills in the name, servings, ingredients,
instructions and description for you.

**Time:** about 10 minutes per step. You can stop after any step: nothing breaks if a step is half done, as long as the
file still saves.

**Why it's small:** the hard part already exists. When a website blocks the URL importer,
`RecipeImportController.extractWithClaude()` sends the page text to Claude and gets the recipe back as structured data.
That method works on *any* text. We're adding a second way to feed it text.

| Step | What                        | Where    |
|------|-----------------------------|----------|
| 1    | Add the endpoint            | Backend  |
| 2    | Add the code that calls it  | Frontend |
| 3    | Add the text box and button | Frontend |
| 4    | Try it                      | Browser  |

---

## Step 1: Add the endpoint (backend)

Open `src/main/java/com/menuplanner/controller/RecipeImportController.java`.

Find this line (around line 176):

```java
    private void validateUrl(String url) {
```

Just **above** it, paste this new method:

```java

@PostMapping("/import-text")
public Map<String, Object> importRecipeText(@RequestBody Map<String, String> body) {
    String text = body.getOrDefault("text", "").trim();
    if (text.isEmpty()) {
        throw new RecipeImportException("NO_TEXT",
                "Paste some recipe text first.",
                "Include the name, ingredients and steps.");
    }
    if (anthropicApiKey == null || anthropicApiKey.isBlank()) {
        throw new RecipeImportException("NO_API_KEY",
                "Recipe reading isn't set up on this server.",
                "Fill in the fields by hand for now.");
    }
    if (text.length() > 12000) text = text.substring(0, 12000);

    Map<String, Object> result = extractWithClaude(text, null);
    if (result == null) {
        throw new RecipeImportException("NO_RECIPE_DATA",
                "Couldn't find a recipe in that text.",
                "Check that the ingredients and steps are included, then try again.");
    }
    return result;
}
```

**What each part does:**

- `@PostMapping("/import-text")` creates a new address, `POST /api/recipes/import-text`. It's a POST, not a GET like the
  URL importer, because a whole recipe is too long to fit in a URL.
- `@RequestBody Map<String, String> body`: the frontend sends `{ "text": "..." }`, and Spring turns it into a Map.
- The two `if` checks give a friendly message when the box is empty or Claude isn't configured. They use the same
  `RecipeImportException` as the other errors in this file, so the frontend already knows how to show them.
- `text.substring(0, 12000)` caps the size so that a huge paste can't run up a big Claude bill.
- `extractWithClaude(text, null)` is the **existing** method. We pass `null` for the source URL because a cookbook
  doesn't have one.

**Checkpoint:** the file saves, and IntelliJ shows no red underlines.

---

## Step 2: Add the code that calls it (frontend)

Open `frontend/src/components/RecipeDialog.jsx`.

### 2a. Add two pieces of state

Find this line (around line 54):

```jsx
    const [importAlert, setImportAlert] = useState(null);
```

Just **below** it, add:

```jsx
    const [pasteText, setPasteText] = useState('');
const [pasting, setPasting] = useState(false);
```

- `pasteText` holds whatever is typed in the box.
- `pasting` is true while we wait for Claude, so the button can show a spinner.

### 2b. Clear the box when the dialog opens

Find this line inside the `useEffect` (around line 69):

```jsx
        setImportAlert(null);
```

Just **below** it, add:

```jsx
        setPasteText('');
```

Without this, the text from the last recipe would still be in the box the next time you open the dialog.

### 2c. Add the handler

Find the end of `handleImport`: the line `const handleSubmit = async (e) => {` (around line 248).

Just **above** it, add:

```jsx
    const handlePasteImport = async () => {
    if (!pasteText.trim()) return;
    setPasting(true);
    setImportAlert(null);
    try {
        const r = await authFetch('/api/recipes/import-text', {
            method: 'POST',
            body: JSON.stringify({text: pasteText}),
        });
        const data = await r.json();
        if (!r.ok) {
            setImportAlert({status: 'error', message: data.message, suggestion: data.suggestion});
            return;
        }
        const importedDesc = (() => {
            try {
                return (data.extendedData ? JSON.parse(data.extendedData) : {}).description || '';
            } catch {
                return '';
            }
        })();
        setForm(f => ({
            ...f,
            name: data.name || f.name,
            servings: data.servings != null ? String(data.servings) : f.servings,
            description: importedDesc || f.description,
            instructions: data.instructions || f.instructions,
            groups: groupsFromData(data.extendedData, data.ingredients),
            extendedData: data.extendedData ?? f.extendedData,
        }));
        setImportAlert({status: 'success', message: 'Recipe read — review the fields below and save when ready.'});
    } catch {
        setImportAlert({
            status: 'error',
            message: 'Could not reach the server.',
            suggestion: 'Check your connection and try again.'
        });
    } finally {
        setPasting(false);
    }
};
```

This is almost a copy of `handleImport` just above it. There are three differences:

- It sends a **POST** with the text in the body, instead of putting a URL in the address.
- It doesn't touch `sourceUrl`, because there isn't one.
- It always shows the success message.

> **Later, optional:** the two handlers share the "fill the form" part. Once this works, you could pull that part into a
> small helper function so it lives in one place. Not today.

**Checkpoint:** the file saves, and `npm run dev` (if it's running) shows no errors in its terminal.

---

## Step 3: Add the text box and button (frontend)

Still in `RecipeDialog.jsx`. Find the end of the URL import row: the closing `</HStack>` just before
`{importAlert && (` (around line 336):

```jsx
                                    Import
< /Button>
</HStack>
{
    importAlert && (
```

Between `</HStack>` and `{importAlert && (`, add:

```jsx
                            <FormLabel fontSize="sm" mt={3} mb={2} color="blue.700">Or paste recipe text —
    optional</FormLabel>
<Textarea
    size="sm"
    rows={4}
    placeholder="Paste a whole recipe here: name, ingredients, steps…"
    value={pasteText}
    onChange={e => {
        setPasteText(e.target.value);
        setImportAlert(null);
    }}
    isDisabled={pasting}
    bg="white"
/>
<Button
    size="sm"
    colorScheme="blue"
    mt={2}
    onClick={handlePasteImport}
    isLoading={pasting}
    isDisabled={!pasteText.trim()}
>
    Read recipe
</Button>
```

`Textarea` is already imported at the top of the file, so you don't need a new import.

The alert stays *below* both import options, so whichever one you use, its message shows up in the same place.

**Checkpoint:** the browser reloads by itself (Vite does that), and when you open **Add recipe**, the blue box now has a
text area under the URL field.

---

## Step 4: Try it

1. **Restart the backend** so it picks up the new endpoint. In the backend terminal, press `Ctrl+C`, then run
   `mvn spring-boot:run` again. Wait for `Started MenuPlannerApplication`.
2. In the browser, open **Add recipe**.
3. Open `temp-dont-commit/Spiced_Butternut_Squash_Soup_Updated.md`, select everything, copy it, and paste it into the
   new box.
4. Click **Read recipe**. It takes a few seconds.

**Checkpoint, what you should see:**

- Name: *Spiced Butternut Squash Soup*
- Servings: *6*
- 13 ingredients, **without** the `- ` bullets (Claude strips them)
- The three instruction steps
- Possibly the "Variations" text in Description

The nutrition info won't be anywhere, because the app has no field for it yet. That's expected.

**If it goes wrong:**

- *"Recipe reading isn't set up on this server"*: the `ANTHROPIC_API_KEY` environment variable isn't set in the terminal
  where the backend runs.
- *A 403 error*: check that you're logged in, then look in the backend terminal for the real error.
- *Anything else*: copy the last 20 lines of the backend terminal and ask Claude.

Don't forget to click **Save** if you want to keep the recipe.

---

## What's next (not now)

- **Upload a photo directly:** skip the markdown step and send the cookbook photo to Claude. It ends in the same "fill
  in the form" step as this feature.
- **Cookbook + page number:** pick which cookbook the recipe came from, so it's easy to find on the shelf.
- **Nutrition field:** somewhere to keep the per-serving numbers.
