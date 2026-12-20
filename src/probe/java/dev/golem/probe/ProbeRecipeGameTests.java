package dev.golem.probe;

//? if fabric && >=1.21.11 {
/*import dev.golem.core.registry.DeferredRegister;
import dev.golem.core.registry.RegistryObject;
import dev.golem.core.world.ComponentIngredient;
import dev.golem.core.world.ComponentShapedRecipe;
import dev.golem.core.world.ComponentShapelessRecipe;
import dev.golem.core.world.CustomRecipes;
import dev.golem.core.world.ItemStackSpec;
import java.util.List;
import net.fabricmc.fabric.impl.recipe.sync.RecipeSyncImpl;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.crafting.RecipeSerializer;

/^* Component recipes reach clients, where JEI reads them, but only through a serializer some mod registered. ^/
final class ProbeRecipeGameTests {

    private ProbeRecipeGameTests() {}

    private static final DeferredRegister<RecipeSerializer<?>> REG =
            DeferredRegister.create(() -> Registries.RECIPE_SERIALIZER, ProbeEntry.MOD_ID);
    private static final RegistryObject<RecipeSerializer<?>> SHAPED =
            REG.register("component_shaped", () -> ComponentShapedRecipe.SERIALIZER);
    /^* As a mod registers its own subclass: Core's serializer is built with it, has no id and must not be sent. ^/
    private static final RegistryObject<RecipeSerializer<?>> SHAPELESS =
            REG.register("component_shapeless", () -> CustomRecipes.componentShapeless(Shapeless::new));

    private static final class Shapeless extends ComponentShapelessRecipe {
        private Shapeless(String namespace, String path, List<ComponentIngredient> ingredients, ItemStackSpec result) {
            super(namespace, path, ingredients, result);
        }
    }

    static void init() {}

    static void synced(GameTestHelper helper) {
        helper.assertTrue(RecipeSyncImpl.isSynced(SHAPED.get()), "the registered shaped serializer is not sent to clients");
        helper.assertTrue(RecipeSyncImpl.isSynced(SHAPELESS.get()), "the registered shapeless serializer is not sent to clients");
        helper.assertTrue(!RecipeSyncImpl.isSynced(ComponentShapelessRecipe.SERIALIZER),
                "an unregistered serializer is sent, which disconnects clients");
        helper.succeed();
    }
}
*///?}
