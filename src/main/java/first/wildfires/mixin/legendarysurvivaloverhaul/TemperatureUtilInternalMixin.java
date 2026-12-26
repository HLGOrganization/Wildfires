package first.wildfires.mixin.legendarysurvivaloverhaul;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import first.wildfires.compat.firmalife.ModernLifeGreenhouseHeat;
import sfiomn.legendarysurvivaloverhaul.api.temperature.ModifierBase;
import sfiomn.legendarysurvivaloverhaul.api.temperature.DynamicModifierBase;
import first.wildfires.thermal.ThermalFieldManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sfiomn.legendarysurvivaloverhaul.util.internal.TemperatureUtilInternal;

/**
 * LSO uses this internal method while updating the player's body temperature.
 */
@Mixin(value = TemperatureUtilInternal.class, remap = false)
public class TemperatureUtilInternalMixin {

    /** Prevents getWorldTemperature calls nested inside a player query from adding the same field twice. */
    private static final ThreadLocal<Integer> WILDFIRES_PLAYER_QUERY_DEPTH =
            ThreadLocal.withInitial(() -> 0);

    @Inject(method = "getPlayerTargetTemperature", at = @At("HEAD"))
    private void wildfires$beginPlayerThermalQuery(
            Player player,
            CallbackInfoReturnable<Float> cir,
            @Share("wildfiresRoom") LocalFloatRef room
    ) {
        room.set(ModernLifeGreenhouseHeat.playerEnvironment(player.level(), player.blockPosition()));
        WILDFIRES_PLAYER_QUERY_DEPTH.set(WILDFIRES_PLAYER_QUERY_DEPTH.get() + 1);
    }

    // LSO sums world and personal contributions in one loop. Supply the room once,
    // then zero only subsequent world terms. Personal modifiers still run normally.
    @WrapOperation(method = "getPlayerTargetTemperature", at = @At(value = "INVOKE",
            target = "Lsfiomn/legendarysurvivaloverhaul/api/temperature/ModifierBase;getWorldInfluence(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)F"), require = 1)
    private float wildfires$roomWorld(ModifierBase modifier, Player player, Level level, BlockPos pos,
            Operation<Float> original, @Share("wildfiresRoom") LocalFloatRef room) {
        float temperature = room.get();
        if (!Float.isFinite(temperature)) return original.call(modifier, player, level, pos);
        room.set(0f);
        return temperature;
    }

    @WrapOperation(method = "getPlayerTargetTemperature", at = @At(value = "INVOKE",
            target = "Lsfiomn/legendarysurvivaloverhaul/api/temperature/DynamicModifierBase;applyDynamicWorldInfluence(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;FF)F"), require = 1)
    private float wildfires$roomDynamic(DynamicModifierBase modifier, Player player, Level level, BlockPos pos,
            float base, float delta, Operation<Float> original, @Share("wildfiresRoom") LocalFloatRef room) {
        return Float.isFinite(room.get()) ? 0f : original.call(modifier, player, level, pos, base, delta);
    }

    @Inject(method = "getPlayerTargetTemperature", at = @At("RETURN"), cancellable = true)
    private void wildfires$addLocalThermalField(
            Player player,
            CallbackInfoReturnable<Float> cir,
            @Share("wildfiresRoom") LocalFloatRef room
    ) {
        int depth = WILDFIRES_PLAYER_QUERY_DEPTH.get();
        try {
            if (!Float.isFinite(room.get())) {
                cir.setReturnValue(cir.getReturnValue() + ThermalFieldManager.getAppliedPlayerTemperatureOffset(player));
            }
        } finally {
            if (depth <= 1) {
                WILDFIRES_PLAYER_QUERY_DEPTH.remove();
            } else {
                WILDFIRES_PLAYER_QUERY_DEPTH.set(depth - 1);
            }
        }
    }

    @Inject(method = "getWorldTemperature", at = @At("RETURN"), cancellable = true)
    private void wildfires$addLocalWorldTemperature(
            Level level,
            BlockPos position,
            CallbackInfoReturnable<Float> cir
    ) {
        float room = ModernLifeGreenhouseHeat.playerEnvironment(level, position);
        if (Float.isFinite(room)) {
            cir.setReturnValue(room);
        } else if (WILDFIRES_PLAYER_QUERY_DEPTH.get() == 0) {
            cir.setReturnValue(cir.getReturnValue() + ThermalFieldManager.getTemperatureOffset(level, position));
        }
    }
}
