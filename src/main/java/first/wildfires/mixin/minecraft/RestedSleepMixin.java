package first.wildfires.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalLongRef;
import first.wildfires.camping.RestedEffect;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(ServerLevel.class)
abstract class RestedSleepMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;setDayTime(J)V"))
    private void wildfires$measureSleepSkip(ServerLevel level, long newTime, Operation<Void> original,
                                             @Share("restedSkip") LocalLongRef skippedTicks) {
        long previousTime = level.getDayTime();
        original.call(level, newTime);
        skippedTicks.set(level.getDayTime() - previousTime);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;wakeUpAllPlayers()V"))
    private void wildfires$rewardOvernightSleep(BooleanSupplier hasTime, CallbackInfo callback,
                                                @Share("restedSkip") LocalLongRef skippedTicks) {
        // A leaf bed disappears as soon as its sleeper wakes.
        RestedEffect.rewardSleepers((ServerLevel) (Object) this, skippedTicks.get());
    }
}
