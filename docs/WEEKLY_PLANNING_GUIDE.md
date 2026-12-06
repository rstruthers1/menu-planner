# Weekly Menu Planning Guide

The app has three suggestion tools: the whole-week AI fill, the per-day chat, and the rules-based suggester. Filling the whole week in one shot is usually what feels "not quite right." A layered approach tends to work better.

## 1. Lock in the fixed points first

Before you ask for any suggestions, enter what you already know:

- A busy night that needs something quick
- Leftovers night
- A night you're eating out
- Something you've been craving

The AI fill only suggests for empty days and avoids repeating what's already planned, so these anchors steer everything else.

## 2. Use the week fill for the rest, and give it a real prompt

The suggester already sees your meal library, the weather and the meals you've planned. What it doesn't know is what *this week* looks like. Prompts like these help a lot:

- "Tuesday and Thursday need to be 30 minutes or less"
- "One vegetarian night, one soup since it's cold"
- "Use up the chicken thighs early in the week"
- "Something that makes leftovers for Wednesday lunch"

## 3. Fix the misses one day at a time with chat

For any day that feels off, use the per-day chat rather than redoing the whole week. It gives you 3–5 options with reasons, skips anything you've had in the last two weeks, and you can push back ("lighter," "no pasta").

## 4. Check the week as a whole

Before you commit, scan for:

- **Variety:** proteins, cuisines and cooking methods spread out (not three skillet meals in a row)
- **Effort vs. schedule:** the hard recipes land on the nights you have time
- **Overlapping ingredients:** half a bunch of cilantro on Monday can feed Thursday's tacos
- **Shopping list:** generate it and check that it looks sane. Twelve one-off specialty items means the week is too ambitious.

## 5. Keep your meal tags up to date

The suggestions are only as good as the bracket constraints on your meals (method, season, temperature range). If a meal you'd only grill in summer isn't tagged `GRILL` / `SUMMER`, it'll keep slipping into winter weeks. Spending a few minutes fixing tags on meals that come up wrong improves every week after.

## When suggestions keep missing

If one thing keeps going wrong, like too much repetition, ignoring how busy you are, or bad weather matches, the fix is probably in the code rather than the prompt:

- `MealSuggestionService` builds the system prompts for the week fill and the per-day chat
- `RulesSuggestionService` handles the non-AI rules (no-repeat window, season and weather matching, excluded methods)

## Example: week of Dec 7, 2026

Paste into the purple **"Need help planning?"** box, click **Suggest meals**, swap anything that really bugs you with the per-day chat, then generate the shopping list.

```
Mon–Sat are easy nights: 30–40 minutes, no day-before prep. Sunday can be a heartier comfort meal like a roast, casserole, soup or chili, but not meatloaf since we just had it. Don't repeat proteins back-to-back.
```

Why it's worded this way:

- **Mon–Sat easy, Sunday hearty** is our normal weekly rhythm.
- **Soup/chili only on Sunday:** household rule is no soups or chilis above a 35°F high, and Sunday (30°F) was the only cold enough day this week.
- **No day-before prep** keeps meals like chicken fried rice (rice made the day before) off weeknights.
