package first.wildfires.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import first.wildfires.compat.minecraft.DropRest;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class DropRestMixin implements DropRest.Owner {
    @Unique private DropRest wildfires$state;

    @Override public DropRest wildfires$rest() { return wildfires$state; }

    @Inject(method = "tick", at = @At("HEAD"), require = 1)
    private void wildfires$observe(CallbackInfo ci) {
        ItemEntity item = (ItemEntity)(Object)this;
        if (wildfires$state == null) {
            if (!item.onGround() || !DropRest.canTrack(item)) return;
            wildfires$state = new DropRest();
        }
        wildfires$state.observe(item);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/item/ItemEntity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"),
            require = 1)
    private void wildfires$selfStep(ItemEntity item, MoverType type, Vec3 delta, Operation<Void> original) {
        DropRest state = wildfires$state;
        if (state == null || type != MoverType.SELF) {
            original.call(item, type, delta);
            return;
        }
        state.beginStep(item, delta);
        try {
            original.call(item, type, delta);
        } finally {
            state.endStep();
        }
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 1)
    private void wildfires$end(CallbackInfo ci) {
        if (wildfires$state != null) wildfires$state.endTick();
    }
}
