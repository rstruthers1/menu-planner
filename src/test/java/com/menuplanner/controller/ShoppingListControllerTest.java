package com.menuplanner.controller;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.TextBlock;
import com.anthropic.services.blocking.MessageService;
import com.menuplanner.domain.AppUser;
import com.menuplanner.domain.Household;
import com.menuplanner.domain.Ingredient;
import com.menuplanner.domain.Meal;
import com.menuplanner.domain.MenuEntry;
import com.menuplanner.domain.PantryItem;
import com.menuplanner.domain.Recipe;
import com.menuplanner.repository.MenuEntryRepository;
import com.menuplanner.repository.PantryRepository;
import com.menuplanner.repository.RecipeRepository;
import com.menuplanner.security.AppUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Uses a fake Claude and fake repositories, so no API key, internet or database is needed. */
class ShoppingListControllerTest {

    private static final LocalDate SUNDAY = LocalDate.of(2026, 12, 27);

    private final MenuEntryRepository menuEntries = mock(MenuEntryRepository.class);
    private final RecipeRepository recipes = mock(RecipeRepository.class);
    private final PantryRepository pantry = mock(PantryRepository.class);
    private final List<MenuEntry> plannedMeals = new ArrayList<>();
    private final Household household = new Household();

    private final ShoppingListController controller = new ShoppingListController(menuEntries, recipes, pantry);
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

    @BeforeEach
    void planTheWeek() {
        when(menuEntries.findByMealDateBetweenAndHousehold(SUNDAY, SUNDAY.plusDays(6), household))
                .thenReturn(plannedMeals);
    }

    @Test
    void groupsIngredientsInStoreOrder() {
        planMealWithRecipe("Roast Chicken", "chicken thighs", "2 carrots");
        claudeReplies("""
                [{"category": "Meat & Seafood", "indices": [1]}, {"category": "Produce", "indices": [2]}]
                """);

        assertThat(ingredientsByCategory(shoppingList())).containsExactly(
                entry("Produce", List.of("2 carrots")),
                entry("Meat & Seafood", List.of("chicken thighs")));
    }

    @Test
    void keepsIngredientsThatClaudeForgets() {
        planMealWithRecipe("Pancakes", "2 cups milk", "1 xylophone");
        claudeReplies("[]");

        assertThat(ingredientsByCategory(shoppingList())).containsExactly(
                entry("Dairy & Eggs", List.of("2 cups milk")),
                entry("Other", List.of("1 xylophone")));
    }

    @Test
    void movesOilToTheRightSection() {
        planMealWithRecipe("Salad", "2 tbsp olive oil");
        claudeReplies("[{\"category\": \"Produce\", \"indices\": [1]}]");

        assertThat(ingredientsByCategory(shoppingList())).containsExactly(
                entry("Oils & Vinegars", List.of("2 tbsp olive oil")));
    }

    @Test
    void marksWhatIsAlreadyInThePantry() {
        PantryItem milk = new PantryItem();
        milk.setName("Milk");
        when(pantry.findByHouseholdOrderByName(household)).thenReturn(List.of(milk));
        planMealWithRecipe("Pancakes", "2 cups milk", "3 eggs");
        claudeReplies("[{\"category\": \"Dairy & Eggs\", \"indices\": [1, 2]}]");

        assertThat(items(shoppingList())).containsExactlyInAnyOrder(
                Map.of("ingredient", "2 cups milk", "recipe", "Pancakes", "pantryMatch", true),
                Map.of("ingredient", "3 eggs", "recipe", "Pancakes", "pantryMatch", false));
    }

    @Test
    void guessesIngredientsWhenAMealHasNoRecipe() {
        planMeal("Tacos");
        claudeReplies(
                "[{\"meal\": \"Tacos\", \"ingredients\": [\"Ground Beef\"]}]",
                "[{\"category\": \"Meat & Seafood\", \"indices\": [1]}]");

        Map<String, Object> result = shoppingList();

        assertThat(ingredientsByCategory(result)).containsExactly(entry("Meat & Seafood", List.of("Ground Beef")));
        assertThat(result)
                .containsEntry("guessedMeals", List.of("Tacos"))
                .containsEntry("mealsWithoutRecipe", List.of());
    }

    @Test
    void listsMealsWithoutRecipesWhenApiKeyIsMissing() {
        setApiKey("");
        planMeal("Tacos");

        assertThat(shoppingList())
                .containsEntry("categories", List.of())
                .containsEntry("mealsWithoutRecipe", List.of("Tacos"))
                .containsEntry("guessedMeals", List.of());
    }

    @Test
    void showsOnePlainListWhenClaudeFails() {
        planMealWithRecipe("Pancakes", "2 cups milk", "3 eggs");
        claudeFails();

        assertThat(ingredientsByCategory(shoppingList())).containsExactly(
                entry("All Ingredients", List.of("2 cups milk", "3 eggs")));
    }

    @Test
    void rejectsAnInvalidDate() {
        assertThatThrownBy(() -> controller.getShoppingList("next week", user()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    private Map<String, Object> shoppingList() {
        return controller.getShoppingList(SUNDAY.toString(), user());
    }

    private AppUserDetails user() {
        AppUser user = new AppUser();
        user.setHousehold(household);
        return new AppUserDetails(user);
    }

    private Meal planMeal(String name) {
        Meal meal = new Meal();
        meal.setName(name);
        MenuEntry entry = new MenuEntry();
        entry.setMeal(meal);
        plannedMeals.add(entry);
        return meal;
    }

    private void planMealWithRecipe(String name, String... ingredientNames) {
        Recipe recipe = new Recipe();
        for (String ingredientName : ingredientNames) {
            Ingredient ingredient = new Ingredient();
            ingredient.setName(ingredientName);
            recipe.getIngredients().add(ingredient);
        }
        when(recipes.findByMeal(planMeal(name))).thenReturn(Optional.of(recipe));
    }

    private void setApiKey(String key) {
        ReflectionTestUtils.setField(controller, "anthropicApiKey", key);
    }

    /** Claude gives these replies in order, one per request. */
    private void claudeReplies(String... texts) {
        List<Message> replies = Arrays.stream(texts).map(ShoppingListControllerTest::message).toList();
        var stub = when(claudeMessages.create(any(MessageCreateParams.class)));
        for (Message reply : replies) stub = stub.thenReturn(reply);
    }

    private void claudeFails() {
        when(claudeMessages.create(any(MessageCreateParams.class))).thenThrow(new RuntimeException("Claude is down"));
    }

    private static Message message(String text) {
        Message message = mock(Message.class);
        when(message.content()).thenReturn(List.of(
                ContentBlock.ofText(TextBlock.builder().text(text).citations(List.of()).build())));
        return message;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> categories(Map<String, Object> result) {
        return (List<Map<String, Object>>) result.get("categories");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(Map<String, Object> category) {
        if (category.containsKey("categories")) {
            return categories(category).stream().flatMap(c -> items(c).stream()).toList();
        }
        return (List<Map<String, Object>>) category.get("items");
    }

    private static Map<String, List<Object>> ingredientsByCategory(Map<String, Object> result) {
        Map<String, List<Object>> byCategory = new LinkedHashMap<>();
        for (Map<String, Object> category : categories(result)) {
            byCategory.put((String) category.get("name"),
                    items(category).stream().map(item -> item.get("ingredient")).toList());
        }
        return byCategory;
    }
}
