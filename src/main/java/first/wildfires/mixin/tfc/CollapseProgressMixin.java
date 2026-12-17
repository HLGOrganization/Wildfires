package first.wildfires.mixin.tfc;

import first.wildfires.compat.tfc.CollapseTicker;
import net.dries007.tfc.util.tracker.Collapse;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Collapse.class, remap = false)
public abstract class CollapseProgressMixin {
    @Inject(method = "serializeNBT()Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"), require = 1)
    private void wildfires$saveBoundary(CallbackInfoReturnable<CompoundTag> cir) {
        int n = CollapseTicker.remaining(((CollapseAccess) this).wildfires$getNextPositions());
        if (n > 0) cir.getReturnValue().putInt("wildfires:remaining", n);
    }

    @Inject(method = "<init>(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("RETURN"), require = 1)
    private void wildfires$restoreBoundary(CompoundTag tag, CallbackInfo ci) {
        CollapseAccess access = (CollapseAccess) this;
        access.wildfires$setNextPositions(CollapseTicker.restore(access.wildfires$getNextPositions(),
                tag.getInt("wildfires:remaining")));
    }
}
