package dev.golem.core.world;

import dev.golem.core.GolemCore;
import dev.golem.core.registry.DeferredRegister;
import java.util.function.IntFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShieldDecorationRecipe;
import net.minecraft.world.level.Level;

//? if >=1.21.1 && <26.1 {
/*import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
*///?}

//? if <1.21.1 {
/*import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
*///?}

/** Loads parameterized shield decorations on versions whose vanilla recipe fixes the target to Items.SHIELD. */
public final class ShieldDecorations {
    private ShieldDecorations() {}

    public static void init() {
        //? if <26.1 {
        /*DeferredRegister.create(() -> Registries.RECIPE_SERIALIZER, GolemCore.MOD_ID)
                .register("shield_decoration", () -> ConfiguredDecoration.SERIALIZER);
        *///?}
    }
}

//? if <26.1 {
/*final class ConfiguredDecoration extends ShieldDecorationRecipe {
    private final Ingredient banner;
    private final Ingredient target;
    private final ItemStack result;

    private record Inputs(ItemStack target, ItemStack banner) {}

    private Inputs ingredients(int size, IntFunction<ItemStack> getItem) {
        ItemStack shield = ItemStack.EMPTY;
        ItemStack pattern = ItemStack.EMPTY;
        for (int slot = 0; slot < size; slot++) {
            ItemStack stack = getItem.apply(slot);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof BannerItem && banner.test(stack)) {
                if (!pattern.isEmpty()) return null;
                pattern = stack;
            } else {
                if (!shield.isEmpty() || !target.test(stack) || !isClear(stack)) return null;
                shield = stack;
            }
        }
        return shield.isEmpty() || pattern.isEmpty() ? null : new Inputs(shield, pattern);
    }

    //? if >=1.21.11 {
    // Vanilla narrows the type to its own recipe's serializer; this one only ever receives the instances it decodes.
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public RecipeSerializer<ShieldDecorationRecipe> getSerializer() {
        return (RecipeSerializer) SERIALIZER;
    }
    //?} else {
    /^@Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }
    ^///?}
*///?}

//? if >=1.21.1 && <26.1 {
/*    private ConfiguredDecoration(Ingredient banner, Ingredient target, ItemStack result) {
        super(CraftingBookCategory.MISC);
        this.banner = banner;
        this.target = target;
        this.result = result;
    }

    private static boolean isClear(ItemStack stack) {
        return stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty();
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return input.ingredientCount() == 2 && ingredients(input.size(), input::getItem) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Inputs paid = ingredients(input.size(), input::getItem);
        if (paid == null) return ItemStack.EMPTY;
        ItemStack output = paid.target().transmuteCopy(result.getItem(), result.getCount());
        output.applyComponents(result.getComponentsPatch());
        output.set(DataComponents.BANNER_PATTERNS, paid.banner().get(DataComponents.BANNER_PATTERNS));
        output.set(DataComponents.BASE_COLOR, ((BannerItem) paid.banner().getItem()).getColor());
        return output;
    }

    static final RecipeSerializer<ConfiguredDecoration> SERIALIZER = new RecipeSerializer<>() {
        private final MapCodec<ConfiguredDecoration> codec = RecordCodecBuilder.mapCodec(i -> i.group(
                Ingredient.CODEC.fieldOf("banner").forGetter((ConfiguredDecoration r) -> r.banner),
                Ingredient.CODEC.fieldOf("target").forGetter((ConfiguredDecoration r) -> r.target),
                ItemStack.CODEC.fieldOf("result").forGetter((ConfiguredDecoration r) -> r.result)
        ).apply(i, ConfiguredDecoration::new));

        private final StreamCodec<RegistryFriendlyByteBuf, ConfiguredDecoration> stream = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.banner,
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.target,
                ItemStack.STREAM_CODEC, r -> r.result, ConfiguredDecoration::new);

        @Override public MapCodec<ConfiguredDecoration> codec() { return codec; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, ConfiguredDecoration> streamCodec() { return stream; }
    };
*///?}

//? if <1.21.1 {
/*    // A constructed damageable stack already carries Damage:0 on 1.20.1.
    private final CompoundTag resultTag;

    private ConfiguredDecoration(ResourceLocation id, Ingredient banner, Ingredient target, ItemStack result, CompoundTag resultTag) {
        super(id, CraftingBookCategory.MISC);
        this.resultTag = resultTag;
        this.banner = banner;
        this.target = target;
        this.result = result;
    }

    private static boolean isClear(ItemStack stack) {
        return BlockItem.getBlockEntityData(stack) == null;
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        return ingredients(input.getContainerSize(), input::getItem) != null;
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        Inputs paid = ingredients(input.getContainerSize(), input::getItem);
        if (paid == null) return ItemStack.EMPTY;
        ItemStack shield = paid.target();
        ItemStack output;
        if (shield.is(result.getItem())) {
            output = shield.copyWithCount(result.getCount());
        } else {
            output = new ItemStack(result.getItem(), result.getCount());
            ItemStacks.copyCustomState(shield, output);
        }
        if (resultTag != null) output.getOrCreateTag().merge(resultTag);
        CompoundTag data = BlockItem.getBlockEntityData(paid.banner());
        CompoundTag pattern = data == null ? new CompoundTag() : data.copy();
        pattern.putInt("Base", ((BannerItem) paid.banner().getItem()).getColor().getId());
        BlockItem.setBlockEntityData(output, BlockEntityType.BANNER, pattern);
        return output;
    }

    static final RecipeSerializer<ConfiguredDecoration> SERIALIZER = new RecipeSerializer<>() {
        @Override
        public ConfiguredDecoration fromJson(ResourceLocation id, JsonObject json) {
            JsonObject result = GsonHelper.getAsJsonObject(json, "result");
            return new ConfiguredDecoration(id, Ingredient.fromJson(json.get("banner")), Ingredient.fromJson(json.get("target")),
                    net.minecraft.world.item.crafting.ShapedRecipe.itemStackFromJson(result), CustomRecipes.legacyResultTag(result));
        }

        @Override
        public ConfiguredDecoration fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            Ingredient banner = Ingredient.fromNetwork(buffer);
            Ingredient target = Ingredient.fromNetwork(buffer);
            var item = buffer.readById(net.minecraft.core.registries.BuiltInRegistries.ITEM);
            return new ConfiguredDecoration(id, banner, target, new ItemStack(item, buffer.readVarInt()), buffer.readNbt());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, ConfiguredDecoration recipe) {
            recipe.banner.toNetwork(buffer);
            recipe.target.toNetwork(buffer);
            buffer.writeId(net.minecraft.core.registries.BuiltInRegistries.ITEM, recipe.result.getItem());
            buffer.writeVarInt(recipe.result.getCount());
            buffer.writeNbt(recipe.resultTag);
        }
    };
*///?}

//? if <26.1 {
/*}
*///?}
