# Testing the API: Swagger and Postman

**Goal:** be able to call your backend endpoints directly, without the React app, so you can check that something like `POST /api/recipes/import-text` works before you build its UI.

There are two tools, and they're good at different things:

- **Swagger UI** is a web page that your backend generates *about itself*. It lists every endpoint and lets you try each one in the browser. It's great for "what endpoints do I have, and does this one work?"
- **Postman** is a separate desktop app. You build requests and save them, and you can add simple automatic checks. It's great for "I want to re-run this same test every time I change something."

| Part | What | Time |
|------|------|------|
| A | Add Swagger to the backend | ~10 min |
| B | Log in and try `import-text` in Swagger | ~10 min |
| C | Same test in Postman | ~15 min |
| D | Optional: make Postman save the token and check results for you | ~10 min |

Stop after any part.

---

## Part A: Add Swagger

### A1. Add the dependency

Open `pom.xml`. Find the `<dependencies>` section and add this inside it, next to the other `<dependency>` blocks:

```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>2.8.9</version>
</dependency>
```

**What it is:** *springdoc* reads your `@RestController` classes and builds an "OpenAPI" description of them (a JSON file at `/v3/api-docs`). The `-ui` part adds Swagger UI, the web page that shows that description.

The 2.8.x versions are the ones for Spring Boot 3.5. If IntelliJ offers a newer **2.8.something**, that's fine to use. Don't jump to 3.x, which is for Spring Boot 4.

After saving, click IntelliJ's **Load Maven Changes** button (the little "m" with a refresh arrow that pops up).

### A2. Let the Swagger page past the login check

Open `src/main/java/com/menuplanner/security/SecurityConfig.java`. Find (around line 32):

```java
                        .requestMatchers("/api/auth/**", "/error").permitAll()
```

Change it to:

```java
                        .requestMatchers("/api/auth/**", "/error",
                                "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
```

**Why:** everything except `permitAll()` paths needs a logged-in user. Without this change the Swagger page itself would give you a 403. It's the same idea as the `/error` gotcha.

This only lets people see the *list* of endpoints. Actually calling them still needs a token.

### A3. Add an "Authorize" button for your JWT

Your endpoints expect a header like `Authorization: Bearer eyJhbGci...`. This small class tells Swagger about that, so it shows an **Authorize** button where you can paste a token once.

Create a new file: `src/main/java/com/menuplanner/config/OpenApiConfig.java`. The `config` folder is new; create it next to `controller`, `domain`, and the rest.

```java
package com.menuplanner.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class OpenApiConfig {
}
```

The class is empty on purpose. The annotations do all the work:
- `@SecurityScheme` says: "this API uses Bearer tokens, and the scheme is called `bearerAuth`."
- `@OpenAPIDefinition(security = ...)` says: "send that token on every request."

### A4. Restart and look

In the backend terminal: `Ctrl+C`, then `mvn spring-boot:run`. Wait for `Started MenuPlannerApplication`.

Open **http://localhost:8080/swagger-ui.html**.

**Checkpoint:** you see a page listing groups like `recipe-import-controller`, `meal-controller` and so on, with an **Authorize** button at the top right. Expand `recipe-import-controller`, and `POST /api/recipes/import-text` is there.

> **Before you deploy:** turn Swagger off in production so strangers can't browse your API. Add `springdoc.api-docs.enabled: false` and `springdoc.swagger-ui.enabled: false` to the production config. This belongs on the deploy checklist (tutorial section 4 or 6).

---

## Part B: Try `import-text` in Swagger

### B1. Get a token

1. Expand **auth-controller**, then `POST /api/auth/login`.
2. Click **Try it out**.
3. Replace the example body with your real login:
   ```json
   { "email": "you@example.com", "password": "your-password" }
   ```
4. Click **Execute**.
5. In **Response body**, copy the long `token` value. Copy only what's between the quotes.

### B2. Authorize

1. Click **Authorize** (top right).
2. Paste the token. **Don't** type "Bearer " in front, because Swagger adds it for you.
3. Click **Authorize**, then **Close**.

The token lasts 30 days (`jwt.expiration-days` in `application.yaml`). It's lost if you refresh the Swagger page, though, so you'll redo B1–B2 after a refresh.

### B3. Call the new endpoint

1. Expand `POST /api/recipes/import-text`. Click **Try it out**.
2. Use this body for the first test. It's short on purpose:
   ```json
   { "text": "Toast\nServes 1\n\nIngredients\n- 1 slice bread\n- 1 tbsp butter\n\nInstructions\n1. Toast the bread.\n2. Spread with butter." }
   ```
3. Click **Execute**.

**Why the `\n`?** JSON strings can't contain real line breaks, so `\n` means "new line" inside the string. That's a pain for a long recipe like the squash soup. The easy way to test that one is through the real form (tutorial step 4), or with the Postman trick in Part D.

**Checkpoint:** response code **200**, and a body roughly like this:

```json
{
  "sourceUrl": null,
  "name": "Toast",
  "servings": 1,
  "ingredients": ["1 slice bread", "1 tbsp butter"],
  "instructions": "1. Toast the bread.\n\n2. Spread with butter."
}
```

The exact wording varies, because Claude writes it fresh each time.

**Other results you might get, and what they mean:**

| Code | Meaning |
|------|---------|
| 401 or 403 | The token is missing or expired. Redo B1–B2. |
| 400 with `"Recipe reading isn't set up..."` | `ANTHROPIC_API_KEY` isn't set in the terminal that runs the backend. Your own check from Step 1 is working! |
| 400 with `"Paste some recipe text first."` | You sent `{ "text": "" }`. That's also your check working. Try it on purpose! |

Trying the error cases on purpose is a real testing habit. It proves that your error handling works, not only the happy path.

---

## Part C: The same test in Postman

Download Postman from postman.com/downloads. You can skip creating an account. Look for "continue without an account" or use the lightweight API client. Logging in is fine too.

### C1. Make a collection

A *collection* is a folder of saved requests. Click **New → Collection**, and name it `Menu Planner`.

### C2. Login request

1. In the collection, **Add request**. Name it `Login`.
2. Method: **POST**. URL: `http://localhost:8080/api/auth/login`
3. **Body** tab → **raw** → change the dropdown on the right from *Text* to **JSON**.
4. Body:
   ```json
   { "email": "you@example.com", "password": "your-password" }
   ```
5. **Send**. Copy the `token` from the response.
6. **Ctrl+S** to save the request.

### C3. Import-text request

1. **Add request**, and name it `Import recipe text`.
2. Method: **POST**. URL: `http://localhost:8080/api/recipes/import-text`
3. **Authorization** tab → Type: **Bearer Token** → paste the token.
4. **Body** → **raw** → **JSON**, and use the same toast body as in B3.
5. **Send**, then **Ctrl+S**.

**Checkpoint:** the same 200 response as in Swagger.

The big difference from Swagger is that these requests are **saved**. Tomorrow you just open Postman and click Send.

---

## Part D (optional): Let Postman do the boring parts

Postman can run a little JavaScript after a request. We'll use that for two things: saving the token automatically, and checking the result for you.

### D1. Save the token automatically

1. Open the `Login` request → **Scripts** tab → **Post-response**.
2. Paste:
   ```js
   pm.collectionVariables.set("token", pm.response.json().token);
   ```
3. Save, then **Send** Login once.

Now open `Import recipe text` → **Authorization** tab, and set the token field to:

```
{{token}}
```

`{{token}}` means "use the collection variable called token." From now on, re-running Login refreshes the token for every request. No more copy-pasting.

### D2. Paste a real recipe without fighting `\n`

1. Click the **Menu Planner** collection → **Variables** tab. Add a variable called `recipeText`. Paste the *whole* squash soup markdown as its value, line breaks and all. Save.
2. In `Import recipe text` → **Scripts** → **Pre-request**, paste:
   ```js
   pm.variables.set("recipeJson", JSON.stringify(pm.collectionVariables.get("recipeText")));
   ```
3. Change the body to:
   ```json
   { "text": {{recipeJson}} }
   ```
   Leave out the quotes around `{{recipeJson}}`. `JSON.stringify` adds them, and it turns the line breaks into `\n` for you.

**Send.** You're now testing with the real cookbook recipe.

### D3. Add checks (this is the "test" part)

In `Import recipe text` → **Scripts** → **Post-response**, paste:

```js
pm.test("returns 200", () => {
    pm.response.to.have.status(200);
});

pm.test("found the recipe name", () => {
    pm.expect(pm.response.json().name).to.include("Squash");
});

pm.test("found the ingredients", () => {
    pm.expect(pm.response.json().ingredients.length).to.be.above(10);
});
```

**Send** again and open the **Test Results** tab under the response. You'll see three green **PASS** marks, or a red **FAIL** that tells you which one broke.

To run every request in the collection in order (Login first, then the import), right-click the collection → **Run collection**.

**Why these checks are loose:** Claude might say "Spiced Butternut Squash Soup" one time and "Butternut Squash Soup" the next. So the test checks that the name *includes* "Squash", not an exact match, and that there are *more than 10* ingredients, not exactly 13. When a result comes from an AI, test for "close enough," not for exact wording.

---

## Where this fits

- **Swagger and Postman are manual testing tools.** *You* click Send.
- **`mvn test`** runs *automatic* tests written in Java (JUnit). They're the kind that can run on every commit, or before a deploy. A good later step is a JUnit test for `import-text`'s error cases (empty text, no API key), because those don't need Claude at all.
