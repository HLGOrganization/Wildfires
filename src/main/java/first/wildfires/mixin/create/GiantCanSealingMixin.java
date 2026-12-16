package first.wildfires.mixin.create;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import first.wildfires.storage.GiantCanProcessing;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SequencedAssemblyRecipe.class, remap = false)
public abstract class GiantCanSealingMixin {
    @Shadow @Final private ResourceLocation id;

    @Inject(method = "appliesTo", at = @At("HEAD"), cancellable = true)
    private void wildfires$requireHotUnliddedCan(ItemStack input, CallbackInfoReturnable<Boolean> callback) {
        if (GiantCanProcessing.isSealingRecipe(id) && !GiantCanProcessing.hotOpenCan(input)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "advance", at = @At("RETURN"), cancellable = true)
    private void wildfires$keepCanContents(ItemStack input, CallbackInfoReturnable<ItemStack> callback) {
        if (GiantCanProcessing.isSealingRecipe(id)) {
            callback.setReturnValue(GiantCanProcessing.advance(input, callback.getReturnValue()));
        }
    }
}
