package first.wildfires.mixin.firmalife;

import com.eerussianguy.firmalife.common.blockentities.DryingMatBlockEntity;
import first.wildfires.bow.BowArmDrying;
import net.dries007.tfc.util.EnvironmentHelpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DryingMatBlockEntity.class, remap = false)
public abstract class MixinDryingMatBowArm {
    @Unique
    private static final String WILDFIRES_SERVER_TICK =
        "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lcom/eerussianguy/firmalife/common/blockentities/DryingMatBlockEntity;)V";

    @Unique
    private static final ResourceLocation WILDFIRES_BOW_RECIPE = new ResourceLocation("wildfires", "drying/bow_arm");
    @Unique
    private static final ResourceLocation WILDFIRES_SOLAR_DRIER = new ResourceLocation("firmalife", "solar_drier");

    @Redirect(method = WILDFIRES_SERVER_TICK, at = @At(value = "INVOKE",
        target = "Lcom/eerussianguy/firmalife/common/blockentities/DryingMatBlockEntity;finish()V"), remap = false)
    private static void wildfires$finishNonBowRecipes(DryingMatBlockEntity drier) {
        if (!wildfires$hasBowRecipe(drier, drier.viewStack())) {
            drier.finish();
        }
    }

    @Inject(method = WILDFIRES_SERVER_TICK, at = @At("TAIL"), remap = false)
    private static void wildfires$countDaylight(Level level, BlockPos pos, BlockState state,
        DryingMatBlockEntity drier, CallbackInfo ci) {
        ItemStack stack = drier.viewStack();
        if (!wildfires$hasBowRecipe(drier, stack)) {
            return;
        }

        boolean solarDrier = WILDFIRES_SOLAR_DRIER.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (!solarDrier && EnvironmentHelpers.isRainingOrSnowing(level, pos) && level.canSeeSky(pos)) {
            if (BowArmDrying.reset(stack)) {
                level.blockEntityChanged(pos);
            }
            return;
        }
        if (!level.isDay()) {
            return;
        }

        if (BowArmDrying.tickDaylight(stack)) {
            // viewStack() is the live slot. Advance the stage before refreshing the recipe cache.
            BowArmDrying.finish(stack);
            drier.updateCache();
            drier.markForSync();
        }
        level.blockEntityChanged(pos);
    }

    @Unique
    private static boolean wildfires$hasBowRecipe(DryingMatBlockEntity drier, ItemStack stack) {
        if (!BowArmDrying.isUnfinishedArm(stack)) {
            return false;
        }
        var recipe = drier.getCachedRecipe();
        return recipe != null && WILDFIRES_BOW_RECIPE.equals(recipe.getId());
    }
}
