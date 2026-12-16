package first.wildfires.mixin.tfc;

import first.wildfires.storage.GiantCanProcessing;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.common.recipes.inventory.ItemStackInventory;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = HeatingRecipe.class, remap = false)
public abstract class GiantCanHeatingRecipeMixin {
    @Inject(method = "matches(Lnet/dries007/tfc/common/recipes/inventory/ItemStackInventory;Lnet/minecraft/world/level/Level;)Z",
            at = @At("HEAD"), cancellable = true)
    private void wildfires$keepLoadedCansOutOfLossyDevices(ItemStackInventory input, Level level,
            CallbackInfoReturnable<Boolean> callback) {
        if (GiantCanProcessing.needsSafeCrucible(input.getStack())) callback.setReturnValue(false);
    }
}
