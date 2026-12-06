package first.wildfires.mixin.mbd2;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.dries007.tfc.common.capabilities.heat.HeatCapability;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.util.Arrays;
import java.util.List;

@Pseudo
@Mixin(targets = "com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTrait$ItemRecipeHandler", remap = false)
public abstract class BloomeryOutputHeatMixin {
    @Unique
    private static final ResourceLocation WILDFIRES_BLOOMERY = new ResourceLocation("mbd2", "bloomery");

    // MBD2 uses this ingredient array for output simulation and insertion. Leave the recipe's cached stacks alone.
    @ModifyExpressionValue(method = "handleRecipeInner", at = {
            @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/world/item/crafting/Ingredient;m_43908_()[Lnet/minecraft/world/item/ItemStack;", remap = false),
            @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/world/item/crafting/Ingredient;getItems()[Lnet/minecraft/world/item/ItemStack;", remap = false)
    }, require = 1)
    private ItemStack[] wildfires$heatBloomeryOutputs(ItemStack[] stacks, @Coerce Object io, @Coerce Recipe<?> recipe) {
        if (!wildfires$isBloomery(recipe)) {
            return stacks;
        }

        ItemStack[] outputs = Arrays.copyOf(stacks, stacks.length);
        for (int i = 0; i < outputs.length; i++) {
            float temperature = wildfires$bloomMeltingTemperature(outputs[i]);
            if (temperature > 0.0F) {
                outputs[i] = outputs[i].copy();
                HeatCapability.setTemperature(outputs[i], temperature);
            }
        }
        return outputs;
    }

    // LDLib compares only vanilla tags, so it can merge hot output into a cooler batch.
    @WrapOperation(method = "handleRecipeInner", at = @At(value = "INVOKE",
            target = "Lcom/lowdragmc/lowdraglib/misc/ItemStackTransfer;insertItem(ILnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"),
            require = 4)
    private ItemStack wildfires$preserveMergedOutputHeat(@Coerce Object transfer, int slot, ItemStack stack,
                                                        boolean simulateInsert, Operation<ItemStack> original,
                                                        @Coerce Object io, @Coerce Recipe<?> recipe,
                                                        List<?> ingredients, String slotName, boolean simulateRecipe) {
        if (simulateInsert || simulateRecipe || !wildfires$isBloomery(recipe) || wildfires$bloomMeltingTemperature(stack) == 0.0F) {
            return original.call(transfer, slot, stack, simulateInsert);
        }

        ItemStack previous = ((BloomeryStackTransferAccessor) transfer).wildfires$getStackInSlot(slot);
        int oldCount = previous.getCount();
        float oldTemperature = HeatCapability.getTemperature(previous);
        float freshTemperature = HeatCapability.getTemperature(stack);
        ItemStack remainder = original.call(transfer, slot, stack, false);

        int merged = previous.getCount() - oldCount;
        if (merged > 0) {
            float combined = (oldTemperature * oldCount + freshTemperature * merged) / (oldCount + merged);
            HeatCapability.setTemperature(previous, combined);
        }
        return remainder;
    }

    @Unique
    private static boolean wildfires$isBloomery(Recipe<?> recipe) {
        return WILDFIRES_BLOOMERY.equals(ForgeRegistries.RECIPE_TYPES.getKey(recipe.getType()));
    }

    @Unique
    private static float wildfires$bloomMeltingTemperature(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) {
            return 0.0F;
        }

        // Match TFC's raw bloom heating recipe and the pack's nickel and ferromanganese heating recipes.
        if (id.getNamespace().equals("tfc") && id.getPath().equals("raw_iron_bloom")) {
            return 1535.0F;
        }
        if (id.getNamespace().equals("kubejs")) {
            return switch (id.getPath()) {
                case "raw_nickel_bloom" -> 1453.0F;
                case "raw_ferromanganese_bloom" -> 1200.0F;
                default -> 0.0F;
            };
        }
        return 0.0F;
    }
}
