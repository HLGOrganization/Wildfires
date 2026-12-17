package first.wildfires.mixin.minecraft;

import first.wildfires.compat.minecraft.DropCell;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PalettedContainer.class)
public abstract class DropSectionMixin implements DropCell {
    @Unique private long wildfires$revision;

    @Override public long wildfires$revision() { return wildfires$revision; }

    // Both public getAndSet variants (including the unchecked one) converge here.
    // Watch the palette itself so direct getStates() writes cannot bypass the stamp.
    @Inject(method = "getAndSet(ILjava/lang/Object;)Ljava/lang/Object;", at = @At("RETURN"), require = 1)
    private void wildfires$changed(int index, Object state, CallbackInfoReturnable<Object> cir) {
        if (cir.getReturnValue() != state) wildfires$revision++;
    }

    @Inject(method = "set(ILjava/lang/Object;)V", at = @At("HEAD"), require = 1)
    private void wildfires$set(int index, Object state, CallbackInfo ci) {
        wildfires$revision++;
    }

    @Inject(method = "read", at = @At("HEAD"), require = 1)
    private void wildfires$replace(FriendlyByteBuf buffer, CallbackInfo ci) {
        wildfires$revision++;
    }
}
