package io.papermc.paper.inventory.recipe;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.bukkit.support.environment.VanillaFeature;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 재료 종류가 겹치는 조합법은 어떤 순서로 놓아도 만들어져야 합니다. */
@VanillaFeature
class OverlappingShapelessRecipeTest {

    private static boolean matches(final List<Ingredient> ingredients, final ItemStack... grid) {
        return new ShapelessRecipe(new Recipe.CommonInfo(true), new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""), new ItemStackTemplate(Items.DIAMOND), ingredients)
            .matches(CraftingInput.of(grid.length, 1, List.of(grid)), null);
    }

    @Test
    void overlappingIngredientsMatchInAnyOrder() {
        final List<Ingredient> ingredients = List.of(Ingredient.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS), Ingredient.of(Items.OAK_PLANKS));
        assertTrue(matches(ingredients, new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.BIRCH_PLANKS)));
        assertTrue(matches(ingredients, new ItemStack(Items.BIRCH_PLANKS), new ItemStack(Items.OAK_PLANKS)));
        assertTrue(matches(ingredients, new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_PLANKS)));
        assertFalse(matches(ingredients, new ItemStack(Items.BIRCH_PLANKS), new ItemStack(Items.BIRCH_PLANKS)));
        assertFalse(matches(ingredients, new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.STONE)));
        assertFalse(matches(ingredients, new ItemStack(Items.OAK_PLANKS)));
    }
}
