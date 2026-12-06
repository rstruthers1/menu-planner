# TODO

## UI / UX

- [x] **Slot machine: rename to "Surprise me!" and remove suggestion cards below reels**
  Users pick directly from the three slot tiles; the duplicate cards below are redundant.

- [x] **Partial search text saved as new meal on blur**
  Typing in the day row meal input then clicking away saves the partial text as a new meal.
  Fix: only save on explicit confirm (Enter or selecting a suggestion), not on blur.

- [x] **Recipe link should show domain name**

- [ ] **Import recipe from URL**
  Parse Schema.org JSON-LD from recipe websites to auto-fill name, ingredients, instructions, and servings.
  Backend: `GET /api/recipes/scrape?url=...` using Jsoup to fetch + extract `<script type="application/ld+json">` with `@type: Recipe`.
  Frontend: URL input + "Import" button in RecipeDialog that pre-fills the form.
  Note: won't work on sites requiring login (NYT Cooking) or with aggressive bot detection.
  Display the hostname (e.g. "allrecipes.com") instead of a generic label, so users know the source at a glance.
  Use `new URL(recipeLink).hostname` stripped of "www." wherever recipe links appear.

- [x] **Candidate meals persist across page refreshes** — stored in `localStorage` (`candidateMeals` key)

- [ ] **New meal library entry available in planner without page refresh**
  After adding a meal via "Add to meal library", it doesn't appear in autocomplete until the page is refreshed, which wipes the candidate tray.
  Root cause: `MealLibrary` tab has its own `handleAdded` that only updates local state — `App`'s `mealLibrary` never gets the new entry.
  Fix: pass `setMealLibrary` (or an `onMealAdded` callback) from `App` down to `MealLibrary` so adds from that tab update shared state. No DB persistence needed.

## Planning / Recipe Metadata

- [ ] **Prep-effort / advance-notice metadata on recipes, from household feedback**
  Joe has feedback on specific meals that affects how they should be scheduled, e.g.:
  - Chicken fried rice: a lot of work; rice needs to be made the day before.
  - Chicken pita sandwiches: chicken needs to be torn up/shredded ahead of time.
  Need a way to capture this kind of per-recipe prep note (who gave the feedback, what the constraint is) and have it factor into planning — e.g. flag "needs day-before prep" on the planner, or warn/adjust suggestions when a high-effort meal lands on a busy day.
  Not yet designed: could be a free-text `prepNotes` field on `Recipe`, or a more structured `advanceNoticeDays` + `notes` pair. Decide when picking this up.

- [ ] **Weather-gated meal categories: no soups/chilis above 35°F**
  Household rule: soups and chilis shouldn't be suggested/planned unless the forecast high is 35°F or below.
  Needs a way to tag a recipe as a "soup/chili" (or more general cold-weather category) and cross-reference against the day's `highTempF` (already fetched via `WeatherController`/Open-Meteo) when suggesting or validating meals.
  Could generalize into a broader "temperature range" field on `Recipe` rather than a single hardcoded category+threshold, since more rules like this may show up.

- [ ] **Meatless Monday**
  Household rule: don't suggest/allow meat-based meals on Mondays.
  Needs a way to mark a recipe/meal as meatless (or tag it with its meat type) — the new freeform `Tag`/`recipe_tag` system could carry this (e.g. a "meatless" tag), or it could be a dedicated boolean. Either way, `RulesSuggestionService` would need a day-of-week-aware hard filter analogous to the existing `weekendOnly`/`cookMethods` filters, since `Meal` (not `Recipe`) is what suggestions are actually drawn from — the meatless signal would need to reach `Meal`, e.g. via its linked `Recipe`'s tags.
  Not yet designed: whether this generalizes into a repeatable "day-of-week rule" concept (like the temperature-range idea above) rather than a one-off Monday special case. Decide when picking this up.

## Planning Wizard

- [ ] **Guided weekly planning wizard**
  Goal: make planning easier by asking a few questions up front instead of expecting a well-written free-text prompt.
  Possible steps (vague on purpose — refine when picking up):
  - Which nights need to be easy / quick? Any nights out or leftovers nights?
  - What needs to be used up? (could pull from Pantry)
  - What's on sale this week? (free text to start)
  - Anything you're craving, or want to try something new?
  The answers get assembled into the week-fill request (structured fields, not just a prompt string), then the user reviews and swaps individual days via the per-day chat.
  Related: prep-effort metadata and the soup/chili temperature rule above should feed into the same suggestion context.

- [ ] **Store household feedback on planned meals**
  Started manually 2026-12-06: "Download .md" on the week planner exports the week with a blank Feedback line per day; feedback gets reviewed with Claude.
  Next step: save feedback in the database (e.g. a rating + comment per menu entry, plus who gave it) and feed it into suggestions — avoid low-rated meals, favor well-liked ones, surface notes like "too much work for a weeknight".
  Overlaps with the prep-effort metadata item above; collect real feedback for a few weeks first to see what shape the data should take.
