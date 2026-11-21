package first.wildfires.bow;

import com.google.gson.JsonObject;
import first.wildfires.register.BowRegister;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class BowCraftingRecipe extends CustomRecipe {
    public BowCraftingRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return ingredients(container) != null;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registries) {
        Inputs inputs = ingredients(container);
        if (inputs == null) {
            return ItemStack.EMPTY;
        }
        ItemStack bow = getResultItem(registries);
        var tag = bow.getOrCreateTag();
        tag.putInt(BowArmStages.KEY_BEND_LEVEL, BowArmItem.getBendLevel(inputs.arm()));
        if (BowArmItem.isOverburned(inputs.arm())) {
            tag.putBoolean(BowArmStages.KEY_OVERBURNED, true);
        }
        if (BowArmItem.isOiled(inputs.arm())) {
            tag.putBoolean(BowArmStages.KEY_OILED, true);
        }
        inputs.string().stamp(bow);
        tag.putDouble(WoodenCogBowItem.KEY_RANGE, BowStats.RANGE_BONUS);
        return bow;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return new ItemStack(BowRegister.BOW.get());
    }

    private static Inputs ingredients(CraftingContainer container) {
        ItemStack arm = ItemStack.EMPTY;
        BowString string = null;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof BowArmItem) {
                if (!arm.isEmpty() || BowArmItem.getStage(stack) != BowArmStages.Stage.DRIED
                    || BowArmItem.isBurning(stack)) {
                    return null;
                }
                arm = stack;
            } else {
                if (string != null || (string = BowString.fromStack(stack)) == null) {
                    return null;
                }
            }
        }
        return arm.isEmpty() || string == null ? null : new Inputs(arm, string);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return BowRecipeSerializers.BOW_CRAFTING.get();
    }

    private record Inputs(ItemStack arm, BowString string) {
    }

    public static class Serializer implements RecipeSerializer<BowCraftingRecipe> {
        @Override
        public BowCraftingRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new BowCraftingRecipe(id, CraftingBookCategory.MISC);
        }

        @Override
        public BowCraftingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new BowCraftingRecipe(id, CraftingBookCategory.MISC);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, BowCraftingRecipe recipe) {
        }
    }
}
